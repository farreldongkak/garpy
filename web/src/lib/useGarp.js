import { useCallback, useEffect, useRef, useState } from 'react';
import { activeOrders, isActiveOrder, STATUS_LABEL } from './format';

const PAGE_HASH = { map: '#/peta', orders: '#/pesanan', analytics: '#/analitik', add: '#/tempel' };
const HASH_PAGE = { '#/peta': 'map', '#/pesanan': 'orders', '#/analitik': 'analytics', '#/tempel': 'add' };

export async function apiRequest(path, options = {}) {
  const res = await fetch(path, {
    headers: { 'Content-Type': 'application/json', ...(options.headers || {}) },
    ...options,
  });
  const text = await res.text();
  let data = null;
  try { data = text ? JSON.parse(text) : null; } catch {}
  if (!res.ok) throw new Error(data?.error || `HTTP ${res.status}`);
  return data;
}

function withReceived(order, prev) {
  if (order._receivedAt) return order;
  const rec = prev && prev.eta_seconds === order.eta_seconds && prev._receivedAt ? prev._receivedAt : Date.now();
  return { ...order, _receivedAt: rec };
}

function reconcile(map, currentSel) {
  const actives = activeOrders(map);
  if (!actives.length) return null;
  const cur = currentSel ? map.get(currentSel) : null;
  if (!cur || !isActiveOrder(cur)) return actives[0].id;
  return currentSel;
}

