import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  AlertCircle, ChevronLeft, ChevronRight, ExternalLink, List, Maximize2, Moon, Plus, RefreshCw,
  Star, Store, Sun,
} from 'lucide-react';
import { Button } from './ui/button';
import { StatusPill } from './ui/badge';
import {
  MAP_PALETTES, MAP_STYLES, MAP_FALLBACK_STYLES, DASH_SEQUENCE, SELECTED_COLOR,
  activeOrders, colorForOrder, driverKey, etaRemaining, fmtEtaFor, fmtEtaShortFor, arrivalClock,
  headlineFor, shortDriverName, stageFor, isActiveOrder, prefersReducedMotion,
} from '../lib/format';
import { cn } from '../lib/utils';

const EMPTY_FC = { type: 'FeatureCollection', features: [] };

function scooterSvg(size = 18) {
  return `<svg width="${size}" height="${size}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="5.5" cy="16.5" r="3"/><circle cx="18.5" cy="16.5" r="3"/><path d="M8.5 16.5h6.5l2-6.5h-3.5l-1.2-3.5H9.5"/><path d="M14.5 10h3"/></svg>`;
}

function routePoints(order) {
  if (Array.isArray(order.route) && order.route.length > 1) {
    return order.route.map(([lat, lng]) => [lng, lat]);
  }
  if (order.driver_lat != null && order.driver_lng != null && order.dest_lat != null && order.dest_lng != null) {
    return [[order.driver_lng, order.driver_lat], [order.dest_lng, order.dest_lat]];
  }
  return null;
}

