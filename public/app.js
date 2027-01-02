/* ==========================================================================
   GARP Frontend — "Satu Tiket" map tracking + airy order list
   Unified SSE Multi-Order State Engine · Zero-Leak SSE · Persistent Light/Dark
   ========================================================================== */
(() => {
  'use strict';

  const ACTIVE_STATUSES = new Set(['prepare', 'allocated', 'ontheway']);
  const STATUS_LABEL = {
    prepare: 'Disiapkan',
    allocated: 'Ke resto',
    ontheway: 'Melaju',
    completed: 'Selesai',
    delivered: 'Tiba',
    cancelled: 'Batal',
    expired: 'Kedaluwarsa',
  };

  const SELECTED_COLOR = '#00B14F';
  const ORDER_COLORS = [
    '#2F6FED', // Blue
    '#F38522', // Orange
    '#7C3AED', // Violet
    '#EE6352', // Coral
    '#0E9AA7', // Teal
  ];

  const MAP_STYLES = {
    light: 'https://tiles.openfreemap.org/styles/positron',
    dark: 'https://tiles.openfreemap.org/styles/dark',
  };

  /* ---------- Application State (Single Source of Truth) ---------- */
  const state = {
    orders: new Map(),
    stats: null,
    selectedId: null,
    page: 'map',
    filter: 'all',
    search: '',
    orderPage: 1,
    analyticsRange: 30,
    theme: document.documentElement.getAttribute('data-theme') || 'light',
    sseConnected: false,
    drawerOrderId: null,
    initialBoundsFitted: false,
    sheetCollapsed: false,
  };

  const $ = (sel) => document.querySelector(sel);
  const $$ = (sel) => document.querySelectorAll(sel);

  /* ---------- Utilities & WIB Formatting ---------- */
  const wibTimeFmt = new Intl.DateTimeFormat('id-ID', {
    timeZone: 'Asia/Jakarta',
    hour: '2-digit',
    minute: '2-digit',
    hour12: false,
  });

  const wibDateTimeFmt = new Intl.DateTimeFormat('id-ID', {
    timeZone: 'Asia/Jakarta',
    day: '2-digit',
    month: 'short',
    hour: '2-digit',
    minute: '2-digit',
    hour12: false,
  });

  const wibFullDateFmt = new Intl.DateTimeFormat('id-ID', {
    timeZone: 'Asia/Jakarta',
    weekday: 'long',
    day: 'numeric',
    month: 'long',
  });

  function fmtWibTime(iso) {
    if (!iso) return '—';
    const d = new Date(iso);
    return Number.isNaN(d.getTime()) ? '—' : `${wibTimeFmt.format(d)} WIB`;
  }

  function fmtWibDateTime(iso) {
    if (!iso) return '—';
    const d = new Date(iso);
    return Number.isNaN(d.getTime()) ? '—' : wibDateTimeFmt.format(d);
  }

  function fmtEta(sec) {
    if (sec == null || !Number.isFinite(sec)) return '—';
    if (sec <= 0) return 'Tiba';
    if (sec < 60) return `${Math.round(sec)} dtk`;
    return `${Math.round(sec / 60)} mnt`;
  }

  function fmtEtaShort(sec) {
    if (sec == null || !Number.isFinite(sec)) return '—';
    if (sec <= 0) return 'Tiba';
    if (sec < 60) return `${Math.round(sec)}d`;
    return `${Math.round(sec / 60)}m`;
  }

  function rupiah(n) {
    return 'Rp ' + Number(n || 0).toLocaleString('id-ID');
  }

  function esc(str) {
    return String(str ?? '').replace(/[&<>"']/g, (c) => (
      { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]
    ));
  }

  function prefersReducedMotion() {
    return typeof window.matchMedia === 'function' && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  }

  function storeOrder(order, prev = state.orders.get(order.id)) {
    if (!order) return;
    if (!order._receivedAt) {
      order._receivedAt =
        prev && prev.eta_seconds === order.eta_seconds && prev._receivedAt ? prev._receivedAt : Date.now();
    }
    state.orders.set(order.id, order);
  }

  function etaRemaining(order) {
    if (!order || order.eta_seconds == null || !Number.isFinite(order.eta_seconds)) return null;
    const elapsed = Math.max(0, (Date.now() - (order._receivedAt || Date.now())) / 1000);
    return Math.max(0, order.eta_seconds - elapsed);
  }

  function fmtEtaFor(order) {
    return fmtEta(etaRemaining(order));
  }

  function fmtEtaShortFor(order) {
    return fmtEtaShort(etaRemaining(order));
  }

  const wibClockFmt = new Intl.DateTimeFormat('id-ID', {
    timeZone: 'Asia/Jakarta', hour: '2-digit', minute: '2-digit', second: '2-digit', hour12: false,
  });

  function tickClock() {
    const t = wibClockFmt.format(new Date());
    $$('[data-clock]').forEach((el) => { el.textContent = t; });
  }

  function tickEtas() {
    $$('[data-eta-id]').forEach((el) => {
      if (!el.dataset.etaId) return;
      const o = state.orders.get(el.dataset.etaId);
      if (o) el.textContent = fmtEtaFor(o);
    });
    $$('[data-eta-short-id]').forEach((el) => {
      const o = state.orders.get(el.dataset.etaShortId);
      if (o) el.textContent = fmtEtaShortFor(o);
    });
  }

  function csvCell(value) {
    const s = String(value ?? '');
    return /[",\r\n]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s;
  }

  function isActiveOrder(o) {
    return o && ACTIVE_STATUSES.has(o.status);
  }

  function sortedOrders() {
    return [...state.orders.values()].sort((a, b) =>
      String(b.created_at || '').localeCompare(String(a.created_at || ''))
    );
  }

  function activeOrders() {
    return sortedOrders().filter(isActiveOrder);
  }

  function colorForOrder(id) {
    if (id === state.selectedId) return SELECTED_COLOR;
    const idx = activeOrders().filter((o) => o.id !== state.selectedId).findIndex((o) => o.id === id);
    if (idx >= 0) return ORDER_COLORS[idx % ORDER_COLORS.length];
    let hash = 0;
    const s = String(id || '');
    for (let i = 0; i < s.length; i++) hash = (hash * 31 + s.charCodeAt(i)) >>> 0;
    return ORDER_COLORS[hash % ORDER_COLORS.length];
  }

  function toast(message, type = 'ok') {
    const stack = $('#toast-stack');
    const el = document.createElement('div');
    el.className = `toast ${type}`;
    el.textContent = message;
    stack.appendChild(el);
    setTimeout(() => {
      el.style.opacity = '0';
      el.style.transform = 'translateY(6px)';
      el.style.transition = 'opacity 0.2s, transform 0.2s';
      setTimeout(() => el.remove(), 220);
    }, 3200);
  }

  /* ---------- API Client ---------- */
  async function apiRequest(path, options = {}) {
    const res = await fetch(path, {
      headers: { 'Content-Type': 'application/json', ...(options.headers || {}) },
      ...options,
    });
    const text = await res.text();
    let data = null;
    try { data = text ? JSON.parse(text) : null; } catch {}
    if (!res.ok) {
      throw new Error(data?.error || `HTTP ${res.status}`);
    }
    return data;
  }

  /* ---------- Theme Management ---------- */
  function applyTheme(theme, { persist = true } = {}) {
    state.theme = theme === 'dark' ? 'dark' : 'light';
    document.documentElement.setAttribute('data-theme', state.theme);
    const meta = document.querySelector('meta[name="theme-color"]');
    if (meta) meta.setAttribute('content', state.theme === 'dark' ? '#101418' : '#FFFFFF');
    if (persist) {
      try { localStorage.setItem('garp-theme', state.theme); } catch {}
    }

    if (map && mapLoadedTheme !== state.theme) {
      mapLoadedTheme = state.theme;
      mapStyleReady = false;
      map.setStyle(MAP_STYLES[state.theme], { diff: false });
    }

    if (state.page === 'analytics') {
      renderAnalytics();
    }
  }

  function toggleTheme() {
    applyTheme(state.theme === 'dark' ? 'light' : 'dark');
  }

  $('#btn-theme').addEventListener('click', toggleTheme);
  $('#btn-map-theme').addEventListener('click', toggleTheme);

  /* ---------- Unified SSE Connection (1 Stream for ALL Orders) ---------- */
  let sseSource = null;
  let sseReconnectTimer = null;
  let sseBackoffMs = 1000;

  function setConnectionStatus(status) {
    state.sseConnected = status === 'connected';
    const dot = $('#conn-dot');
    if (!dot) return;
    dot.classList.remove('connected', 'offline');
    if (status === 'connected') {
      dot.classList.add('connected');
      dot.title = 'Live — tersambung';
    } else if (status === 'offline') {
      dot.classList.add('offline');
      dot.title = 'Menyambung ulang…';
    } else {
      dot.title = 'Menghubungkan…';
    }
  }

  function connectStream() {
    if (sseSource) {
      try { sseSource.close(); } catch {}
      sseSource = null;
    }
    if (sseReconnectTimer) {
      clearTimeout(sseReconnectTimer);
      sseReconnectTimer = null;
    }

    setConnectionStatus('connecting');
    const es = new EventSource('/api/stream');
    sseSource = es;

    es.onopen = () => {
      sseBackoffMs = 1000;
      setConnectionStatus('connected');
    };

    es.addEventListener('snapshot', (ev) => {
      try {
        const snap = JSON.parse(ev.data);
        const prevOrders = new Map(state.orders);
        state.orders.clear();
        for (const o of snap.orders || []) {
          storeOrder(o, prevOrders.get(o.id));
        }
        state.stats = snap.stats || null;
        reconcileSelection();
        renderAll({ fitInitial: !state.initialBoundsFitted });
      } catch (e) {
        console.error('[sse snapshot]', e);
      }
    });

    es.addEventListener('order', (ev) => {
      try {
        const order = JSON.parse(ev.data);
        const prev = state.orders.get(order.id);
        storeOrder(order, prev);

        if (prev && isActiveOrder(prev) && !isActiveOrder(order)) {
          toast(`${order.merchant || 'Pesanan'}: ${STATUS_LABEL[order.status] || order.status}`);
        }

        reconcileSelection();
        renderHeaderBadges();
        renderMapState();
        if (state.page === 'orders') renderOrdersList();
        if (state.drawerOrderId === order.id) openDetailDrawer(order.id, { fetchFresh: false });
      } catch (e) {
        console.error('[sse order]', e);
      }
    });

    es.addEventListener('stats', (ev) => {
      try {
        state.stats = JSON.parse(ev.data);
        if (state.page === 'analytics') renderAnalytics();
      } catch {}
    });

    es.addEventListener('removed', (ev) => {
      try {
        const { id } = JSON.parse(ev.data);
        state.orders.delete(id);
        if (state.selectedId === id) state.selectedId = null;
        if (state.drawerOrderId === id) closeDetailDrawer();
        reconcileSelection();
        renderAll();
      } catch {}
    });

    es.onerror = () => {
      setConnectionStatus('offline');
      try { es.close(); } catch {}
      if (sseSource === es) sseSource = null;

      const delay = sseBackoffMs;
      sseBackoffMs = Math.min(sseBackoffMs * 2, 15000);
      sseReconnectTimer = setTimeout(() => {
        fetchSnapshotFallback();
        connectStream();
      }, delay);
    };
  }

  async function fetchSnapshotFallback() {
    try {
      const [orders, stats] = await Promise.all([
        apiRequest('/api/orders'),
        apiRequest('/api/stats'),
      ]);
      const prevOrders = new Map(state.orders);
      state.orders.clear();
      for (const o of orders) storeOrder(o, prevOrders.get(o.id));
      state.stats = stats;
      reconcileSelection();
      renderAll();
    } catch {}
  }

  function reconcileSelection() {
    const actives = activeOrders();
    if (actives.length === 0) {
      state.selectedId = null;
      return;
    }
    const current = state.selectedId ? state.orders.get(state.selectedId) : null;
    if (!current || !isActiveOrder(current)) {
      state.selectedId = actives[0].id;
    }
  }

  /* ==========================================================================
     MAPLIBRE MULTI-ORDER MAP ENGINE
     ========================================================================== */
  let map = null;
  let mapStyleReady = false;
  let mapLoadedTheme = null;
  const driverMarkers = new Map();
  const pickupMarkers = new Map();
  const destMarkers = new Map();
  const markerAnims = new WeakMap();

  function animateMarkerTo(marker, lngLat) {
    const from = marker.getLngLat();
    const [toLng, toLat] = lngLat;
    if (!from || prefersReducedMotion()) {
      marker.setLngLat(lngLat);
      return;
    }
    if (Math.abs(from.lng - toLng) < 1e-7 && Math.abs(from.lat - toLat) < 1e-7) return;
    const prev = markerAnims.get(marker);
    if (prev) cancelAnimationFrame(prev);
    const start = performance.now();
    const duration = 900;
    const step = (now) => {
      const t = Math.min(1, (now - start) / duration);
      const ease = 1 - Math.pow(1 - t, 3);
      marker.setLngLat([from.lng + (toLng - from.lng) * ease, from.lat + (toLat - from.lat) * ease]);
      if (t < 1) markerAnims.set(marker, requestAnimationFrame(step));
      else markerAnims.delete(marker);
    };
    markerAnims.set(marker, requestAnimationFrame(step));
  }

  const MAP_PALETTES = {
    light: {
      background: '#F0F1F3',
      water: '#C5DCF0',
      waterway: '#B3CFE8',
      park: '#DCEBD3',
      wood: '#D3E5C8',
      residential: '#F1F2F4',
      building: '#E4E6EA',
      buildingOutline: '#DADDE2',
      roadMinor: '#FFFFFF',
      roadPath: '#FFFFFF',
      roadCasing: '#DCE0E6',
      roadInner: '#FFFFFF',
      motorwayCasing: '#D9DEE5',
      motorwayInner: '#FFFFFF',
      label: '#2A2F35',
      labelHalo: '#FFFFFF',
      roadLabel: '#6B737C',
      waterLabel: '#4F7BA6',
      boundary: '#C6CCD4',
    },
    dark: {
      background: '#14181D',
      water: '#152C40',
      waterway: '#1B3850',
      park: '#17261C',
      wood: '#1A2B20',
      residential: '#171B21',
      building: '#20262E',
      buildingOutline: '#2A323C',
      roadMinor: '#242A33',
      roadPath: '#222831',
      roadCasing: '#2E3641',
      roadInner: '#3A4350',
      motorwayCasing: '#3B4553',
      motorwayInner: '#4A5565',
      label: '#D7DEE7',
      labelHalo: '#14181D',
      roadLabel: '#8C97A3',
      waterLabel: '#7FA8C9',
      boundary: '#333C47',
    },
  };

  function applyMapPalette(theme) {
    if (!map) return;
    const p = MAP_PALETTES[theme === 'dark' ? 'dark' : 'light'];
    const set = (layer, prop, value) => {
      if (!map.getLayer(layer)) return;
      try { map.setPaintProperty(layer, prop, value); } catch {}
    };

    set('background', 'background-color', p.background);
    set('water', 'fill-color', p.water);
    set('waterway', 'line-color', p.waterway);
    for (const id of ['park', 'landuse_park']) set(id, 'fill-color', p.park);
    set('landcover_wood', 'fill-color', p.wood);
    set('landuse_residential', 'fill-color', p.residential);
    set('building', 'fill-color', p.building);
    set('building', 'fill-outline-color', p.buildingOutline);
    set('highway_path', 'line-color', p.roadPath);
    set('highway_minor', 'line-color', p.roadMinor);
    set('highway_major_casing', 'line-color', p.roadCasing);
    set('highway_major_inner', 'line-color', p.roadInner);
    set('highway_major_subtle', 'line-color', p.roadCasing);
    set('highway_motorway_casing', 'line-color', p.motorwayCasing);
    set('highway_motorway_inner', 'line-color', p.motorwayInner);
    set('highway_motorway_subtle', 'line-color', p.motorwayCasing);
    set('tunnel_motorway_casing', 'line-color', p.motorwayCasing);
    set('tunnel_motorway_inner', 'line-color', p.motorwayInner);
    set('highway_motorway_bridge_casing', 'line-color', p.motorwayCasing);
    set('highway_motorway_bridge_inner', 'line-color', p.motorwayInner);

    const labelIds = [
      'label_other', 'label_village', 'label_town', 'label_city', 'label_city_capital',
      'label_state', 'label_country_1', 'label_country_2', 'label_country_3',
      'place_other', 'place_suburb', 'place_village', 'place_town', 'place_city',
      'place_city_large', 'place_state', 'place_country_other', 'place_country_minor',
      'place_country_major',
    ];
    for (const id of labelIds) {
      set(id, 'text-color', p.label);
      set(id, 'text-halo-color', p.labelHalo);
    }
    for (const id of ['highway-name-path', 'highway-name-minor', 'highway-name-major', 'highway_name_other', 'highway_name_motorway']) {
      set(id, 'text-color', p.roadLabel);
      set(id, 'text-halo-color', p.labelHalo);
    }
    for (const id of ['water_name_line_label', 'water_name_point_label', 'waterway_line_label', 'water_name']) {
      set(id, 'text-color', p.waterLabel);
      set(id, 'text-halo-color', p.labelHalo);
    }
    set('airport', 'text-color', p.roadLabel);
    set('airport', 'text-halo-color', p.labelHalo);
    for (const id of ['boundary_2', 'boundary_3', 'boundary_disputed', 'boundary_state', 'boundary_country_z0-4', 'boundary_country_z5-']) {
      set(id, 'line-color', p.boundary);
    }
  }

  function ensureRoutesRestored() {
    if (!map) return;
    if (!map.isStyleLoaded()) return;
    mapStyleReady = true;
    setupRouteLayers();
    renderMapRoutes();
  }

  function hasWebGL() {
    try {
      const probe = document.createElement('canvas');
      return !!(
        window.WebGLRenderingContext &&
        (probe.getContext('webgl') || probe.getContext('experimental-webgl'))
      );
    } catch {
      return false;
    }
  }

  // Shows a readable message inside the map stage instead of silent white screen.
  function showMapFallback(message) {
    const stage = $('.map-stage');
    if (!stage) return;
    let box = $('#map-fallback');
    if (!box) {
      box = document.createElement('div');
      box.id = 'map-fallback';
      box.className = 'map-fallback';
      box.innerHTML =
        '<div class="map-fallback-card">' +
        '<strong>Peta tidak tersedia</strong>' +
        '<p id="map-fallback-msg"></p>' +
        '<button class="btn sm" id="map-fallback-retry" type="button">Muat ulang</button>' +
        '</div>';
      stage.appendChild(box);
      box.querySelector('#map-fallback-retry').addEventListener('click', () => location.reload());
    }
    box.querySelector('#map-fallback-msg').textContent = message;
    box.classList.remove('hidden');
  }

  function initMap() {
    if (map) return;
    if (typeof maplibregl === 'undefined') {
      showMapFallback('Pustaka peta gagal dimuat. Pastikan file /vendor/maplibre-gl.js ada di server GARP.');
      return;
    }
    if (!hasWebGL()) {
      showMapFallback('WebGL tidak tersedia di perangkat ini, jadi peta tidak bisa digambar. Daftar Pesanan tetap berfungsi.');
      return;
    }

    mapLoadedTheme = state.theme;
    map = new maplibregl.Map({
      container: 'bigmap',
      style: MAP_STYLES[state.theme],
      center: [106.8166, -6.2245],
      zoom: 13.2,
      attributionControl: { compact: true },
    });

    // A failed style/tile fetch used to leave the canvas blank white with no explanation.
    map.on('error', (ev) => {
      const msg = String((ev && ev.error && ev.error.message) || '');
      if (/webgl|style|Failed to fetch|NetworkError|404/i.test(msg)) {
        showMapFallback('Peta tidak bisa dimuat. Cek koneksi internet perangkat lalu coba lagi.');
      }
    });

    map.dragRotate.disable();
    map.touchZoomRotate.disableRotation();

    map.on('style.load', () => {
      mapStyleReady = true;
      applyMapPalette(state.theme);
      setupRouteLayers();
      renderMapRoutes();
    });

    // Redundant safety hooks so route paths NEVER vanish after a Light/Dark switch
    map.on('styledata', () => {
      if (map.isStyleLoaded() && (!map.getSource('routes-bg') || !map.getSource('routes-selected'))) {
        ensureRoutesRestored();
      }
    });

    map.on('idle', () => {
      if ((!map.getSource('routes-bg') || !map.getSource('routes-selected')) && activeOrders().length > 0) {
        ensureRoutesRestored();
      }
    });

    map.on('load', () => {
      mapStyleReady = true;
      applyMapPalette(state.theme);
      setupRouteLayers();
      renderMapState();
      if (!state.initialBoundsFitted && activeOrders().length > 0) {
        fitAllActive({ duration: 600 });
        state.initialBoundsFitted = true;
      }
    });
  }

  function setupRouteLayers() {
    if (!map || !mapStyleReady) return;
    const emptyFc = { type: 'FeatureCollection', features: [] };
    const casingColor = state.theme === 'dark' ? '#0E1216' : '#FFFFFF';
    const dashColor = state.theme === 'dark' ? '#E6FFF0' : '#FFFFFF';

    if (!map.getSource('routes-bg')) {
      map.addSource('routes-bg', { type: 'geojson', data: emptyFc });
    }
    if (!map.getLayer('routes-bg-line')) {
      map.addLayer({
        id: 'routes-bg-line',
        type: 'line',
        source: 'routes-bg',
        layout: { 'line-cap': 'round', 'line-join': 'round' },
        paint: {
          'line-color': ['get', 'color'],
          'line-width': 3.5,
          'line-opacity': 0.55,
          'line-dasharray': [1.5, 2.2],
        },
      });
    }

    if (!map.getSource('routes-selected')) {
      map.addSource('routes-selected', { type: 'geojson', data: emptyFc });
    }
    if (!map.getLayer('routes-sel-casing')) {
      map.addLayer({
        id: 'routes-sel-casing',
        type: 'line',
        source: 'routes-selected',
        layout: { 'line-cap': 'round', 'line-join': 'round' },
        paint: {
          'line-color': casingColor,
          'line-width': 9.5,
          'line-opacity': 0.95,
        },
      });
    }
    if (!map.getLayer('routes-sel-line')) {
      map.addLayer({
        id: 'routes-sel-line',
        type: 'line',
        source: 'routes-selected',
        layout: { 'line-cap': 'round', 'line-join': 'round' },
        paint: {
          'line-color': ['get', 'color'],
          'line-width': 6,
          'line-opacity': 1,
        },
      });
    }
    if (!map.getLayer('routes-sel-dash')) {
      map.addLayer({
        id: 'routes-sel-dash',
        type: 'line',
        source: 'routes-selected',
        layout: { 'line-cap': 'round', 'line-join': 'round' },
        paint: {
          'line-color': dashColor,
          'line-width': 2.2,
          'line-opacity': 0.9,
          'line-dasharray': [0, 4, 3],
        },
      });
    }
    if (map.getLayer('routes-sel-casing')) {
      map.setPaintProperty('routes-sel-casing', 'line-color', casingColor);
    }
    if (map.getLayer('routes-sel-dash')) {
      map.setPaintProperty('routes-sel-dash', 'line-color', dashColor);
    }
  }

  const DASH_SEQUENCE = [
    [0, 4, 3], [0.5, 4, 2.5], [1, 4, 2], [1.5, 4, 1.5], [2, 4, 1], [2.5, 4, 0.5],
    [3, 4, 0], [0, 0.5, 3, 3.5], [0, 1, 3, 3], [0, 1.5, 3, 2.5], [0, 2, 3, 2],
    [0, 2.5, 3, 1.5], [0, 3, 3, 1], [0, 3.5, 3, 0.5],
  ];
  let dashStep = 0;

  function startDashFlow() {
    if (prefersReducedMotion()) return;
    setInterval(() => {
      if (!map || !mapStyleReady || state.page !== 'map') return;
      if (!map.getLayer('routes-sel-dash')) return;
      const sel = state.selectedId ? state.orders.get(state.selectedId) : null;
      if (!sel || !isActiveOrder(sel)) return;
      dashStep = (dashStep + 1) % DASH_SEQUENCE.length;
      try { map.setPaintProperty('routes-sel-dash', 'line-dasharray', DASH_SEQUENCE[dashStep]); } catch {}
    }, 90);
  }

  function buildRouteFeatures(order, baseColor) {
    const pts = Array.isArray(order.route) && order.route.length > 1
      ? order.route.map(([lat, lng]) => [lng, lat])
      : (order.driver_lat != null && order.dest_lat != null
          ? [[order.driver_lng, order.driver_lat], [order.dest_lng, order.dest_lat]]
          : null);

    if (!pts || pts.length < 2) return [];

    if (Array.isArray(order.traffic) && order.traffic.length === pts.length - 1) {
      const features = [];
      let segStart = 0;
      let curTraffic = order.traffic[0];
      for (let i = 1; i <= order.traffic.length; i++) {
        if (i === order.traffic.length || order.traffic[i] !== curTraffic) {
          features.push({
            type: 'Feature',
            properties: {
              id: order.id,
              color: curTraffic === 1 ? '#F38522' : baseColor,
            },
            geometry: {
              type: 'LineString',
              coordinates: pts.slice(segStart, i + 1),
            },
          });
          segStart = i;
          curTraffic = order.traffic[i];
        }
      }
      return features;
    }

    return [{
      type: 'Feature',
      properties: { id: order.id, color: baseColor },
      geometry: { type: 'LineString', coordinates: pts },
    }];
  }

  function routePoints(order) {
    const pts = Array.isArray(order.route) && order.route.length > 1
      ? order.route.map(([lat, lng]) => [lng, lat])
      : (order.driver_lat != null && order.dest_lat != null
          ? [[order.driver_lng, order.driver_lat], [order.dest_lng, order.dest_lat]]
          : null);
    return pts && pts.length >= 2 ? pts : null;
  }

  function renderMapRoutes() {
    if (!map || !mapStyleReady) return;
    if (!map.getSource('routes-bg') || !map.getSource('routes-selected')) {
      setupRouteLayers();
    }

    const actives = activeOrders();
    const bgFeatures = [];
    const selFeatures = [];

    for (const o of actives) {
      if (o.id === state.selectedId) {
        selFeatures.push(...buildRouteFeatures(o, SELECTED_COLOR));
      } else {
        const pts = routePoints(o);
        if (pts) {
          bgFeatures.push({
            type: 'Feature',
            properties: { id: o.id, color: colorForOrder(o.id) },
            geometry: { type: 'LineString', coordinates: pts },
          });
        }
      }
    }

    map.getSource('routes-bg')?.setData({ type: 'FeatureCollection', features: bgFeatures });
    map.getSource('routes-selected')?.setData({ type: 'FeatureCollection', features: selFeatures });
  }

  function syncMarkersMap(store, desiredEntries, createEl, updateEl) {
    const keepIds = new Set(desiredEntries.map(([id]) => id));
    for (const [id, marker] of store.entries()) {
      if (!keepIds.has(id)) {
        const anim = markerAnims.get(marker);
        if (anim) cancelAnimationFrame(anim);
        marker.remove();
        store.delete(id);
      }
    }
    for (const [id, lngLat, payload] of desiredEntries) {
      let marker = store.get(id);
      if (!marker) {
        const el = createEl(id, payload);
        marker = new maplibregl.Marker({ element: el, anchor: 'center' })
          .setLngLat(lngLat)
          .addTo(map);
        store.set(id, marker);
        updateEl(el, payload);
      } else {
        animateMarkerTo(marker, lngLat);
        updateEl(marker.getElement(), payload);
      }
    }
  }

  function driverKey(o) {
    return (o.driver_plate || o.driver_name || '').trim().toLowerCase() || `order-${o.id}`;
  }

  function shortDriverName(o) {
    return String(o.driver_name || 'Driver').trim().split(/\s+/)[0] || 'Driver';
  }

  function renderMapMarkers() {
    if (!map) return;
    const actives = activeOrders();

    const groups = new Map();
    for (const o of actives) {
      if (o.driver_lat == null || o.driver_lng == null) continue;
      const key = driverKey(o);
      if (!groups.has(key)) groups.set(key, []);
      groups.get(key).push(o);
    }
    const driverEntries = [];
    for (const [key, list] of groups) {
      const selInGroup = list.find((o) => o.id === state.selectedId);
      const anchor = selInGroup || list[0];
      driverEntries.push([key, [anchor.driver_lng, anchor.driver_lat], { orders: list, selected: !!selInGroup, anchor }]);
    }

    syncMarkersMap(
      driverMarkers,
      driverEntries,
      () => {
        const wrap = document.createElement('div');
        wrap.className = 'driver-marker';
        wrap.innerHTML = `
          <div class="driver-pin">
            <svg><use href="#i-scooter"/></svg>
            <span class="driver-count hidden"></span>
          </div>
          <div class="driver-label"></div>
        `;
        wrap.addEventListener('click', (e) => {
          e.stopPropagation();
          const payload = wrap._payload;
          if (!payload || !payload.orders.length) return;
          const sel = payload.orders.find((o) => o.id === state.selectedId);
          const next = sel && payload.orders.length > 1
            ? payload.orders[(payload.orders.indexOf(sel) + 1) % payload.orders.length]
            : (sel || payload.orders[0]);
          selectOrder(next.id, { fly: true });
        });
        return wrap;
      },
      (el, { orders, selected, anchor }) => {
        el._payload = { orders };
        el.classList.toggle('selected', selected);
        el.style.setProperty('--pin-color', selected ? SELECTED_COLOR : colorForOrder(anchor.id));
        el.style.zIndex = selected ? '5' : '2';
        const countEl = el.querySelector('.driver-count');
        if (orders.length > 1) {
          countEl.textContent = String(orders.length);
          countEl.classList.remove('hidden');
        } else {
          countEl.classList.add('hidden');
        }
        const label = el.querySelector('.driver-label');
        label.textContent = `${shortDriverName(anchor)} · ${fmtEtaShortFor(anchor)}`;
      }
    );

    const sel = state.selectedId ? state.orders.get(state.selectedId) : null;
    const selActive = sel && isActiveOrder(sel);

    const pickupEntries =
      selActive && sel.pickup_lat != null && sel.pickup_lng != null
        ? [[sel.id, [sel.pickup_lng, sel.pickup_lat], { title: sel.merchant || 'Restoran' }]]
        : [];

    syncMarkersMap(
      pickupMarkers,
      pickupEntries,
      (_id, { title }) => {
        const el = document.createElement('div');
        el.className = 'poi-marker store';
        el.title = `Resto: ${title}`;
        el.innerHTML = '<svg><use href="#i-store"/></svg>';
        return el;
      },
      (el, { title }) => {
        el.title = `Resto: ${title}`;
      }
    );

    const destEntries =
      selActive && sel.dest_lat != null && sel.dest_lng != null
        ? [[sel.id, [sel.dest_lng, sel.dest_lat], { title: sel.dest_text || 'Tujuan' }]]
        : [];

    syncMarkersMap(
      destMarkers,
      destEntries,
      (_id, { title }) => {
        const el = document.createElement('div');
        el.className = 'poi-marker';
        el.title = `Tujuan: ${title}`;
        el.innerHTML = '<svg><use href="#i-home"/></svg>';
        return el;
      },
      (el, { title }) => {
        el.title = `Tujuan: ${title}`;
      }
    );
  }

  function fitBoundsForPoints(pts, { maxZoom = 16, duration = 650 } = {}) {
    if (!map || !pts.length) return;
    const bounds = pts.reduce(
      (b, coord) => b.extend(coord),
      new maplibregl.LngLatBounds(pts[0], pts[0])
    );
    const isMobile = window.innerWidth <= 900;
    let padding;
    if (isMobile) {
      const cardEl = $('#inspector-card');
      const ch = cardEl && !cardEl.classList.contains('hidden') ? cardEl.getBoundingClientRect().height : 0;
      const bottom = Math.min(window.innerHeight * 0.56, Math.max(150, ch + 24));
      padding = { top: 88, bottom, left: 44, right: 44 };
    } else {
      padding = { top: 76, bottom: 64, left: 430, right: 70 };
    }
    map.fitBounds(bounds, { padding, maxZoom, duration });
  }

  function fitOrder(order, opts = {}) {
    if (!order) return;
    const pts = [];
    if (order.driver_lat != null && order.driver_lng != null) pts.push([order.driver_lng, order.driver_lat]);
    if (order.dest_lat != null && order.dest_lng != null) pts.push([order.dest_lng, order.dest_lat]);
    if (order.pickup_lat != null && order.pickup_lng != null) pts.push([order.pickup_lng, order.pickup_lat]);
    if (Array.isArray(order.route)) {
      for (const [lat, lng] of order.route) pts.push([lng, lat]);
    }
    fitBoundsForPoints(pts, { maxZoom: 16.5, ...opts });
  }

  function fitAllActive(opts = {}) {
    const actives = activeOrders();
    const pts = [];
    for (const o of actives) {
      if (o.driver_lat != null && o.driver_lng != null) pts.push([o.driver_lng, o.driver_lat]);
      if (o.dest_lat != null && o.dest_lng != null) pts.push([o.dest_lng, o.dest_lat]);
      if (Array.isArray(o.route)) {
        for (const [lat, lng] of o.route) pts.push([lng, lat]);
      }
    }
    fitBoundsForPoints(pts, { maxZoom: actives.length > 1 ? 15.2 : 16, ...opts });
  }

  function selectOrder(id, { fly = true } = {}) {
    const order = state.orders.get(id);
    if (!order) return;
    state.selectedId = id;
    renderMapState();
    if (fly && isActiveOrder(order)) {
      fitOrder(order);
    }
  }

  function cycleOrder(dir) {
    const actives = activeOrders();
    if (actives.length < 2) return;
    const idx = actives.findIndex((o) => o.id === state.selectedId);
    const next = actives[(idx + dir + actives.length) % actives.length];
    selectOrder(next.id, { fly: true });
  }

  /* ---------- Ticket Card (Satu Tiket) ---------- */
  function syncSheetCollapseClass() {
    const card = $('#inspector-card');
    const isMobile = window.innerWidth <= 900;
    const collapsed = isMobile ? state.sheetCollapsed : false;
    card.classList.toggle('collapsed', collapsed);
  }

  function headlineFor(order) {
    switch (order.status) {
      case 'prepare': return 'Resto lagi siapin pesanan';
      case 'allocated': return 'Driver lagi ke resto';
      case 'ontheway': return 'Driver lagi ke lokasi';
      case 'completed':
      case 'delivered': return 'Pesanan udah sampai';
      case 'cancelled': return 'Pesanan dibatalin';
      case 'expired': return 'Pesanan kedaluwarsa';
      default: return order.status_message || 'Pesanan lagi diproses';
    }
  }

  function renderMapChrome() {
    const actives = activeOrders();
    $('#map-empty').classList.toggle('hidden', actives.length > 0);
    $('#btn-fit-all').classList.toggle('hidden', actives.length <= 1);
  }

  function renderInspectorCard() {
    const card = $('#inspector-card');
    const order = state.selectedId ? state.orders.get(state.selectedId) : null;

    if (!order || !isActiveOrder(order)) {
      card.classList.add('hidden');
      return;
    }

    card.classList.remove('hidden');
    syncSheetCollapseClass();

    const actives = activeOrders();
    const idx = actives.findIndex((o) => o.id === order.id);
    $('#ic-pager-wrap').classList.toggle('hidden', actives.length <= 1);
    $('#ic-pager').textContent = `${idx + 1} / ${actives.length}`;

    const badge = $('#ic-badge');
    badge.textContent = STATUS_LABEL[order.status] || order.status;
    badge.className = `status-pill ${order.status}`;

    $('#ic-headline').textContent = headlineFor(order);

    const etaSub = $('#ic-eta-sub');
    const etaEl = $('#ic-eta');
    const rem = etaRemaining(order);
    let sub;
    let etaText = '';
    if (rem != null) {
      const arrival = wibTimeFmt.format(new Date(Date.now() + rem * 1000));
      if (order.status === 'allocated') sub = `Driver sampai resto sekitar ${arrival}`;
      else if (order.status === 'prepare') sub = `Siap diambil sekitar ${arrival}`;
      else sub = `Sampai sekitar ${arrival}`;
      etaText = fmtEtaFor(order);
    } else {
      sub = 'Lagi nunggu estimasi dari Grab';
    }
    etaSub.textContent = sub;
    etaEl.textContent = etaText;
    etaEl.dataset.etaId = rem != null ? order.id : '';

    const stage = { prepare: 0, allocated: 1, ontheway: 2, completed: 3, delivered: 3 }[order.status];
    $$('#ic-segs i').forEach((seg, i) => {
      let cls = '';
      if (stage != null) {
        if (stage === 3 || i < stage) cls = 'done';
        else if (i === stage) cls = 'now';
      }
      seg.className = cls;
    });

    const img = $('#ic-photo');
    const scooter = $('#ic-scooter');
    if (order.driver_photo) {
      if (img.getAttribute('src') !== order.driver_photo) img.src = order.driver_photo;
      img.classList.remove('hidden');
      scooter.classList.add('hidden');
      img.onerror = () => {
        img.classList.add('hidden');
        scooter.classList.remove('hidden');
      };
    } else {
      img.classList.add('hidden');
      scooter.classList.remove('hidden');
    }

    $('#ic-merchant').textContent = order.merchant || 'Menunggu data merchant…';
    $('#ic-code').textContent = order.booking_code || order.short_code || order.id;
    $('#ic-caveat').classList.toggle('hidden', !order.multi_stop);

    $('#ic-driver').textContent = order.driver_name || 'Mencari driver…';
    const meta = [order.driver_vehicle, order.driver_plate].filter(Boolean).join(' · ');
    $('#ic-sub').textContent = meta || (order.driver_name ? 'Driver GrabFood' : 'Menunggu driver');

    const ratingEl = $('#ic-rating');
    if (order.driver_rating) {
      ratingEl.innerHTML = `<svg class="ic"><use href="#i-star"/></svg>${Number(order.driver_rating).toFixed(1)}`;
    } else {
      ratingEl.innerHTML = '';
    }

    const grabLink = $('#ic-open-grab');
    grabLink.href = order.link || '#';
    grabLink.classList.toggle('hidden', !order.link);
  }

  function renderMapState() {
    renderMapChrome();
    renderInspectorCard();
    renderMapMarkers();
    renderMapRoutes();
  }

  function renderHeaderBadges() {
    const count = activeOrders().length;
    const navBadge = $('#nav-active-badge');
    const mobBadge = $('#mob-active-badge');
    navBadge.textContent = String(count);
    mobBadge.textContent = String(count);
    navBadge.classList.toggle('hidden', count === 0);
    mobBadge.classList.toggle('hidden', count === 0);
  }

  /* ==========================================================================
     PAGE 2: ORDERS AIRY LIST
     ========================================================================== */
  const PAGE_SIZE = 15;

  function filteredOrders() {
    const q = state.search.toLowerCase().trim();
    return sortedOrders().filter((o) => {
      if (state.filter === 'active' && !isActiveOrder(o)) return false;
      if (state.filter === 'completed' && !['completed', 'delivered'].includes(o.status)) return false;
      if (state.filter === 'cancelled' && !['cancelled', 'expired'].includes(o.status)) return false;
      if (q) {
        const hay = `${o.merchant || ''} ${o.booking_code || ''} ${o.driver_name || ''} ${o.dest_text || ''} ${o.id}`.toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });
  }

  function renderOrdersList() {
    const all = sortedOrders();
    const list = filteredOrders();
    const total = list.length;
    const pages = Math.max(1, Math.ceil(total / PAGE_SIZE));
    if (state.orderPage > pages) state.orderPage = pages;

    const slice = list.slice((state.orderPage - 1) * PAGE_SIZE, state.orderPage * PAGE_SIZE);
    $('#orders-subtitle').textContent = `${state.orders.size} tiket · ${activeOrders().length} aktif`;

    const counts = {
      all: all.length,
      active: all.filter(isActiveOrder).length,
      completed: all.filter((o) => ['completed', 'delivered'].includes(o.status)).length,
      cancelled: all.filter((o) => ['cancelled', 'expired'].includes(o.status)).length,
    };
    $$('#status-filters .pill').forEach((p) => {
      const n = counts[p.dataset.filter];
      p.dataset.count = n ? String(n) : '';
    });

    const container = $('#orders-list');
    const empty = $('#orders-empty');
    const pager = $('#orders-pager');

    empty.classList.toggle('hidden', slice.length > 0);
    pager.classList.toggle('hidden', total <= PAGE_SIZE);

    container.innerHTML = slice.map((o) => {
      const active = isActiveOrder(o);
      const color = active ? colorForOrder(o.id) : null;
      const statusText = STATUS_LABEL[o.status] || o.status;
      const hasEta = active && etaRemaining(o) != null;
      const subParts = [o.booking_code || o.id, o.driver_name].filter(Boolean);
      const etaCell = active && hasEta
        ? `<span data-eta-id="${esc(o.id)}">${esc(fmtEtaFor(o))}</span>`
        : esc(fmtWibDateTime(o.created_at));

      return `
        <div class="order-row ${active ? 'is-active' : ''}" role="listitem" data-open-id="${esc(o.id)}" ${color ? `style="--row-color:${color}"` : ''}>
          <span class="or-dot" aria-hidden="true"></span>

          <div class="or-main">
            <div class="or-name">${esc(o.merchant || 'Menunggu data…')}</div>
            <div class="or-sub mono">${esc(subParts.join(' · '))}</div>
          </div>

          <div class="or-status">
            <span class="status-pill ${esc(o.status)}">${esc(statusText)}</span>
          </div>

          <div class="or-eta">${etaCell}</div>

          <div class="or-actions">
            ${active ? `<button class="btn sm" data-map-id="${esc(o.id)}" type="button">Peta</button>` : ''}
            <button class="btn sm ghost" data-detail-id="${esc(o.id)}" type="button">Detail</button>
            <button class="btn sm ghost" data-del-id="${esc(o.id)}" type="button" aria-label="Hapus tiket">Hapus</button>
          </div>
        </div>
      `;
    }).join('');

    container.querySelectorAll('.order-row[data-open-id]').forEach((row) => {
      row.addEventListener('click', (e) => {
        if (e.target.closest('button')) return;
        openDetailDrawer(row.dataset.openId);
      });
    });
    container.querySelectorAll('[data-map-id]').forEach((btn) => {
      btn.addEventListener('click', () => {
        setPage('map');
        selectOrder(btn.dataset.mapId, { fly: true });
      });
    });
    container.querySelectorAll('[data-detail-id]').forEach((btn) => {
      btn.addEventListener('click', () => openDetailDrawer(btn.dataset.detailId));
    });
    container.querySelectorAll('[data-del-id]').forEach((btn) => {
      btn.addEventListener('click', () => handleDeleteOrder(btn.dataset.delId));
    });

    if (total > PAGE_SIZE) {
      const start = (state.orderPage - 1) * PAGE_SIZE + 1;
      const end = Math.min(total, state.orderPage * PAGE_SIZE);
      $('#pager-info').textContent = `${start}–${end} / ${total}`;
      const btns = $('#pager-btns');
      btns.innerHTML = `
        <button class="pager-btn" id="pg-prev" ${state.orderPage <= 1 ? 'disabled' : ''}>‹</button>
        <span class="pager-btn active mono">${state.orderPage}/${pages}</span>
        <button class="pager-btn" id="pg-next" ${state.orderPage >= pages ? 'disabled' : ''}>›</button>
      `;
      $('#pg-prev')?.addEventListener('click', () => { state.orderPage--; renderOrdersList(); });
      $('#pg-next')?.addEventListener('click', () => { state.orderPage++; renderOrdersList(); });
    }
  }

  /* ==========================================================================
     PAGE 3: ANALYTICS (WIB + Theme-Synced Chart.js)
     ========================================================================== */
  let dailyChart = null;

  function buildLastNDays(dailyMap, days) {
    const out = [];
    const now = new Date();
    const wibDayFmt = new Intl.DateTimeFormat('en-CA', {
      timeZone: 'Asia/Jakarta', year: 'numeric', month: '2-digit', day: '2-digit',
    });
    const labelFmt = new Intl.DateTimeFormat('id-ID', {
      timeZone: 'Asia/Jakarta', day: 'numeric', month: 'short',
    });

    for (let i = days - 1; i >= 0; i--) {
      const d = new Date(now.getTime() - i * 86400000);
      const key = wibDayFmt.format(d);
      out.push({ key, label: labelFmt.format(d), count: (dailyMap && dailyMap[key]) || 0 });
    }
    return out;
  }

  function renderAnalytics() {
    const s = state.stats;
    if (!s) return;
    const range = state.analyticsRange || 30;

    $('#kpi-today').textContent = String(s.today_count ?? 0);
    $('#kpi-today-date').textContent = s.today
      ? wibFullDateFmt.format(new Date(`${s.today}T00:00:00+07:00`))
      : 'Hari ini (WIB)';
    const activeN = s.active ?? 0;
    const heroFoot = $('#hero-foot');
    if (heroFoot) {
      heroFoot.textContent = activeN > 0
        ? `${activeN} pengantaran lagi jalan`
        : 'Belum ada yang jalan saat ini';
    }
    $('#kpi-active').textContent = String(activeN);
    $('#kpi-total').textContent = String(s.total ?? 0);
    $('#kpi-completed').textContent = String(s.completed ?? 0);
    $('#kpi-cancelled').textContent = String(s.cancelled ?? 0);
    $('#kpi-value').textContent = rupiah(s.value);
    $('#kpi-avg-eta').textContent = s.avg_eta_seconds ? fmtEta(s.avg_eta_seconds) : '—';

    const series = buildLastNDays(s.daily, range);
    const sum = series.reduce((acc, d) => acc + d.count, 0);
    const peak = series.reduce((best, d) => (d.count > (best?.count ?? -1) ? d : best), null);
    $('#daily-note').textContent = peak && peak.count > 0
      ? `${sum} pesanan dalam ${range} hari · puncak ${peak.label} (${peak.count})`
      : `${sum} pesanan dalam ${range} hari terakhir`;

    const cs = getComputedStyle(document.documentElement);
    const cssVar = (name, fallback) => (cs.getPropertyValue(name).trim() || fallback);
    const green = cssVar('--green', '#00B14F');
    const greenDark = cssVar('--green-dark', '#00804A');
    const ink = cssVar('--ink', '#161A1D');
    const muted = cssVar('--muted', '#697078');
    const gridLine = cssVar('--border-soft', '#F0F2F5');
    const surface = cssVar('--surface', '#FFFFFF');
    const reduced = prefersReducedMotion();

    if (typeof Chart !== 'undefined') {
      if (dailyChart) dailyChart.destroy();
      dailyChart = new Chart($('#chart-daily'), {
        type: 'bar',
        data: {
          labels: series.map((d) => d.label),
          datasets: [{
            data: series.map((d) => d.count),
            backgroundColor: green,
            hoverBackgroundColor: greenDark,
            borderRadius: 6,
            borderSkipped: false,
            maxBarThickness: 22,
            categoryPercentage: 0.74,
            barPercentage: 0.82,
          }],
        },
        options: {
          maintainAspectRatio: false,
          animation: reduced ? false : { duration: 420, easing: 'easeOutQuart' },
          plugins: {
            legend: { display: false },
            tooltip: {
              displayColors: false,
              backgroundColor: ink,
              titleColor: surface,
              bodyColor: surface,
              borderWidth: 0,
              cornerRadius: 10,
              padding: 10,
              titleFont: { family: 'Inter', size: 11, weight: '600' },
              bodyFont: { family: 'JetBrains Mono', size: 11 },
              callbacks: { label: (ctx) => `${ctx.parsed.y} pesanan` },
            },
          },
          scales: {
            y: {
              beginAtZero: true,
              ticks: { color: muted, precision: 0, font: { family: 'JetBrains Mono', size: 9.5 }, padding: 6 },
              grid: { color: gridLine, drawTicks: false, tickLength: 0 },
              border: { display: false },
            },
            x: {
              ticks: {
                color: muted,
                maxRotation: 0,
                autoSkip: true,
                maxTicksLimit: range > 30 ? 9 : 7,
                font: { family: 'JetBrains Mono', size: 9.5 },
                padding: 4,
              },
              grid: { display: false },
              border: { display: false },
            },
          },
        },
      });
    }

    const topEl = $('#top-merchants');
    const top = (s.top_merchants || []).slice(0, 5);
    if (!top.length) {
      topEl.innerHTML = '<li class="rank-empty">Belum ada data merchant.</li>';
    } else {
      topEl.innerHTML = top.map((m, i) => `
        <li class="rank-row">
          <span class="rank-num">${String(i + 1).padStart(2, '0')}</span>
          <span class="rank-name" title="${esc(m.name)}">${esc(m.name)}</span>
          <span class="rank-count">${m.count}×</span>
        </li>
      `).join('');
    }

    const distEl = $('#status-dist');
    const bd = s.status_breakdown || {};
    const rows = [
      { key: 'ontheway', label: 'Melaju', color: 'var(--green)' },
      { key: 'allocated', label: 'Ke resto', color: 'var(--orange)' },
      { key: 'prepare', label: 'Disiapkan', color: 'var(--blue)' },
      { key: 'completed', label: 'Selesai', color: 'var(--slate)' },
      { key: 'cancelled', label: 'Batal', color: 'var(--coral)' },
      { key: 'expired', label: 'Kedaluwarsa', color: 'var(--faint)' },
    ];
    const totalAll = Math.max(1, s.total || 0);
    const segments = rows.filter((r) => (bd[r.key] || 0) > 0);
    const stack = segments.length
      ? segments.map((r) => `<i style="width:${((bd[r.key] || 0) / totalAll) * 100}%;background:${r.color}" title="${r.label} ${bd[r.key] || 0}"></i>`).join('')
      : '<i class="dist-empty"></i>';
    distEl.innerHTML = `
      <div class="dist-stack">${stack}</div>
      <ul class="dist-legend">
        ${rows.map((r) => `
          <li>
            <span class="dist-swatch" style="background:${r.color}"></span>
            <span class="dist-name">${r.label}</span>
            <b>${bd[r.key] || 0}</b>
          </li>`).join('')}
      </ul>
    `;
  }

  $$('#analytics-range .range-pill').forEach((btn) => {
    btn.addEventListener('click', () => {
      state.analyticsRange = Number(btn.dataset.range) || 30;
      $$('#analytics-range .range-pill').forEach((b) => b.classList.toggle('active', b === btn));
      renderAnalytics();
    });
  });

  /* ==========================================================================
     PAGE 4: ADD LINK
     ========================================================================== */
  const GRAB_URL_PREVIEW_RE = /https:\/\/(?:app\.grab\.com\/(?:s\/[A-Za-z0-9_-]+|open\?[^\s<>()]+)|sharelocation\.grab\.com\/o\/[A-Za-z0-9]+)/gi;

  function updateDetectedUrls() {
    const text = $('#add-input').value;
    const matches = [...new Set((text.match(GRAB_URL_PREVIEW_RE) || []).map((u) => u.replace(/[).,!'"\]}>]+$/g, '')))];
    const box = $('#detected-urls');
    if (!matches.length) {
      box.classList.add('hidden');
      box.innerHTML = '';
      return;
    }
    box.classList.remove('hidden');
    box.innerHTML = matches.map((u) => `<span class="url-chip">✓ ${esc(u.replace(/^https:\/\//, ''))}</span>`).join('');
  }

  $('#add-input').addEventListener('input', updateDetectedUrls);

  $('#btn-add-dummy')?.addEventListener('click', () => {
    const input = $('#add-input');
    input.value = 'Lacak pesanan saya dari Warung Soto Ambyar. https://app.grab.com/s/6fErEvQn';
    updateDetectedUrls();
    input.focus();
  });

  $('#btn-add-paste').addEventListener('click', async () => {
    try {
      const text = await navigator.clipboard.readText();
      if (text) {
        $('#add-input').value = text;
        updateDetectedUrls();
      }
    } catch {
      toast('Izinkan akses clipboard atau tempel manual', 'err');
    }
  });

  $('#add-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const input = $('#add-input').value.trim();
    const fb = $('#add-feedback');
    const btn = $('#btn-submit-add');
    const lbl = $('#add-btn-text');

    if (!input) {
      fb.textContent = 'Tempel share link Grab terlebih dahulu.';
      fb.className = 'form-feedback err';
      return;
    }

    btn.disabled = true;
    lbl.textContent = 'Menghubungkan ke Grab…';
    fb.className = 'form-feedback hidden';

    try {
      const res = await apiRequest('/api/orders', {
        method: 'POST',
        body: JSON.stringify({ link: input }),
      });

      const created = Array.isArray(res.orders) ? res.orders : [res];
      for (const o of created) storeOrder(o);

      $('#add-input').value = '';
      updateDetectedUrls();

      const first = created[0];
      fb.textContent = created.length > 1
        ? `${created.length} tiket berhasil ditambahkan.`
        : `Tiket "${first.merchant || first.id}" mulai dipantau!`;
      fb.className = 'form-feedback ok';

      if (first) {
        state.selectedId = first.id;
        setPage('map');
        renderAll();
        if (isActiveOrder(first)) {
          setTimeout(() => fitOrder(first), 120);
        }
      }
      toast(created.length > 1 ? `${created.length} pesanan ditambahkan` : 'Pesanan ditambahkan');
    } catch (err) {
      fb.textContent = err.message || 'Gagal memproses link Grab.';
      fb.className = 'form-feedback err';
    } finally {
      btn.disabled = false;
      lbl.textContent = 'Pantau';
    }
  });

  /* ==========================================================================
     ORDER DETAIL DRAWER
     ========================================================================== */
  async function openDetailDrawer(id, { fetchFresh = true } = {}) {
    state.drawerOrderId = id;
    $('#detail-backdrop').classList.remove('hidden');

    const order = state.orders.get(id);
    if (order) renderDrawerContents(order);

    if (fetchFresh) {
      try {
        const fresh = await apiRequest(`/api/orders/${encodeURIComponent(id)}`);
        storeOrder(fresh);
        if (state.drawerOrderId === id) renderDrawerContents(fresh);
      } catch {}
    }
  }

  function renderDrawerContents(o) {
    $('#drawer-code').textContent = o.booking_code || o.id;
    $('#drawer-title').textContent = o.merchant || 'Detail Tiket';

    const eventsHtml = Array.isArray(o.events) && o.events.length
      ? `<ul class="timeline">${o.events.map((ev) => `
          <li>
            <span class="tl-time">${esc(fmtWibTime(ev.ts))}</span>
            <span>${esc(ev.text)}</span>
          </li>`).join('')}</ul>`
      : '<p class="te-sub">Belum ada riwayat kejadian.</p>';

    const row = (k, v) => `<div class="kv-row"><span class="kv-k">${k}</span><span class="kv-v">${v}</span></div>`;

    $('#drawer-body').innerHTML = `
      <div class="drawer-section">
        <h4>Status</h4>
        <div class="kv-list">
          ${row('Keadaan', `<span class="status-pill ${esc(o.status)}">${esc(STATUS_LABEL[o.status] || o.status)}</span>`)}
          ${o.status_message ? row('Pesan', esc(o.status_message)) : ''}
          ${row('Estimasi tiba', `<span class="mono" data-eta-id="${esc(o.id)}">${esc(fmtEtaFor(o))}</span>`)}
          ${o.multi_stop ? row('Pengantaran', '<span style="color:var(--orange-ink);font-weight:600">Double order (multi-stop)</span>') : ''}
        </div>
      </div>

      <div class="drawer-section">
        <h4>Driver &amp; Kendaraan</h4>
        <div class="kv-list">
          ${row('Nama', `${esc(o.driver_name || '—')}${o.driver_rating ? ` ★ ${Number(o.driver_rating).toFixed(1)}` : ''}`)}
          ${row('Kendaraan', esc(o.driver_vehicle || '—'))}
          ${row('Plat nomor', `<span class="mono">${esc(o.driver_plate || '—')}</span>`)}
          ${row('Tujuan', esc(o.dest_text || '—'))}
        </div>
      </div>

      <div class="drawer-section">
        <h4>Waktu (WIB)</h4>
        <div class="kv-list">
          ${row('Masuk', `<span class="mono">${esc(fmtWibDateTime(o.created_at))}</span>`)}
          ${row('Diperbarui', `<span class="mono">${esc(fmtWibDateTime(o.updated_at))}</span>`)}
          ${o.complete_time ? row('Selesai', `<span class="mono">${esc(fmtWibDateTime(o.complete_time))}</span>`) : ''}
        </div>
      </div>

      <div class="drawer-section">
        <h4>Log Aktivitas</h4>
        ${eventsHtml}
      </div>
    `;

    const active = isActiveOrder(o);
    $('#drawer-foot').innerHTML = `
      <button class="btn sm ghost" id="dr-delete" type="button">Hapus</button>
      <div class="drawer-foot-actions">
        ${o.link ? `<a class="btn sm" href="${esc(o.link)}" target="_blank" rel="noopener noreferrer">Buka Grab</a>` : ''}
        ${active ? `<button class="btn sm primary" id="dr-focus" type="button">Lihat di Peta</button>` : ''}
      </div>
    `;

    $('#dr-delete')?.addEventListener('click', () => handleDeleteOrder(o.id));
    $('#dr-focus')?.addEventListener('click', () => {
      closeDetailDrawer();
      setPage('map');
      selectOrder(o.id, { fly: true });
    });
  }

  function closeDetailDrawer() {
    state.drawerOrderId = null;
    $('#detail-backdrop').classList.add('hidden');
  }

  $('#drawer-close').addEventListener('click', closeDetailDrawer);
  $('#detail-backdrop').addEventListener('click', (e) => {
    if (e.target === $('#detail-backdrop')) closeDetailDrawer();
  });

  function askConfirm({ title, body, okLabel = 'Hapus' }) {
    return new Promise((resolve) => {
      const dlg = $('#confirm-dialog');
      if (!dlg || typeof dlg.showModal !== 'function') {
        resolve(window.confirm(`${title}\n${body}`));
        return;
      }
      $('#confirm-title').textContent = title;
      $('#confirm-body').textContent = body;
      $('#confirm-ok').textContent = okLabel;
      let settled = false;
      const finish = (value) => {
        if (settled) return;
        settled = true;
        dlg.removeEventListener('close', onClose);
        resolve(value);
      };
      const onClose = () => finish(false);
      $('#confirm-ok').onclick = () => { finish(true); dlg.close(); };
      $('#confirm-cancel').onclick = () => { finish(false); dlg.close(); };
      dlg.addEventListener('close', onClose);
      dlg.showModal();
    });
  }

  async function handleDeleteOrder(id) {
    const order = state.orders.get(id);
    const label = order
      ? `${order.merchant || 'Pesanan'}${order.booking_code ? ` · ${order.booking_code}` : ''}`
      : 'Tiket ini';
    const ok = await askConfirm({
      title: 'Hapus tiket ini?',
      body: `${label} bakal hilang dari papan dan riwayat. Nggak bisa dibatalin.`,
      okLabel: 'Hapus tiket',
    });
    if (!ok) return;
    try {
      await apiRequest(`/api/orders/${encodeURIComponent(id)}`, { method: 'DELETE' });
      state.orders.delete(id);
      if (state.selectedId === id) state.selectedId = null;
      if (state.drawerOrderId === id) closeDetailDrawer();
      reconcileSelection();
      renderAll();
      toast('Tiket dihapus');
    } catch (err) {
      toast(err.message || 'Gagal menghapus pesanan', 'err');
    }
  }

  /* ==========================================================================
     NAVIGATION & INTERACTIONS
     ========================================================================== */
  const PAGE_HASH = { map: '#/peta', orders: '#/pesanan', analytics: '#/analitik', add: '#/tempel' };
  const HASH_PAGE = { '#/peta': 'map', '#/pesanan': 'orders', '#/analitik': 'analytics', '#/tempel': 'add' };

  function pageFromHash() {
    return HASH_PAGE[location.hash] || null;
  }

  function applyPageDom(page) {
    document.body.classList.toggle('page-is-map', page === 'map');
    $$('.page').forEach((el) => el.classList.toggle('active', el.id === `page-${page}`));
    $$('.nav-tab, .mobilebar button').forEach((btn) =>
      btn.classList.toggle('active', btn.dataset.page === page)
    );
  }

  function setPage(page, { updateHash = true } = {}) {
    if (!PAGE_HASH[page]) page = 'map';
    const changed = state.page !== page;
    state.page = page;

    if (changed && document.startViewTransition && !prefersReducedMotion()) {
      try { document.startViewTransition(() => applyPageDom(page)); }
      catch { applyPageDom(page); }
    } else {
      applyPageDom(page);
    }

    if (updateHash && location.hash !== PAGE_HASH[page]) {
      history.pushState(null, '', PAGE_HASH[page]);
    }

    if (page === 'map') {
      setTimeout(() => {
        initMap();
        if (map) map.resize();
        renderMapState();
      }, 40);
    } else if (page === 'orders') {
      renderOrdersList();
    } else if (page === 'analytics') {
      setTimeout(renderAnalytics, 30);
    } else if (page === 'add') {
      if (window.innerWidth > 900) setTimeout(() => $('#add-input')?.focus(), 50);
    }
  }

  window.addEventListener('popstate', () => {
    const p = pageFromHash() || 'map';
    if (p !== state.page) setPage(p, { updateHash: false });
  });
  window.addEventListener('hashchange', () => {
    const p = pageFromHash() || 'map';
    if (p !== state.page) setPage(p, { updateHash: false });
  });

  function renderAll({ fitInitial = false } = {}) {
    renderHeaderBadges();
    renderMapState();
    if (state.page === 'orders') renderOrdersList();
    if (state.page === 'analytics') renderAnalytics();
    if (fitInitial && map && activeOrders().length > 0) {
      fitAllActive({ duration: 600 });
      state.initialBoundsFitted = true;
    }
  }

  $$('.nav-tab, .mobilebar button').forEach((btn) => {
    if (!btn.dataset.page) return;
    btn.addEventListener('click', () => setPage(btn.dataset.page));
  });
  $('#btn-brand').addEventListener('click', () => setPage('map'));
  $('#btn-quick-add').addEventListener('click', () => setPage('add'));
  $('#btn-empty-add').addEventListener('click', () => setPage('add'));
  $('#btn-orders-add').addEventListener('click', () => setPage('add'));
  $('#btn-map-orders').addEventListener('click', () => setPage('orders'));
  $('#btn-fit-all').addEventListener('click', () => fitAllActive());

  function exportCsv() {
    const rows = sortedOrders();
    const head = ['id', 'kode', 'merchant', 'status', 'driver', 'kendaraan', 'plat', 'masuk_wib', 'eta_detik', 'total_harga', 'link'];
    const lines = [head.join(',')];
    for (const o of rows) {
      lines.push([
        o.id, o.booking_code, o.merchant, STATUS_LABEL[o.status] || o.status,
        o.driver_name, o.driver_vehicle, o.driver_plate,
        fmtWibDateTime(o.created_at), o.eta_seconds, o.total_price, o.link,
      ].map(csvCell).join(','));
    }
    const blob = new Blob(['\uFEFF' + lines.join('\r\n')], { type: 'text/csv;charset=utf-8' });
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = `garp-pesanan-${new Date().toISOString().slice(0, 10)}.csv`;
    document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(a.href), 1500);
    toast(`${rows.length} tiket diekspor ke CSV`);
  }
  $('#btn-export-csv')?.addEventListener('click', exportCsv);

  /* ---------- Ticket card: drag-to-collapse (mobile) + swipe between orders ---------- */
  let sheetDragJustMoved = false;
  function refitAfterExpand() {
    const order = state.selectedId ? state.orders.get(state.selectedId) : null;
    if (order && isActiveOrder(order)) {
      setTimeout(() => fitOrder(order, { duration: 420 }), 240);
    }
  }
  (function initSheetDrag() {
    const card = $('#inspector-card');
    const handle = $('#ic-handle');
    let drag = null;
    handle.addEventListener('pointerdown', (e) => {
      if (window.innerWidth > 900) return;
      drag = { startY: e.clientY, moved: false, collapsed: state.sheetCollapsed, id: e.pointerId };
      try { handle.setPointerCapture(e.pointerId); } catch {}
    });
    handle.addEventListener('pointermove', (e) => {
      if (!drag || e.pointerId !== drag.id) return;
      const dy = e.clientY - drag.startY;
      if (Math.abs(dy) > 6) drag.moved = true;
      if (!drag.moved) return;
      const clamped = drag.collapsed ? Math.min(0, Math.max(-120, dy)) : Math.max(0, Math.min(160, dy));
      card.style.transform = `translateY(${clamped * 0.85}px)`;
    });
    const endDrag = (e) => {
      if (!drag || e.pointerId !== drag.id) return;
      const dy = e.clientY - drag.startY;
      const { moved, collapsed } = drag;
      drag = null;
      card.style.transform = '';
      if (!moved) return;
      sheetDragJustMoved = true;
      setTimeout(() => { sheetDragJustMoved = false; }, 90);
      if (collapsed && dy < -30) {
        state.sheetCollapsed = false;
        syncSheetCollapseClass();
        refitAfterExpand();
      } else if (!collapsed && dy > 30) {
        state.sheetCollapsed = true;
        syncSheetCollapseClass();
      }
    };
    handle.addEventListener('pointerup', endDrag);
    handle.addEventListener('pointercancel', endDrag);

    let swipe = null;
    card.addEventListener('pointerdown', (e) => {
      if (e.target.closest('button, a, #ic-handle')) return;
      swipe = { x: e.clientX, y: e.clientY, id: e.pointerId };
    });
    card.addEventListener('pointerup', (e) => {
      if (!swipe || e.pointerId !== swipe.id) return;
      const dx = e.clientX - swipe.x;
      const dy = e.clientY - swipe.y;
      swipe = null;
      if (Math.abs(dx) > 50 && Math.abs(dx) > Math.abs(dy) * 1.4) {
        cycleOrder(dx < 0 ? 1 : -1);
      }
    });
    card.addEventListener('pointercancel', () => { swipe = null; });
  })();

  window.addEventListener('resize', () => {
    syncSheetCollapseClass();
    if (map && state.page === 'map') map.resize();
  });

  $('#ic-prev').addEventListener('click', () => cycleOrder(-1));
  $('#ic-next').addEventListener('click', () => cycleOrder(1));
  $('#ic-more').addEventListener('click', () => {
    if (state.selectedId) openDetailDrawer(state.selectedId);
  });

  async function refreshSelectedOrder() {
    if (!state.selectedId) {
      toast('Belum ada order aktif', 'err');
      return;
    }
    const id = state.selectedId;
    const btns = [$('#ic-refresh'), $('#btn-map-refresh')].filter(Boolean);
    btns.forEach((b) => { b.disabled = true; });
    try {
      const updated = await apiRequest(`/api/orders/${encodeURIComponent(id)}/refresh`, { method: 'POST' });
      storeOrder(updated);
      renderMapState();
      if (state.page === 'orders') renderOrdersList();
      toast('Data diperbarui');
    } catch (err) {
      toast(err.message || 'Gagal memperbarui', 'err');
    } finally {
      btns.forEach((b) => { b.disabled = false; });
    }
  }
  $('#ic-refresh').addEventListener('click', refreshSelectedOrder);
  $('#btn-map-refresh').addEventListener('click', refreshSelectedOrder);

  $$('#status-filters .pill').forEach((btn) => {
    btn.addEventListener('click', () => {
      state.filter = btn.dataset.filter;
      state.orderPage = 1;
      $$('#status-filters .pill').forEach((p) => p.classList.toggle('active', p === btn));
      renderOrdersList();
    });
  });
  $('#order-search').addEventListener('input', (e) => {
    state.search = e.target.value;
    state.orderPage = 1;
    renderOrdersList();
  });

  window.addEventListener('keydown', (e) => {
    if (e.key === 'Escape' && state.drawerOrderId) closeDetailDrawer();
    if (e.key === '/' && !e.metaKey && !e.ctrlKey && !e.altKey) {
      const tag = (e.target && e.target.tagName) || '';
      if (tag === 'INPUT' || tag === 'TEXTAREA' || (e.target && e.target.isContentEditable)) return;
      if (state.page === 'orders') {
        e.preventDefault();
        $('#order-search')?.focus();
      }
    }
  });

  // Android WebView Native Bridge Integration
  function initAndroidBridgeControls() {
    const hasNativeSettings = typeof window.AndroidBridge?.openSettings === 'function';
    if (!hasNativeSettings) return;
    const mapBtn = $('#btn-map-android-settings');
    const topBtn = $('#btn-top-android-settings');
    mapBtn.classList.remove('hidden');
    topBtn.classList.remove('hidden');
    const openNative = () => {
      try { window.AndroidBridge.openSettings(); } catch {}
    };
    mapBtn.addEventListener('click', openNative);
    topBtn.addEventListener('click', openNative);
  }

  async function consumeSharedLink() {
    let link = null;
    try { link = window.AndroidBridge?.consumeSharedLink?.() || null; } catch {}
    if (!link) link = window.__GARP_SHARED_LINK || null;
    if (!link) return;
    window.__GARP_SHARED_LINK = null;
    try {
      const res = await apiRequest('/api/orders', {
        method: 'POST',
        body: JSON.stringify({ link }),
      });
      const created = Array.isArray(res.orders) ? res.orders : [res];
      for (const o of created) storeOrder(o);
      const first = created[0];
      if (first) {
        state.selectedId = first.id;
        setPage('map');
        renderAll();
        if (isActiveOrder(first)) fitOrder(first);
      }
      toast('Link Grab ditambahkan');
    } catch (err) {
      setPage('add');
      $('#add-input').value = link;
      updateDetectedUrls();
      toast(err.message || 'Gagal menambah link otomatis', 'err');
    }
  }
  window.addEventListener('garp-shared-link', consumeSharedLink);

  // Boot
  initAndroidBridgeControls();
  const initialPage = pageFromHash() || 'map';
  setPage(initialPage, { updateHash: false });
  initMap();
  connectStream();
  consumeSharedLink();
  tickClock();
  setInterval(tickClock, 1000);
  setInterval(tickEtas, 1000);
  startDashFlow();
})();