export function useGarp() {
  const [orders, setOrders] = useState(() => new Map());
  const ordersRef = useRef(orders);
  const [stats, setStats] = useState(null);
  const [selectedId, setSelectedIdState] = useState(null);
  const selectedIdRef = useRef(null);
  const [page, setPageState] = useState(() => HASH_PAGE[location.hash] || 'map');
  const pageRef = useRef(page);
  const [theme, setTheme] = useState(() => (document.documentElement.getAttribute('data-theme') === 'dark' ? 'dark' : 'light'));
  const [connection, setConnection] = useState('connecting');
  const [drawerOrderId, setDrawerOrderId] = useState(null);
  const [confirm, setConfirm] = useState(null);
  const [toast, setToast] = useState(null);
  const toastSeq = useRef(0);
  const [sidebarCollapsed, setSidebarCollapsed] = useState(() => {
    try { return localStorage.getItem('garp-sidebar-collapsed') === '1'; } catch { return false; }
  });
  const [hasAndroidBridge, setHasAndroidBridge] = useState(false);
  const [addBusy, setAddBusy] = useState(false);
  const addBusyRef = useRef(false);
  const [addFeedback, setAddFeedback] = useState(null);

  const showToast = useCallback((text, error = false) => {
    const id = ++toastSeq.current;
    setToast({ id, text, error });
  }, []);

  const clearToast = useCallback((id) => {
    setToast((t) => (t && t.id === id ? null : t));
  }, []);

  const selectOrder = useCallback((id) => {
    selectedIdRef.current = id;
    setSelectedIdState(id);
  }, []);

  const commitOrders = useCallback((next) => {
    ordersRef.current = next;
    setOrders(next);
    const nextSel = reconcile(next, selectedIdRef.current);
    if (nextSel !== selectedIdRef.current) {
      selectedIdRef.current = nextSel;
      setSelectedIdState(nextSel);
    }
  }, []);

  const setPage = useCallback((next, { updateHash = true } = {}) => {
    if (!PAGE_HASH[next]) next = 'map';
    pageRef.current = next;
    setPageState(next);
    if (updateHash && location.hash !== PAGE_HASH[next]) history.pushState(null, '', PAGE_HASH[next]);
  }, []);

  const cycleSelection = useCallback((step) => {
    const actives = activeOrders(ordersRef.current);
    if (actives.length < 2) return;
    const idx = actives.findIndex((o) => o.id === selectedIdRef.current);
    const target = actives[((idx + step) % actives.length + actives.length) % actives.length];
    selectOrder(target.id);
  }, [selectOrder]);

  const toggleTheme = useCallback(() => {
    setTheme((t) => (t === 'dark' ? 'light' : 'dark'));
  }, []);

  const toggleSidebar = useCallback(() => {
    setSidebarCollapsed((v) => {
      const next = !v;
      try { localStorage.setItem('garp-sidebar-collapsed', next ? '1' : '0'); } catch {}
      return next;
    });
  }, []);

  useEffect(() => {
    document.documentElement.setAttribute('data-theme', theme);
    const meta = document.querySelector('meta[name="theme-color"]');
    if (meta) meta.setAttribute('content', theme === 'dark' ? '#101418' : '#FFFFFF');
    try { localStorage.setItem('garp-theme', theme); } catch {}
  }, [theme]);

  useEffect(() => {
    const onNav = () => {
      const p = HASH_PAGE[location.hash] || 'map';
      if (p !== pageRef.current) {
        pageRef.current = p;
        setPageState(p);
      }
    };
    window.addEventListener('popstate', onNav);
    window.addEventListener('hashchange', onNav);
    return () => {
      window.removeEventListener('popstate', onNav);
      window.removeEventListener('hashchange', onNav);
    };
  }, []);

  useEffect(() => {
    let es = null;
    let timer = null;
    let backoff = 1000;
    let closed = false;

    const fetchSnapshotFallback = async () => {
      try {
        const [list, st] = await Promise.all([apiRequest('/api/orders'), apiRequest('/api/stats')]);
        const prev = ordersRef.current;
        const next = new Map();
        for (const o of list) next.set(o.id, withReceived(o, prev.get(o.id)));
        commitOrders(next);
        setStats(st);
      } catch {}
    };

    const connect = () => {
      if (closed) return;
      setConnection('connecting');
      es = new EventSource('/api/stream');
      es.onopen = () => {
        backoff = 1000;
        setConnection('connected');
      };
      es.addEventListener('snapshot', (ev) => {
        try {
          const snap = JSON.parse(ev.data);
          const prev = ordersRef.current;
          const next = new Map();
          for (const o of snap.orders || []) next.set(o.id, withReceived(o, prev.get(o.id)));
          commitOrders(next);
          setStats(snap.stats || null);
        } catch (e) { console.error('[sse snapshot]', e); }
      });
      es.addEventListener('order', (ev) => {
        try {
          const order = JSON.parse(ev.data);
          const prev = ordersRef.current.get(order.id);
          if (prev && isActiveOrder(prev) && !isActiveOrder(order)) {
            showToast(`${order.merchant || 'Pesanan'}: ${STATUS_LABEL[order.status] || order.status}`);
          }
          const next = new Map(ordersRef.current);
          next.set(order.id, withReceived(order, prev));
          commitOrders(next);
        } catch (e) { console.error('[sse order]', e); }
      });
      es.addEventListener('stats', (ev) => {
        try { setStats(JSON.parse(ev.data)); } catch {}
      });
      es.addEventListener('removed', (ev) => {
        try {
          const { id } = JSON.parse(ev.data);
          const next = new Map(ordersRef.current);
          next.delete(id);
          if (selectedIdRef.current === id) {
            selectedIdRef.current = null;
            setSelectedIdState(null);
          }
          setDrawerOrderId((cur) => (cur === id ? null : cur));
          commitOrders(next);
        } catch {}
      });
      es.onerror = () => {
        setConnection('offline');
        try { es.close(); } catch {}
        if (closed) return;
        const delay = backoff;
        backoff = Math.min(backoff * 2, 15000);
        timer = setTimeout(() => {
          fetchSnapshotFallback();
          connect();
        }, delay);
      };
    };

    connect();
    return () => {
      closed = true;
      clearTimeout(timer);
      try { es?.close(); } catch {}
    };
  }, [commitOrders, showToast]);

  const refreshOrder = useCallback(async (id) => {
    if (!id) return;
    try {
      const updated = await apiRequest(`/api/orders/${encodeURIComponent(id)}/refresh`, { method: 'POST' });
      const prev = ordersRef.current.get(id);
      const next = new Map(ordersRef.current);
      next.set(updated.id, withReceived(updated, prev));
      commitOrders(next);
      showToast('Data diperbarui');
    } catch (err) {
      showToast(err.message || 'Gagal memperbarui', true);
    }
  }, [commitOrders, showToast]);

  const addOrderFromText = useCallback(async (raw) => {
    const input = String(raw || '').trim();
    if (!input) {
      setAddFeedback({ text: 'Tempel share link Grab terlebih dahulu.', error: true });
      return;
    }
    if (addBusyRef.current) return;
    addBusyRef.current = true;
    setAddBusy(true);
    setAddFeedback(null);
    try {
      const res = await apiRequest('/api/orders', { method: 'POST', body: JSON.stringify({ link: input }) });
      const created = Array.isArray(res.orders) ? res.orders : [res];
      const next = new Map(ordersRef.current);
      for (const o of created) next.set(o.id, withReceived(o, null));
      commitOrders(next);
      const first = created[0];
      if (first) {
        selectOrder(first.id);
        setPage('map');
      }
      setAddFeedback({
        text: created.length > 1
          ? `${created.length} tiket berhasil ditambahkan.`
          : `Tiket "${first?.merchant || first?.id}" mulai dipantau!`,
        error: false,
      });
      showToast(created.length > 1 ? `${created.length} pesanan ditambahkan` : 'Pesanan ditambahkan');
    } catch (err) {
      const msg = err.message || 'Gagal memproses link Grab.';
      setAddFeedback({ text: msg, error: true });
      showToast(msg, true);
    } finally {
      addBusyRef.current = false;
      setAddBusy(false);
    }
  }, [commitOrders, selectOrder, setPage, showToast]);

  const askDelete = useCallback((order) => {
    const label = `${order.merchant || 'Pesanan'}${order.booking_code ? ` · ${order.booking_code}` : ''}`;
    setConfirm({
      orderId: order.id,
      title: 'Hapus tiket ini?',
      body: `${label} bakal hilang dari papan dan riwayat. Nggak bisa dibatalin.`,
      okLabel: 'Hapus tiket',
    });
  }, []);

  const confirmDelete = useCallback(async () => {
    const req = confirm;
    if (!req) return;
    setConfirm(null);
    try {
      await apiRequest(`/api/orders/${encodeURIComponent(req.orderId)}`, { method: 'DELETE' });
      const next = new Map(ordersRef.current);
      next.delete(req.orderId);
      if (selectedIdRef.current === req.orderId) {
        selectedIdRef.current = null;
        setSelectedIdState(null);
      }
      setDrawerOrderId((cur) => (cur === req.orderId ? null : cur));
      commitOrders(next);
      showToast('Tiket dihapus');
    } catch (err) {
      showToast(err.message || 'Gagal menghapus pesanan', true);
    }
  }, [confirm, commitOrders, showToast]);

  useEffect(() => {
    const hasNative = typeof window.AndroidBridge?.openSettings === 'function';
    setHasAndroidBridge(hasNative);

    const consumeSharedLink = async () => {
      let link = null;
      try { link = window.AndroidBridge?.consumeSharedLink?.() || null; } catch {}
      if (!link) link = window.__GARP_SHARED_LINK || null;
      if (!link) return;
      window.__GARP_SHARED_LINK = null;
      try {
        const res = await apiRequest('/api/orders', { method: 'POST', body: JSON.stringify({ link }) });
        const created = Array.isArray(res.orders) ? res.orders : [res];
        const next = new Map(ordersRef.current);
        for (const o of created) next.set(o.id, withReceived(o, null));
        commitOrders(next);
        if (created[0]) {
          selectOrder(created[0].id);
          setPage('map');
        }
        showToast('Link Grab ditambahkan');
      } catch (err) {
        setPage('add');
        showToast(err.message || 'Gagal menambah link otomatis', true);
      }
    };

    window.addEventListener('garp-shared-link', consumeSharedLink);
    consumeSharedLink();
    return () => window.removeEventListener('garp-shared-link', consumeSharedLink);
  }, [commitOrders, selectOrder, setPage, showToast]);

  const openAndroidSettings = useCallback(() => {
    try { window.AndroidBridge?.openSettings?.(); } catch {}
  }, []);

  return {
    orders, ordersRef, stats, selectedId, selectOrder, page, setPage, theme, toggleTheme,
    connection, drawerOrderId, setDrawerOrderId, confirm, setConfirm, askDelete, confirmDelete,
    toast, showToast, clearToast, sidebarCollapsed, toggleSidebar, hasAndroidBridge,
    addBusy, addFeedback, setAddFeedback, addOrderFromText, refreshOrder, cycleSelection,
    openAndroidSettings,
  };
}