function buildRouteFeatures(order, baseColor) {
  const pts = routePoints(order);
  if (!pts || pts.length < 2) return [];
  if (Array.isArray(order.traffic) && order.traffic.length === pts.length - 1) {
    const features = [];
    let segStart = 0;
    let curTraffic = order.traffic[0];
    for (let i = 1; i <= order.traffic.length; i++) {
      if (i === order.traffic.length || order.traffic[i] !== curTraffic) {
        features.push({
          type: 'Feature',
          properties: { id: order.id, color: curTraffic === 1 ? '#F38522' : baseColor },
          geometry: { type: 'LineString', coordinates: pts.slice(segStart, i + 1) },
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

function hasWebGL() {
  try {
    const probe = document.createElement('canvas');
    const gl = probe.getContext('webgl2') || probe.getContext('webgl') || probe.getContext('experimental-webgl');
    if (!gl) return false;
    const lose = gl.getExtension('WEBGL_lose_context');
    if (lose) lose.loseContext();
    return true;
  } catch {
    return false;
  }
}

function applyMapPalette(map, theme) {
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
    'place_city_large', 'place_state', 'place_country_other', 'place_country_minor', 'place_country_major',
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

function setupRouteLayers(map, theme) {
  if (!map || !map.isStyleLoaded()) return;
  const casingColor = theme === 'dark' ? '#0E1216' : '#FFFFFF';
  const dashColor = theme === 'dark' ? '#E6FFF0' : '#FFFFFF';
  if (!map.getSource('routes-bg')) map.addSource('routes-bg', { type: 'geojson', data: EMPTY_FC });
  if (!map.getLayer('routes-bg-line')) {
    map.addLayer({
      id: 'routes-bg-line', type: 'line', source: 'routes-bg',
      layout: { 'line-cap': 'round', 'line-join': 'round' },
      paint: { 'line-color': ['get', 'color'], 'line-width': 3.5, 'line-opacity': 0.55, 'line-dasharray': [1.5, 2.2] },
    });
  }
  if (!map.getSource('routes-selected')) map.addSource('routes-selected', { type: 'geojson', data: EMPTY_FC });
  if (!map.getLayer('routes-sel-casing')) {
    map.addLayer({
      id: 'routes-sel-casing', type: 'line', source: 'routes-selected',
      layout: { 'line-cap': 'round', 'line-join': 'round' },
      paint: { 'line-color': casingColor, 'line-width': 9.5, 'line-opacity': 0.95 },
    });
  }
  if (!map.getLayer('routes-sel-line')) {
    map.addLayer({
      id: 'routes-sel-line', type: 'line', source: 'routes-selected',
      layout: { 'line-cap': 'round', 'line-join': 'round' },
      paint: { 'line-color': ['get', 'color'], 'line-width': 6, 'line-opacity': 1 },
    });
  }
  if (!map.getLayer('routes-sel-dash')) {
    map.addLayer({
      id: 'routes-sel-dash', type: 'line', source: 'routes-selected',
      layout: { 'line-cap': 'round', 'line-join': 'round' },
      paint: { 'line-color': dashColor, 'line-width': 2.2, 'line-opacity': 0.9, 'line-dasharray': [0, 4, 3] },
    });
  }
  if (map.getLayer('routes-sel-casing')) map.setPaintProperty('routes-sel-casing', 'line-color', casingColor);
  if (map.getLayer('routes-sel-dash')) map.setPaintProperty('routes-sel-dash', 'line-color', dashColor);
}

export function MapPage({ store, tick }) {
  const { orders, selectedId, theme, selectOrder, cycleSelection, refreshOrder, setPage, setDrawerOrderId, page } = store;
  const actives = useMemo(() => activeOrders(orders), [orders]);
  const selected = selectedId ? orders.get(selectedId) : null;
  const activeSelected = selected && isActiveOrder(selected) ? selected : null;
  const selectedIdx = activeSelected ? actives.findIndex((o) => o.id === activeSelected.id) : -1;

  const containerRef = useRef(null);
  const cardRef = useRef(null);
  const mapRef = useRef(null);
  const styleStateRef = useRef({ attempt: 0, loaded: false, healthy: false, errorCount: 0, timer: null, switching: false });
  const retryMapRef = useRef(null);
  const reloadStyleRef = useRef(null);
  const styleReadyRef = useRef(false);
  const loadedThemeRef = useRef(theme);
  const initialFitDoneRef = useRef(false);
  const lastFitKeyRef = useRef(null);
  const dashStepRef = useRef(0);
  const fitTimerRef = useRef(null);
  const driverMarkersRef = useRef(new Map());
  const pickupMarkersRef = useRef(new Map());
  const destMarkersRef = useRef(new Map());
  const markerAnimsRef = useRef(new WeakMap());
  const ordersRef = useRef(orders);
  const selectedIdRef = useRef(selectedId);
  const selectRef = useRef(selectOrder);
  const [styleTick, setStyleTick] = useState(0);
  const [mapFallback, setMapFallback] = useState(null);
  const [sheetCollapsed, setSheetCollapsed] = useState(false);
  const [dragY, setDragY] = useState(0);
  const [dragging, setDragging] = useState(false);
  const [imgError, setImgError] = useState(false);

  ordersRef.current = orders;
  selectedIdRef.current = selectedId;
  selectRef.current = selectOrder;

  useEffect(() => { setImgError(false); }, [selectedId]);

  const fitPadding = useCallback(() => {
    const isMobile = window.innerWidth <= 900;
    if (!isMobile) return { top: 76, bottom: 64, left: 430, right: 70 };
    const ch = cardRef.current && activeSelected ? cardRef.current.getBoundingClientRect().height : 0;
    const bottom = Math.min(window.innerHeight * 0.56, Math.max(150, ch ? ch + 24 : (sheetCollapsed ? 175 : 430)));
    return { top: 88, bottom, left: 44, right: 44 };
  }, [activeSelected, sheetCollapsed]);

  const fitPoints = useCallback((pts, { maxZoom = 16, duration = 650 } = {}) => {
    const map = mapRef.current;
    if (!map || !pts.length || typeof maplibregl === 'undefined') return;
    const bounds = pts.reduce((b, c) => b.extend(c), new maplibregl.LngLatBounds(pts[0], pts[0]));
    map.fitBounds(bounds, { padding: fitPadding(), maxZoom, duration });
  }, [fitPadding]);

  const fitOrder = useCallback((order, opts = {}) => {
    if (!order) return;
    const pts = [];
    if (order.driver_lat != null && order.driver_lng != null) pts.push([order.driver_lng, order.driver_lat]);
    if (order.dest_lat != null && order.dest_lng != null) pts.push([order.dest_lng, order.dest_lat]);
    if (order.pickup_lat != null && order.pickup_lng != null) pts.push([order.pickup_lng, order.pickup_lat]);
    if (Array.isArray(order.route)) for (const [lat, lng] of order.route) pts.push([lng, lat]);
    fitPoints(pts, { maxZoom: 16.5, ...opts });
  }, [fitPoints]);

  const fitAllActive = useCallback((opts = {}) => {
    const list = activeOrders(ordersRef.current);
    const pts = [];
    for (const o of list) {
      if (o.driver_lat != null && o.driver_lng != null) pts.push([o.driver_lng, o.driver_lat]);
      if (o.dest_lat != null && o.dest_lng != null) pts.push([o.dest_lng, o.dest_lat]);
      if (o.pickup_lat != null && o.pickup_lng != null) pts.push([o.pickup_lng, o.pickup_lat]);
      if (Array.isArray(o.route)) for (const [lat, lng] of o.route) pts.push([lng, lat]);
    }
    fitPoints(pts, { maxZoom: list.length > 1 ? 15.2 : 16, ...opts });
  }, [fitPoints]);

  const renderRoutes = useCallback(() => {
    const map = mapRef.current;
    if (!map || !styleReadyRef.current) return;
    if (!map.getSource('routes-bg') || !map.getSource('routes-selected')) {
      setupRouteLayers(map, loadedThemeRef.current);
    }
    const list = activeOrders(ordersRef.current);
    const bgFeatures = [];
    const selFeatures = [];
    for (const o of list) {
      if (o.id === selectedIdRef.current) {
        selFeatures.push(...buildRouteFeatures(o, SELECTED_COLOR));
      } else {
        const pts = routePoints(o);
        if (pts) {
          bgFeatures.push({
            type: 'Feature',
            properties: { id: o.id, color: colorForOrder(ordersRef.current, selectedIdRef.current, o.id) },
            geometry: { type: 'LineString', coordinates: pts },
          });
        }
      }
    }
    map.getSource('routes-bg')?.setData({ type: 'FeatureCollection', features: bgFeatures });
    map.getSource('routes-selected')?.setData({ type: 'FeatureCollection', features: selFeatures });
  }, []);

  const syncMarkers = useCallback(() => {
    const map = mapRef.current;
    if (!map || typeof maplibregl === 'undefined' || !styleReadyRef.current) return;
    const list = activeOrders(ordersRef.current);
    const anims = markerAnimsRef.current;

    const animateMarkerTo = (marker, lngLat) => {
      const from = marker.getLngLat();
      const [toLng, toLat] = lngLat;
      if (!from || prefersReducedMotion()) { marker.setLngLat(lngLat); return; }
      if (Math.abs(from.lng - toLng) < 1e-7 && Math.abs(from.lat - toLat) < 1e-7) return;
      const prev = anims.get(marker);
      if (prev) cancelAnimationFrame(prev);
      const start = performance.now();
      const duration = 900;
      const step = (now) => {
        const t = Math.min(1, (now - start) / duration);
        const ease = 1 - Math.pow(1 - t, 3);
        marker.setLngLat([from.lng + (toLng - from.lng) * ease, from.lat + (toLat - from.lat) * ease]);
        if (t < 1) anims.set(marker, requestAnimationFrame(step));
        else anims.delete(marker);
      };
      anims.set(marker, requestAnimationFrame(step));
    };

    const sync = (storeMap, entries, createEl, updateEl) => {
      const keep = new Set(entries.map(([id]) => id));
      for (const [id, marker] of storeMap.entries()) {
        if (!keep.has(id)) {
          const anim = anims.get(marker);
          if (anim) cancelAnimationFrame(anim);
          marker.remove();
          storeMap.delete(id);
        }
      }
      for (const [id, lngLat, payload] of entries) {
        let marker = storeMap.get(id);
        if (!marker) {
          const el = createEl(id, payload);
          marker = new maplibregl.Marker({ element: el, anchor: 'center' }).setLngLat(lngLat).addTo(map);
          storeMap.set(id, marker);
          updateEl(el, payload);
        } else {
          animateMarkerTo(marker, lngLat);
          updateEl(marker.getElement(), payload);
        }
      }
    };

    const groups = new Map();
    for (const o of list) {
      if (o.driver_lat == null || o.driver_lng == null) continue;
      const key = driverKey(o);
      if (!groups.has(key)) groups.set(key, []);
      groups.get(key).push(o);
    }
    const driverEntries = [];
    for (const [key, group] of groups) {
      const selInGroup = group.find((o) => o.id === selectedIdRef.current);
      const anchor = selInGroup || group[0];
      driverEntries.push([key, [anchor.driver_lng, anchor.driver_lat], { orders: group, selected: !!selInGroup, anchor }]);
    }

    sync(
      driverMarkersRef.current,
      driverEntries,
      () => {
        const wrap = document.createElement('div');
        wrap.className = 'driver-marker';
        wrap.innerHTML = `<div class="driver-pin">${scooterSvg(18)}<span class="driver-count hidden"></span></div><div class="driver-label"></div>`;
        wrap.addEventListener('click', (e) => {
          e.stopPropagation();
          const payload = wrap._payload;
          if (!payload || !payload.orders.length) return;
          const sel = payload.orders.find((o) => o.id === selectedIdRef.current);
          const next = sel && payload.orders.length > 1
            ? payload.orders[(payload.orders.indexOf(sel) + 1) % payload.orders.length]
            : (sel || payload.orders[0]);
          selectRef.current(next.id);
        });
        return wrap;
      },
      (el, { orders: group, selected: isSel, anchor }) => {
        el._payload = { orders: group };
        el.classList.toggle('selected', isSel);
        el.style.setProperty('--pin-color', isSel ? SELECTED_COLOR : colorForOrder(ordersRef.current, selectedIdRef.current, anchor.id));
        el.style.zIndex = isSel ? '5' : '2';
        const countEl = el.querySelector('.driver-count');
        if (group.length > 1) {
          countEl.textContent = String(group.length);
          countEl.classList.remove('hidden');
        } else {
          countEl.classList.add('hidden');
        }
        const label = el.querySelector('.driver-label');
        label.textContent = `${shortDriverName(anchor)} · ${fmtEtaShortFor(anchor)}`;
      }
    );

    const sel = selectedIdRef.current ? ordersRef.current.get(selectedIdRef.current) : null;
    const selActive = sel && isActiveOrder(sel);
    const pickupEntries = selActive && sel.pickup_lat != null && sel.pickup_lng != null
      ? [[sel.id, [sel.pickup_lng, sel.pickup_lat], { title: sel.merchant || 'Restoran' }]]
      : [];
    sync(
      pickupMarkersRef.current,
      pickupEntries,
      (_id, { title }) => {
        const el = document.createElement('div');
        el.className = 'poi-marker store';
        el.title = `Resto: ${title}`;
        el.innerHTML = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M4 10 5.5 5h13L20 10"/><path d="M5 10v9h14v-9"/><path d="M4 10c0 1.5 1.2 2.5 2.7 2.5S9.3 11.5 9.3 10c0 1.5 1.2 2.5 2.7 2.5s2.7-1 2.7-2.5c0 1.5 1.2 2.5 2.6 2.5S20 11.5 20 10"/></svg>';
        return el;
      },
      (el, { title }) => { el.title = `Resto: ${title}`; }
    );
    const destEntries = selActive && sel.dest_lat != null && sel.dest_lng != null
      ? [[sel.id, [sel.dest_lng, sel.dest_lat], { title: sel.dest_text || 'Tujuan' }]]
      : [];
    sync(
      destMarkersRef.current,
      destEntries,
      (_id, { title }) => {
        const el = document.createElement('div');
        el.className = 'poi-marker';
        el.title = `Tujuan: ${title}`;
        el.innerHTML = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M4 11.5 12 4l8 7.5"/><path d="M6 10.5V20h12v-9.5"/><path d="M10 20v-5h4v5"/></svg>';
        return el;
      },
      (el, { title }) => { el.title = `Tujuan: ${title}`; }
    );
  }, []);

  // Init map once
  useEffect(() => {
    if (mapRef.current) return;
    if (typeof maplibregl === 'undefined') {
      setMapFallback('Pustaka peta gagal dimuat. Pastikan file /vendor/maplibre-gl.js ada di server GARP.');
      return;
    }
    if (!hasWebGL()) {
      setMapFallback('WebGL tidak tersedia di perangkat ini, jadi peta tidak bisa digambar. Daftar Pesanan tetap berfungsi.');
      return;
    }

    const stylesFor = (t) => [MAP_STYLES[t] || MAP_STYLES.light, ...(MAP_FALLBACK_STYLES[t] || MAP_FALLBACK_STYLES.light)];
    const state = styleStateRef.current;
    state.attempt = 0;
    state.loaded = false;
    state.healthy = false;
    state.errorCount = 0;
    state.switching = false;
    state.timer = null;

    loadedThemeRef.current = theme;
    let map;
    try {
      map = new maplibregl.Map({
        container: containerRef.current,
        style: stylesFor(theme)[0],
        center: [106.8166, -6.2245],
        zoom: 13.2,
        attributionControl: { compact: true },
      });
    } catch (err) {
      console.error('[map init]', err);
      setMapFallback('Peta gagal dimulai di perangkat ini. Coba muat ulang halaman atau pakai browser lain.');
      return;
    }
    mapRef.current = map;
    map.dragRotate.disable();
    map.touchZoomRotate.disableRotation();

    const clearStyleTimer = () => {
      if (state.timer) {
        clearTimeout(state.timer);
        state.timer = null;
      }
    };

    function advanceStyle() {
      if (mapRef.current !== map || state.switching) return;
      const list = stylesFor(loadedThemeRef.current);
      const next = state.attempt + 1;
      clearStyleTimer();
      if (next >= list.length) {
        styleReadyRef.current = false;
        setMapFallback('Peta tidak bisa dimuat. Coba lagi.');
        return;
      }
      state.switching = true;
      setTimeout(() => {
        state.switching = false;
        startStyle(next);
      }, 0);
    }

    function startStyle(attempt) {
      if (mapRef.current !== map) return;
      const list = stylesFor(loadedThemeRef.current);
      if (attempt >= list.length) {
        setMapFallback('Peta tidak bisa dimuat. Coba lagi.');
        return;
      }
      clearStyleTimer();
      state.attempt = attempt;
      state.loaded = false;
      state.healthy = false;
      state.errorCount = 0;
      state.switching = false;
      styleReadyRef.current = false;
      try {
        map.setStyle(list[attempt], { diff: false });
      } catch {
        advanceStyle();
        return;
      }
      state.timer = setTimeout(() => { if (!state.healthy) advanceStyle(); }, attempt === 0 ? 10000 : 8000);
    }

    retryMapRef.current = () => {
      if (mapRef.current !== map) return;
      setMapFallback(null);
      startStyle(0);
    };
    reloadStyleRef.current = () => startStyle(0);
    state.timer = setTimeout(() => { if (!state.healthy) advanceStyle(); }, 10000);

    map.on('error', (ev) => {
      const msg = String((ev && ev.error && ev.error.message) || '');
      if (/could not be loaded|missing image|sprite/i.test(msg)) return;
      const fatal = Boolean(ev && ev.sourceId) || /webgl|failed to fetch|networkerror|network request|load failed|bad gateway|404|502|503|ajax|style/i.test(msg);
      if (!fatal || mapRef.current !== map) return;
      state.errorCount += 1;
      if (!state.loaded || state.errorCount >= 2) advanceStyle();
    });
    map.on('style.load', () => {
      state.loaded = true;
      clearStyleTimer();
      if (!state.healthy) {
        state.timer = setTimeout(() => { if (!state.healthy) advanceStyle(); }, state.attempt === 0 ? 10000 : 8000);
      }
      styleReadyRef.current = true;
      applyMapPalette(map, loadedThemeRef.current);
      setupRouteLayers(map, loadedThemeRef.current);
      renderRoutes();
      syncMarkers();
      setStyleTick((t) => t + 1);
      requestAnimationFrame(() => { try { map.triggerRepaint(); } catch {} });
    });
    map.on('styledata', () => {
      if (map.isStyleLoaded() && (!map.getSource('routes-bg') || !map.getSource('routes-selected'))) {
        styleReadyRef.current = true;
        setupRouteLayers(map, loadedThemeRef.current);
        renderRoutes();
      }
    });
    map.on('idle', () => {
      state.healthy = true;
      clearStyleTimer();
      if ((!map.getSource('routes-bg') || !map.getSource('routes-selected')) && activeOrders(ordersRef.current).length > 0) {
        styleReadyRef.current = true;
        setupRouteLayers(map, loadedThemeRef.current);
        renderRoutes();
      }
    });
    map.on('load', () => {
      state.loaded = true;
      state.healthy = true;
      clearStyleTimer();
      styleReadyRef.current = true;
      applyMapPalette(map, loadedThemeRef.current);
      setupRouteLayers(map, loadedThemeRef.current);
      renderRoutes();
      syncMarkers();
      setStyleTick((t) => t + 1);
      if (!initialFitDoneRef.current && activeOrders(ordersRef.current).length > 0) {
        fitAllActive({ duration: 600 });
        initialFitDoneRef.current = true;
      }
      requestAnimationFrame(() => { try { map.triggerRepaint(); } catch {} });
    });

    const ro = new ResizeObserver(() => { try { map.resize(); } catch {} });
    ro.observe(containerRef.current);

    const dashTimer = setInterval(() => {
      if (!map || !styleReadyRef.current || !map.getLayer('routes-sel-dash')) return;
      const sel = selectedIdRef.current ? ordersRef.current.get(selectedIdRef.current) : null;
      if (!sel || !isActiveOrder(sel)) return;
      dashStepRef.current = (dashStepRef.current + 1) % DASH_SEQUENCE.length;
      try { map.setPaintProperty('routes-sel-dash', 'line-dasharray', DASH_SEQUENCE[dashStepRef.current]); } catch {}
    }, 90);

    return () => {
      clearStyleTimer();
      retryMapRef.current = null;
      reloadStyleRef.current = null;
      clearInterval(dashTimer);
      ro.disconnect();
      try { map.remove(); } catch {}
      mapRef.current = null;
      styleReadyRef.current = false;
      driverMarkersRef.current.clear();
      pickupMarkersRef.current.clear();
      destMarkersRef.current.clear();
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  // Theme switch → reload style, layers restored on style.load
  useEffect(() => {
    const map = mapRef.current;
    if (!map || loadedThemeRef.current === theme) return;
    loadedThemeRef.current = theme;
    styleReadyRef.current = false;
    if (reloadStyleRef.current) reloadStyleRef.current();
    else map.setStyle(MAP_STYLES[theme], { diff: false });
  }, [theme]);

  // Sync routes + markers when data changes
  useEffect(() => {
    renderRoutes();
    syncMarkers();
  }, [orders, selectedId, styleTick, theme, renderRoutes, syncMarkers]);

  // Initial fit when orders arrive after map load
  useEffect(() => {
    if (initialFitDoneRef.current || !styleReadyRef.current) return;
    if (activeOrders(ordersRef.current).length > 0) {
      fitAllActive({ duration: 600 });
      initialFitDoneRef.current = true;
    }
  }, [orders, styleTick, fitAllActive]);

  // Fit selected order on selection / collapse changes (skip very first)
  useEffect(() => {
    if (!styleReadyRef.current) return;
    const order = selectedId ? ordersRef.current.get(selectedId) : null;
    if (!order || !isActiveOrder(order)) return;
    const key = `${order.id}:${sheetCollapsed}`;
    if (lastFitKeyRef.current === null || lastFitKeyRef.current === key) {
      lastFitKeyRef.current = key;
      return;
    }
    lastFitKeyRef.current = key;
    clearTimeout(fitTimerRef.current);
    fitTimerRef.current = setTimeout(() => fitOrder(order, { duration: 550 }), sheetCollapsed ? 80 : 240);
    return () => clearTimeout(fitTimerRef.current);
  }, [selectedId, sheetCollapsed, styleTick, fitOrder]);

  useEffect(() => () => clearTimeout(fitTimerRef.current), []);

  // ---------- gestures ----------
  const dragStateRef = useRef(null);
  const justDraggedRef = useRef(false);
  const swipeRef = useRef(null);

  const onHandleDown = (e) => {
    if (window.innerWidth > 900) return;
    dragStateRef.current = { startY: e.clientY, moved: false, collapsed: sheetCollapsed, id: e.pointerId };
    setDragging(true);
    try { e.currentTarget.setPointerCapture(e.pointerId); } catch {}
  };
  const onHandleMove = (e) => {
    const d = dragStateRef.current;
    if (!d || e.pointerId !== d.id) return;
    const dy = e.clientY - d.startY;
    if (Math.abs(dy) > 6) d.moved = true;
    if (!d.moved) return;
    const clamped = d.collapsed ? Math.min(0, Math.max(-120, dy)) : Math.max(0, Math.min(160, dy));
    setDragY(clamped * 0.85);
  };
  const onHandleUp = (e) => {
    const d = dragStateRef.current;
    if (!d || e.pointerId !== d.id) return;
    const dy = e.clientY - d.startY;
    const { moved, collapsed } = d;
    dragStateRef.current = null;
    setDragging(false);
    setDragY(0);
    if (!moved) return;
    justDraggedRef.current = true;
    setTimeout(() => { justDraggedRef.current = false; }, 120);
    if (collapsed && dy < -30) setSheetCollapsed(false);
    else if (!collapsed && dy > 30) setSheetCollapsed(true);
  };

  const onCardDown = (e) => {
    if (e.target.closest('button, a, [data-handle]')) return;
    swipeRef.current = { x: e.clientX, y: e.clientY, id: e.pointerId };
  };
  const onCardUp = (e) => {
    const s = swipeRef.current;
    if (!s || e.pointerId !== s.id) return;
    swipeRef.current = null;
    const dx = e.clientX - s.x;
    const dy = e.clientY - s.y;
    if (Math.abs(dx) > 50 && Math.abs(dx) > Math.abs(dy) * 1.4) cycleSelection(dx < 0 ? 1 : -1);
  };

  const now = Date.now();
  const rem = activeSelected ? etaRemaining(activeSelected, now) : null;
  const stage = activeSelected ? stageFor(activeSelected.status) : null;
  let etaSub = '';
  let etaText = '';
  if (activeSelected) {
    if (rem != null) {
      const arrival = arrivalClock(rem, now);
      if (activeSelected.status === 'allocated') etaSub = `Driver sampai resto sekitar ${arrival}`;
      else if (activeSelected.status === 'prepare') etaSub = `Siap diambil sekitar ${arrival}`;
      else etaSub = `Sampai sekitar ${arrival}`;
      etaText = fmtEtaFor(activeSelected, now);
    } else {
      etaSub = 'Lagi nunggu estimasi dari Grab';
    }
  }
  const driverMeta = activeSelected
    ? [activeSelected.driver_vehicle, activeSelected.driver_plate].filter(Boolean).join(' · ') || (activeSelected.driver_name ? 'Driver GrabFood' : 'Menunggu driver')
    : '';
  const showPhoto = activeSelected?.driver_photo && !imgError;

  return (
    <section className="absolute inset-0 overflow-hidden bg-bg" aria-label="Peta pengantaran aktif">
      <div
        ref={containerRef}
        id="bigmap"
        className="absolute inset-0"
        style={{ background: theme === 'dark' ? '#14181D' : '#F0F1F3' }}
      />

      {/* floating controls */}
      {page === 'map' && (
      <>
      <div className="absolute left-3 top-3 z-20 flex flex-col gap-2 md:left-3.5 md:top-3.5">
        <Button variant="outline" size="iconRound" className="md:hidden" onClick={() => setPage('orders')} aria-label="Buka daftar pesanan">
          <List className="size-[19px]" />
        </Button>
      </div>
      <div className="absolute right-3 top-3 z-20 flex items-center gap-1.5 md:right-3.5 md:top-3.5 md:gap-2">
        {actives.length > 1 && (
          <button
            type="button"
            onClick={() => fitAllActive({ duration: 550 })}
            className="flex h-10 items-center gap-1.5 rounded-full border border-border bg-surface px-3 text-[13px] font-bold text-ink shadow-pop transition-colors hover:bg-surface2"
          >
            <Maximize2 className="size-[15px] text-green-dark" />
            <span>Lihat semua</span>
          </button>
        )}
        <Button variant="outline" className="hidden h-10 rounded-full px-3 text-[13px] md:inline-flex" onClick={() => setPage('add')}>
          <Plus className="size-[15px] text-green-dark" />
          <span>Tempel link</span>
        </Button>
        <Button variant="outline" size="iconRound" className="md:hidden" onClick={() => refreshOrder(activeSelected?.id)} aria-label="Refresh order">
          <RefreshCw className="size-[18px]" />
        </Button>
        <Button variant="outline" size="iconRound" className="md:hidden" onClick={store.toggleTheme} aria-label="Ganti tema terang/gelap">
          {theme === 'dark' ? <Moon className="size-[18px]" /> : <Sun className="size-[18px]" />}
        </Button>
      </div>
      </>
      )}

      {/* ticket card */}
      {page === 'map' && activeSelected && (
        <aside
          ref={cardRef}
          aria-label="Detail pesanan terpilih"
          onPointerDown={onCardDown}
          onPointerUp={onCardUp}
          onPointerCancel={() => { swipeRef.current = null; }}
          style={{ transform: dragY ? `translateY(${dragY}px)` : undefined, transition: dragging ? 'none' : 'transform .18s ease' }}
          className="absolute inset-x-0 bottom-0 z-30 flex touch-pan-y flex-col rounded-t-[24px] border border-b-0 border-border bg-surface px-5 pb-[calc(18px+env(safe-area-inset-bottom))] pt-2 shadow-sheet md:inset-x-auto md:bottom-4 md:left-4 md:w-[380px] md:rounded-[24px] md:border-b md:pb-[18px]"
        >
          <div
            data-handle
            aria-hidden="true"
            onPointerDown={onHandleDown}
            onPointerMove={onHandleMove}
            onPointerUp={onHandleUp}
            onPointerCancel={onHandleUp}
            onClick={() => { if (!justDraggedRef.current && window.innerWidth <= 900) setSheetCollapsed((v) => !v); }}
            className="-mx-5 mb-1.5 grid h-[18px] cursor-grab touch-none place-items-center"
          >
            <span className="block h-1 w-10 rounded-full bg-[#D5DAE1] dark:bg-[#3A434E]" />
          </div>

          <div key={activeSelected.id} className="animate-slide-up">
          <div className="flex items-center justify-between gap-2.5">
            <StatusPill status={activeSelected.status} />
            {actives.length > 1 && (
              <div className="flex items-center gap-1.5">
                <button
                  type="button"
                  aria-label="Order sebelumnya"
                  onClick={() => cycleSelection(-1)}
                  className="grid size-[26px] place-items-center rounded-full border border-border bg-surface text-ink transition-colors hover:bg-surface2"
                >
                  <ChevronLeft className="size-3.5" />
                </button>
                <span className="px-1 text-[11.5px] font-medium text-muted">{selectedIdx + 1} / {actives.length}</span>
                <button
                  type="button"
                  aria-label="Order berikutnya"
                  onClick={() => cycleSelection(1)}
                  className="grid size-[26px] place-items-center rounded-full border border-border bg-surface text-ink transition-colors hover:bg-surface2"
                >
                  <ChevronRight className="size-3.5" />
                </button>
              </div>
            )}
          </div>

          <h2 className="mt-3 text-[22px] font-extrabold leading-tight tracking-[-0.5px] text-ink md:text-[23px]">
            {headlineFor(activeSelected)}
          </h2>
          <div className="mt-2 flex items-baseline gap-1.5 text-[14px] text-muted">
            <span>{etaSub}</span>
            {etaText && <b className="font-mono font-bold text-green">{etaText}</b>}
          </div>
          <div className="tc-segs mt-3.5 flex gap-1">
            {[0, 1, 2, 3].map((i) => {
              let cls = '';
              if (stage != null) {
                if (stage === 3 || i < stage) cls = 'done';
                else if (i === stage) cls = 'now';
              }
              return <i key={i} className={cls} />;
            })}
          </div>

          {!sheetCollapsed && (
            <div className="animate-slide-up">
              <div className="mt-4 flex items-center gap-2.5">
                <span className="grid size-[42px] shrink-0 place-items-center rounded-xl bg-surface2 text-slate">
                  <Store className="size-5" />
                </span>
                <div className="min-w-0 flex-1">
                  <div className="truncate text-[14px] font-semibold tracking-[-0.1px] text-ink">
                    {activeSelected.merchant || 'Menunggu data merchant…'}
                  </div>
                  <div className="mt-0.5 truncate font-mono text-[11px] font-medium text-muted">
                    {activeSelected.booking_code || activeSelected.short_code || activeSelected.id}
                  </div>
                </div>
              </div>

              {activeSelected.multi_stop && (
                <div className="mt-3 flex items-start gap-2 rounded-xl bg-orange-tint p-2.5 text-xs leading-relaxed text-orange-ink">
                  <AlertCircle className="mt-px size-[15px] shrink-0 text-orange" />
                  <span><b className="font-bold">Double order</b> — driver mengantar 2 pesanan. ETA di atas untuk stop berikutnya.</span>
                </div>
              )}

              <div className="mt-4 h-px bg-bordersoft" />

              <div className="mt-3.5 flex items-center gap-2.5">
                <span className="grid size-10 shrink-0 place-items-center overflow-hidden rounded-full bg-surface2 text-slate">
                  {showPhoto ? (
                    <img
                      src={activeSelected.driver_photo}
                      alt="Foto driver"
                      className="size-full object-cover"
                      onError={() => setImgError(true)}
                    />
                  ) : (
                    <span className="block size-[19px]" dangerouslySetInnerHTML={{ __html: scooterSvg(19) }} />
                  )}
                </span>
                <div className="min-w-0 flex-1">
                  <div className="truncate text-[14px] font-bold text-ink">{activeSelected.driver_name || 'Mencari driver…'}</div>
                  <div className="mt-0.5 truncate text-xs text-muted">{driverMeta}</div>
                </div>
                {activeSelected.driver_rating != null && (
                  <span className="inline-flex shrink-0 items-center gap-1 text-xs font-semibold text-slate">
                    <Star className="size-[13px] fill-sunflower text-sunflower" />
                    {Number(activeSelected.driver_rating).toFixed(1)}
                  </span>
                )}
              </div>

              <div className="mt-[18px] flex gap-2">
                {activeSelected.link && (
                  <Button asChild className="flex-1">
                    <a href={activeSelected.link} target="_blank" rel="noopener noreferrer">
                      <ExternalLink className="size-4" />
                      <span>Buka di Grab</span>
                    </a>
                  </Button>
                )}
                <Button variant="outline" size="icon" onClick={() => refreshOrder(activeSelected.id)} aria-label="Refresh data order">
                  <RefreshCw className="size-[19px]" />
                </Button>
              </div>

              <div className="mt-2.5 flex justify-center">
                <button
                  type="button"
                  onClick={() => setDrawerOrderId(activeSelected.id)}
                  className="rounded-lg px-2 py-1 text-[13px] font-semibold text-green-dark transition-colors hover:bg-green-tint"
                >
                  Detail tiket →
                </button>
              </div>
            </div>
          )}
          </div>
        </aside>
      )}

      {/* empty state */}
      {page === 'map' && actives.length === 0 && !mapFallback && (
        <div className="pointer-events-none absolute inset-0 z-[15] grid place-items-center p-6">
          <div className="pointer-events-auto w-full max-w-[340px] rounded-3xl border border-border bg-surface p-6 text-center shadow-sheet">
            <div className="mx-auto mb-3.5 grid size-14 place-items-center rounded-[18px] bg-green-tint text-green-dark">
              <span className="block size-7" dangerouslySetInnerHTML={{ __html: scooterSvg(28) }} />
            </div>
            <h2 className="text-lg font-extrabold tracking-[-0.3px] text-ink">Belum ada order aktif</h2>
            <p className="mb-4 mt-1.5 text-[13px] leading-relaxed text-muted">
              Tempel share link GrabFood, nanti posisi driver-nya muncul di peta ini.
            </p>
            <Button className="w-full" onClick={() => setPage('add')}>
              <Plus className="size-4" />
              <span>Tempel link Grab</span>
            </Button>
          </div>
        </div>
      )}

      {mapFallback && (
        <div className="absolute inset-0 z-[60] grid place-items-center bg-bg p-6">
          <div className="max-w-[320px] rounded-[20px] border border-border bg-surface p-5 text-center shadow-pop">
            <strong className="text-[15px] font-bold text-ink">Peta tidak tersedia</strong>
            <p className="mb-3.5 mt-2 text-[12.5px] leading-relaxed text-muted">{mapFallback}</p>
            <Button
              variant="outline"
              size="sm"
              onClick={() => {
                if (retryMapRef.current) retryMapRef.current();
                else location.reload();
              }}
            >
              Coba lagi
            </Button>
          </div>
        </div>
      )}
    </section>
  );
}
