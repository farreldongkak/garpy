/* ==========================================================================
   GARP v2.1 Frontend — Unified SSE Multi-Order State Engine
   Alternatif A Mobile Layout · Zero-Leak SSE · Persistent Light/Dark Routes
   ========================================================================== */
(() => {
  'use strict';

  const ACTIVE_STATUSES = new Set(['prepare', 'allocated', 'ontheway']);
  const STATUS_LABEL = {
    prepare: 'Disiapkan',
    allocated: 'Ke resto',
    ontheway: 'Melaju',
    completed: 'Tiba',
    delivered: 'Tiba',
    cancelled: 'Batal',
    expired: 'Kedaluwarsa',
  };

  const ORDER_COLORS = [
    '#0E7A4E', // Pandan
    '#2B5EA8', // Ocean
    '#A86C08', // Kunyit
    '#0E7C86', // Telaga
    '#C93F1B', // Sambal
    '#6B4FA3', // Terong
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
    sheetCollapsed: window.innerWidth <= 900,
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
    const actives = activeOrders();
    const idx = actives.findIndex((o) => o.id === id);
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

  /* ---------- Theme Management (Fixes disappearing route paths on switch!) ---------- */
  function applyTheme(theme, { persist = true } = {}) {
    state.theme = theme === 'dark' ? 'dark' : 'light';
    document.documentElement.setAttribute('data-theme', state.theme);
    const meta = document.querySelector('meta[name="theme-color"]');
    if (meta) meta.setAttribute('content', state.theme === 'dark' ? '#15120E' : '#F3EDE0');
    if (persist) {
      try { localStorage.setItem('garp-theme', state.theme); } catch {}
    }

    if (map && mapLoadedTheme !== state.theme) {
      mapLoadedTheme = state.theme;
      mapStyleReady = false;
      // CRITICAL: diff: false forces MapLibre v4 to cleanly reload the target style
      // and fire style.load reliably so custom GeoJSON route layers are always restored.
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
    const pill = $('#conn-pill');
    const label = $('#conn-label');
    pill.classList.remove('connected', 'offline');
    if (status === 'connected') {
      pill.classList.add('connected');
      label.textContent = 'Live';
    } else if (status === 'offline') {
      pill.classList.add('offline');
      label.textContent = 'Menyambung…';
    } else {
      label.textContent = 'Menghubungkan…';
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
      background: '#EFE8D8',
      water: '#C9D8D3',
      waterway: '#B7CAC5',
      park: '#DFE4CF',
      wood: '#D8DFC8',
      residential: '#EAE2D0',
      building: '#E3D9C4',
      buildingOutline: '#D5C9B0',
      roadMinor: '#E8DFCC',
      roadPath: '#E3D8C2',
      roadCasing: '#CFC3AB',
      roadInner: '#FCF8EE',
      motorwayCasing: '#C9BCA2',
      motorwayInner: '#FCF8EE',
      label: '#2B251C',
      labelHalo: '#F4EEE1',
      roadLabel: '#6E6250',
      waterLabel: '#4E6A66',
      boundary: '#B9AC94',
    },
    dark: {
      background: '#12100C',
      water: '#162628',
      waterway: '#1B2F31',
      park: '#1A2118',
      wood: '#1C231A',
      residential: '#17140F',
      building: '#1E1A13',
      buildingOutline: '#2A241B',
      roadMinor: '#262119',
      roadPath: '#221E17',
      roadCasing: '#2F2920',
      roadInner: '#3A3328',
      motorwayCasing: '#3B3429',
      motorwayInner: '#463D2F',
      label: '#D8CEBB',
      labelHalo: '#12100C',
      roadLabel: '#9A8D78',
      waterLabel: '#7FA6A0',
      boundary: '#3A342A',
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
        '<button class="btn-secondary sm" id="map-fallback-retry" type="button">Muat ulang</button>' +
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

    map.addControl(new maplibregl.NavigationControl({ showCompass: false }), 'top-right');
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
          'line-opacity': 0.4,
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
          'line-color': state.theme === 'dark' ? '#15120E' : '#FBF7EC',
          'line-width': 8.5,
          'line-opacity': 0.85,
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
          'line-width': 5,
          'line-opacity': 0.96,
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
          'line-color': state.theme === 'dark' ? '#F3EAD8' : '#FBF7EC',
          'line-width': 2.2,
          'line-opacity': 0.9,
          'line-dasharray': [0, 4, 3],
        },
      });
    }
    if (map.getLayer('routes-sel-casing')) {
      map.setPaintProperty('routes-sel-casing', 'line-color', state.theme === 'dark' ? '#15120E' : '#FBF7EC');
    }
    if (map.getLayer('routes-sel-dash')) {
      map.setPaintProperty('routes-sel-dash', 'line-color', state.theme === 'dark' ? '#F3EAD8' : '#FBF7EC');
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
              color: curTraffic === 1 ? '#f59e0b' : baseColor,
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

  function renderMapRoutes() {
    if (!map || !mapStyleReady) return;
    if (!map.getSource('routes-bg') || !map.getSource('routes-selected')) {
      setupRouteLayers();
    }

    const actives = activeOrders();
    const bgFeatures = [];
    const selFeatures = [];

    for (const o of actives) {
      const color = colorForOrder(o.id);
      if (o.id === state.selectedId) {
        selFeatures.push(...buildRouteFeatures(o, color));
      } else {
        const pts = Array.isArray(o.route) && o.route.length > 1
          ? o.route.map(([lat, lng]) => [lng, lat])
          : (o.driver_lat != null && o.dest_lat != null
              ? [[o.driver_lng, o.driver_lat], [o.dest_lng, o.dest_lat]]
              : null);
        if (pts && pts.length >= 2) {
          bgFeatures.push({
            type: 'Feature',
            properties: { id: o.id, color },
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
      } else {
        animateMarkerTo(marker, lngLat);
        updateEl(marker.getElement(), payload);
      }
    }
  }

  function renderMapMarkers() {
    if (!map) return;
    const actives = activeOrders();

    const driverEntries = actives
      .filter((o) => o.driver_lat != null && o.driver_lng != null)
      .map((o) => [
        o.id,
        [o.driver_lng, o.driver_lat],
        { order: o, color: colorForOrder(o.id), selected: o.id === state.selectedId },
      ]);

    syncMarkersMap(
      driverMarkers,
      driverEntries,
      (id, { order, color, selected }) => {
        const wrap = document.createElement('div');
        wrap.className = `driver-marker ${selected ? 'selected' : ''}`;
        wrap.style.setProperty('--pin-color', color);
        wrap.innerHTML = `
          <div class="driver-pin">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
              <circle cx="5.5" cy="17.5" r="2.5"/><circle cx="18.5" cy="17.5" r="2.5"/>
              <path d="M8 17.5h6l2-7h-4l-1.5 3H7"/><path d="M14 7h2.5l1.5 3.5"/>
            </svg>
          </div>
          <div class="driver-label">${esc(order.merchant || 'Driver')}</div>
        `;
        wrap.addEventListener('click', (e) => {
          e.stopPropagation();
          selectOrder(id, { fly: true });
        });
        return wrap;
      },
      (el, { order, color, selected }) => {
        el.className = `driver-marker ${selected ? 'selected' : ''}`;
        el.style.setProperty('--pin-color', color);
        el.style.zIndex = selected ? '5' : '2';
        const lbl = el.querySelector('.driver-label');
        if (lbl) lbl.textContent = order.merchant || 'Driver';
      }
    );

    const sel = state.selectedId ? state.orders.get(state.selectedId) : null;
    const selActive = sel && isActiveOrder(sel);
    const selColor = selActive ? colorForOrder(sel.id) : '#009e52';

    const pickupEntries =
      selActive && sel.pickup_lat != null && sel.pickup_lng != null
        ? [[sel.id, [sel.pickup_lng, sel.pickup_lat], { title: sel.merchant || 'Restoran', color: selColor }]]
        : [];

    syncMarkersMap(
      pickupMarkers,
      pickupEntries,
      (_id, { title, color }) => {
        const el = document.createElement('div');
        el.className = 'poi-marker';
        el.style.setProperty('--poi-color', color);
        el.title = `Resto: ${title}`;
        el.innerHTML = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="M3 10h18M5 10v9h14v-9M4 10l2-5h12l2 5"/></svg>';
        return el;
      },
      (el, { title, color }) => {
        el.style.setProperty('--poi-color', color);
        el.title = `Resto: ${title}`;
      }
    );

    const destEntries =
      selActive && sel.dest_lat != null && sel.dest_lng != null
        ? [[sel.id, [sel.dest_lng, sel.dest_lat], { title: sel.dest_text || 'Tujuan', color: selColor }]]
        : [];

    syncMarkersMap(
      destMarkers,
      destEntries,
      (_id, { title, color }) => {
        const el = document.createElement('div');
        el.className = 'poi-marker';
        el.style.setProperty('--poi-color', color);
        el.title = `Tujuan: ${title}`;
        el.innerHTML = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="M3 11l9-7 9 7v9a1 1 0 01-1 1h-5v-6H9v6H4a1 1 0 01-1-1v-9z"/></svg>';
        return el;
      },
      (el, { title, color }) => {
        el.style.setProperty('--poi-color', color);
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
    map.fitBounds(bounds, {
      padding: isMobile
        ? { top: 92, bottom: state.sheetCollapsed ? 140 : 330, left: 80, right: 80 }
        : { top: 76, bottom: 80, left: 400, right: 64 },
      maxZoom,
      duration,
    });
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

  /* ---------- Render Active Switcher & Floating Mini Sheet ---------- */
  function syncSheetCollapseClass() {
    const card = $('#inspector-card');
    const isMobile = window.innerWidth <= 900;
    const collapsed = isMobile ? state.sheetCollapsed : false;
    card.classList.toggle('collapsed', collapsed);
    $('#ic-toggle')?.setAttribute('aria-expanded', String(!collapsed));
  }

  function renderActiveSwitcher() {
    const actives = activeOrders();
    const wrap = $('#active-switcher');
    const fitBtn = $('#btn-fit-all');
    const empty = $('#map-empty');

    empty.classList.toggle('hidden', actives.length > 0);
    fitBtn.classList.toggle('hidden', actives.length === 0);

    if (actives.length === 0) {
      wrap.innerHTML = '';
      return;
    }

    wrap.innerHTML = actives.map((o) => {
      const color = colorForOrder(o.id);
      const selected = o.id === state.selectedId;
      return `
        <button class="order-chip ${selected ? 'selected' : ''}" data-select-id="${esc(o.id)}" style="--chip-color:${color}" type="button" role="tab" aria-selected="${selected}">
          <span class="chip-dot"></span>
          <span class="chip-name">${esc(o.merchant || 'Pesanan Grab')}</span>
          ${o.multi_stop ? '<span class="chip-multi" title="Double order">2×</span>' : ''}
          <span class="chip-eta" data-eta-short-id="${esc(o.id)}">${esc(fmtEtaShortFor(o))}</span>
        </button>
      `;
    }).join('');

    wrap.querySelectorAll('.order-chip').forEach((btn) => {
      btn.addEventListener('click', () => selectOrder(btn.dataset.selectId, { fly: true }));
    });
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
    const color = colorForOrder(order.id);
    card.style.setProperty('--ic-color', color);
    const stripe = $('#ic-stripe');
    if (stripe) stripe.style.backgroundColor = color;

    $('#ic-color-dot').style.background = color;
    const codeEl = $('#ic-code');
    if (codeEl) codeEl.textContent = order.booking_code || order.short_code || order.id;
    $('#ic-merchant').textContent = order.merchant || 'Menunggu data merchant…';
    $('#ic-sub').textContent = [order.driver_name, order.driver_plate].filter(Boolean).join(' · ') || 'Mencari driver…';

    const badge = $('#ic-badge');
    badge.textContent = STATUS_LABEL[order.status] || order.status;
    badge.className = `status-pill ${order.status}`;

    const img = $('#ic-photo');
    const scooter = $('#ic-scooter');
    if (order.driver_photo) {
      if (img.src !== order.driver_photo) img.src = order.driver_photo;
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

    const msgEl = $('#ic-status-msg');
    if (order.status_message) {
      msgEl.textContent = order.status_message;
      msgEl.classList.remove('hidden');
    } else {
      msgEl.classList.add('hidden');
    }

    const etaEl = $('#ic-eta');
    etaEl.textContent = fmtEtaFor(order);
    etaEl.dataset.etaId = order.id;
    $('#ic-caveat').classList.toggle('hidden', !(order.multi_stop && (etaRemaining(order) ?? 0) > 0));

    const pct = Math.min(100, Math.max(0, Math.round(order.progress ?? 0)));
    const bar = $('#ic-progress');
    bar.style.width = `${pct}%`;
    bar.style.background = color;

    const ratingStr = order.driver_rating ? ` ★ ${Number(order.driver_rating).toFixed(1)}` : '';
    $('#ic-driver').textContent = order.driver_name ? `${order.driver_name}${ratingStr}` : 'Mencari driver…';
    $('#ic-vehicle').textContent = order.driver_vehicle || '—';
    $('#ic-plate').textContent = order.driver_plate || '—';
    $('#ic-created').textContent = fmtWibTime(order.created_at);
    const destEl = $('#ic-dest');
    destEl.textContent = order.dest_text || '—';
    destEl.title = order.dest_text || '';

    const grabLink = $('#ic-open-grab');
    grabLink.href = order.link || '#';
    grabLink.classList.toggle('hidden', !order.link);
  }

  function renderMapState() {
    renderActiveSwitcher();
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
     PAGE 2: ORDERS COMPACT LIST (Zero Horizontal Scroll on Mobile)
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

    container.innerHTML = slice.map((o, i) => {
      const active = isActiveOrder(o);
      const color = active ? colorForOrder(o.id) : null;
      const statusText = STATUS_LABEL[o.status] || o.status;
      const hasEta = active && etaRemaining(o) != null;
      const etaChip = hasEta ? ` · ${fmtEtaShortFor(o)}` : '';
      const compactInfo = [fmtWibDateTime(o.created_at), o.driver_name || o.booking_code].filter(Boolean).join(' · ');
      const rowIdx = String((state.orderPage - 1) * PAGE_SIZE + i + 1).padStart(2, '0');

      return `
        <div class="order-row ${active ? 'is-active' : ''}" role="listitem" data-open-id="${esc(o.id)}" ${color ? `style="--row-color:${color}"` : ''}>
          <span class="or-idx mono or-desktop-only">${rowIdx}</span>

          <div class="or-main">
            <div class="or-top-line">
              <div class="or-title">
                ${color ? `<span class="ic-color-dot" style="background:${color}"></span>` : ''}
                <span class="or-name">${esc(o.merchant || 'Menunggu data…')}</span>
              </div>
              <span class="status-pill mobile-only ${esc(o.status)}">${esc(statusText)}${hasEta ? ` · <span data-eta-short-id="${esc(o.id)}">${esc(fmtEtaShortFor(o))}</span>` : ''}</span>
            </div>
            <div class="or-sub mono or-desktop-only">${esc(o.booking_code || o.id)}</div>
          </div>

          <div class="or-status or-desktop-only">
            <span class="status-pill ${esc(o.status)}">${esc(statusText)}</span>
            ${hasEta ? `<span class="or-eta" data-eta-short-id="${esc(o.id)}">${esc(fmtEtaShortFor(o))}</span>` : ''}
          </div>
          <div class="or-driver or-desktop-only">${esc(o.driver_name || '—')}</div>
          <div class="or-time mono or-desktop-only">${esc(fmtWibDateTime(o.created_at))}</div>
          <div class="or-actions or-desktop-only">
            ${active ? `<button class="btn-secondary sm" data-map-id="${esc(o.id)}" type="button">Peta</button>` : ''}
            <button class="btn-ghost sm" data-detail-id="${esc(o.id)}" type="button">Detail</button>
            <button class="btn-ghost sm" data-del-id="${esc(o.id)}" type="button" aria-label="Hapus tiket">Hapus</button>
          </div>

          <div class="or-mobile-meta">
            <span class="or-mobile-info">${esc(compactInfo)}</span>
            <div class="or-mobile-btns">
              ${active ? `<button class="btn-secondary sm" data-map-id="${esc(o.id)}" type="button">Peta</button>` : ''}
              <button class="btn-ghost sm" data-del-id="${esc(o.id)}" type="button" aria-label="Hapus tiket">Hapus</button>
            </div>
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
    const green = cssVar('--green', '#0E7A4E');
    const ink = cssVar('--ink', '#1B1712');
    const ink3 = cssVar('--ink-3', '#7C705D');
    const line = cssVar('--line-2', 'rgba(27,23,18,.34)');
    const card = cssVar('--card', '#FBF7EC');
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
            hoverBackgroundColor: ink,
            borderColor: ink,
            borderWidth: 1.5,
            borderRadius: 2,
            maxBarThickness: 20,
            categoryPercentage: 0.78,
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
              backgroundColor: card,
              titleColor: ink3,
              bodyColor: ink,
              borderColor: ink,
              borderWidth: 1.5,
              cornerRadius: 4,
              padding: 10,
              titleFont: { family: 'DM Mono', size: 9 },
              bodyFont: { family: 'DM Mono', size: 11 },
              callbacks: { label: (ctx) => `${ctx.parsed.y} pesanan` },
            },
          },
          scales: {
            y: {
              beginAtZero: true,
              ticks: { color: ink3, precision: 0, font: { family: 'DM Mono', size: 9.5 }, padding: 6 },
              grid: { color: line, drawTicks: false, tickLength: 0 },
              border: { display: false },
            },
            x: {
              ticks: {
                color: ink3,
                maxRotation: 0,
                autoSkip: true,
                maxTicksLimit: range > 30 ? 9 : 7,
                font: { family: 'DM Mono', size: 9.5 },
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
          <i class="leader"></i>
          <span class="rank-count">${m.count}×</span>
        </li>
      `).join('');
    }

    const distEl = $('#status-dist');
    const bd = s.status_breakdown || {};
    const rows = [
      { key: 'ontheway', label: 'Melaju', color: 'var(--green)' },
      { key: 'allocated', label: 'Ke resto', color: 'var(--blue)' },
      { key: 'prepare', label: 'Disiapkan', color: 'var(--amber)' },
      { key: 'completed', label: 'Selesai', color: 'var(--ink-3)' },
      { key: 'cancelled', label: 'Batal', color: 'var(--red)' },
      { key: 'expired', label: 'Kedaluwarsa', color: 'var(--line-2)' },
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

    const row = (k, v) => `<div class="kv-row"><span class="kv-k">${k}</span><i class="leader"></i><span class="kv-v">${v}</span></div>`;

    $('#drawer-body').innerHTML = `
      <div class="drawer-section">
        <h4>Status</h4>
        <div class="kv-list">
          ${row('Keadaan', `<span class="status-pill ${esc(o.status)}">${esc(STATUS_LABEL[o.status] || o.status)}</span>`)}
          ${o.status_message ? row('Pesan', esc(o.status_message)) : ''}
          ${row('Estimasi tiba', `<span class="mono" data-eta-id="${esc(o.id)}">${esc(fmtEtaFor(o))}</span>`)}
          ${o.multi_stop ? row('Pengantaran', '<span style="color:var(--amber)">Double order (multi-stop)</span>') : ''}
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
      <button class="btn-ghost sm" id="dr-delete" type="button">Hapus</button>
      <div class="drawer-foot-actions">
        ${o.link ? `<a class="btn-secondary sm" href="${esc(o.link)}" target="_blank" rel="noopener noreferrer">Buka Grab</a>` : ''}
        ${active ? `<button class="btn-primary sm" id="dr-focus" type="button">Lihat di Peta</button>` : ''}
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
    btn.addEventListener('click', () => setPage(btn.dataset.page));
  });
  $('#btn-brand').addEventListener('click', () => setPage('map'));
  $('#btn-quick-add').addEventListener('click', () => setPage('add'));
  $('#btn-empty-add').addEventListener('click', () => setPage('add'));
  $('#btn-orders-add').addEventListener('click', () => setPage('add'));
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

  // Mini Sheet expand/collapse toggle on mobile (+ drag gesture)
  let sheetDragJustMoved = false;
  function refitAfterExpand() {
    const order = state.selectedId ? state.orders.get(state.selectedId) : null;
    if (order && isActiveOrder(order)) {
      setTimeout(() => fitOrder(order, { duration: 420 }), 240);
    }
  }
  function toggleSheet() {
    if (window.innerWidth > 900 || sheetDragJustMoved) return;
    state.sheetCollapsed = !state.sheetCollapsed;
    syncSheetCollapseClass();
    if (!state.sheetCollapsed) refitAfterExpand();
  }
  $('#ic-toggle').addEventListener('click', (e) => { e.stopPropagation(); toggleSheet(); });
  $('#ic-handle').addEventListener('click', toggleSheet);
  $('#ic-head').addEventListener('click', (e) => {
    if (e.target.closest('button')) return;
    toggleSheet();
  });
  (function initSheetDrag() {
    const card = $('#inspector-card');
    const zones = [$('#ic-handle'), $('#ic-head')];
    let drag = null;
    const onDown = (e) => {
      if (window.innerWidth > 900 || e.target.closest('button, a')) return;
      drag = { startY: e.clientY, moved: false, collapsed: state.sheetCollapsed, id: e.pointerId };
      card.classList.add('dragging');
      try { e.currentTarget.setPointerCapture(e.pointerId); } catch {}
    };
    const onMove = (e) => {
      if (!drag || e.pointerId !== drag.id) return;
      const dy = e.clientY - drag.startY;
      if (Math.abs(dy) > 6) drag.moved = true;
      if (!drag.moved) return;
      const clamped = drag.collapsed ? Math.min(0, Math.max(-170, dy)) : Math.max(0, Math.min(200, dy));
      card.style.transform = `translateY(${clamped * 0.85}px)`;
    };
    const onUp = (e) => {
      if (!drag || e.pointerId !== drag.id) return;
      const dy = e.clientY - drag.startY;
      const { moved, collapsed } = drag;
      drag = null;
      card.classList.remove('dragging');
      card.style.transform = '';
      if (!moved) return;
      sheetDragJustMoved = true;
      setTimeout(() => { sheetDragJustMoved = false; }, 90);
      if (collapsed && dy < -34) {
        state.sheetCollapsed = false;
        syncSheetCollapseClass();
        refitAfterExpand();
      } else if (!collapsed && dy > 34) {
        state.sheetCollapsed = true;
        syncSheetCollapseClass();
      }
    };
    zones.forEach((z) => {
      if (!z) return;
      z.addEventListener('pointerdown', onDown);
      z.addEventListener('pointermove', onMove);
      z.addEventListener('pointerup', onUp);
      z.addEventListener('pointercancel', onUp);
    });
  })();
  window.addEventListener('resize', () => {
    syncSheetCollapseClass();
    if (map && state.page === 'map') map.resize();
  });

  $('#ic-more').addEventListener('click', () => {
    if (state.selectedId) openDetailDrawer(state.selectedId);
  });
  $('#ic-refresh').addEventListener('click', async () => {
    if (!state.selectedId) return;
    const btn = $('#ic-refresh');
    btn.disabled = true;
    try {
      const updated = await apiRequest(`/api/orders/${encodeURIComponent(state.selectedId)}/refresh`, { method: 'POST' });
      storeOrder(updated);
      renderMapState();
      toast('Data diperbarui');
    } catch (err) {
      toast(err.message || 'Gagal memperbarui', 'err');
    } finally {
      btn.disabled = false;
    }
  });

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
