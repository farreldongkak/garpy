export const ACTIVE_STATUSES = new Set(['prepare', 'allocated', 'ontheway']);
export const COMPLETED_STATUSES = new Set(['completed', 'delivered']);
export const CANCELLED_STATUSES = new Set(['cancelled', 'expired']);

export const STATUS_LABEL = {
  prepare: 'Disiapkan',
  allocated: 'Ke resto',
  ontheway: 'Melaju',
  completed: 'Selesai',
  delivered: 'Tiba',
  cancelled: 'Batal',
  expired: 'Kedaluwarsa',
};

export const SELECTED_COLOR = '#00B14F';
export const ORDER_COLORS = ['#2F6FED', '#F38522', '#7C3AED', '#EE6352', '#0E9AA7'];

export const MAP_STYLES = {
  light: '/api/map/ofm/styles/positron',
  dark: '/api/map/ofm/styles/dark',
};

export const DASH_SEQUENCE = [
  [0, 4, 3], [0.5, 4, 2.5], [1, 4, 2], [1.5, 4, 1.5], [2, 4, 1], [2.5, 4, 0.5],
  [3, 4, 0], [0, 0.5, 3, 3.5], [0, 1, 3, 3], [0, 1.5, 3, 2.5], [0, 2, 3, 2],
  [0, 2.5, 3, 1.5], [0, 3, 3, 1], [0, 3.5, 3, 0.5],
];

export const MAP_PALETTES = {
  light: {
    background: '#F0F1F3', water: '#C5DCF0', waterway: '#B3CFE8', park: '#DCEBD3', wood: '#D3E5C8',
    residential: '#F1F2F4', building: '#E4E6EA', buildingOutline: '#DADDE2', roadMinor: '#FFFFFF',
    roadPath: '#FFFFFF', roadCasing: '#DCE0E6', roadInner: '#FFFFFF', motorwayCasing: '#D9DEE5',
    motorwayInner: '#FFFFFF', label: '#2A2F35', labelHalo: '#FFFFFF', roadLabel: '#6B737C',
    waterLabel: '#4F7BA6', boundary: '#C6CCD4',
  },
  dark: {
    background: '#14181D', water: '#152C40', waterway: '#1B3850', park: '#17261C', wood: '#1A2B20',
    residential: '#171B21', building: '#20262E', buildingOutline: '#2A323C', roadMinor: '#242A33',
    roadPath: '#222831', roadCasing: '#2E3641', roadInner: '#3A4350', motorwayCasing: '#3B4553',
    motorwayInner: '#4A5565', label: '#D7DEE7', labelHalo: '#14181D', roadLabel: '#8C97A3',
    waterLabel: '#7FA8C9', boundary: '#333C47',
  },
};

function rasterFallbackStyle(theme, sourceDefs) {
  const sources = {};
  const layers = [
    { id: 'background', type: 'background', paint: { 'background-color': MAP_PALETTES[theme].background } },
  ];
  sourceDefs.forEach((def, i) => {
    const id = `garp-raster-${i}`;
    sources[id] = {
      type: 'raster',
      tiles: def.tiles,
      tileSize: 256,
      maxzoom: def.maxzoom || 19,
      ...(def.attribution ? { attribution: def.attribution } : {}),
    };
    layers.push({ id, type: 'raster', source: id, paint: { 'raster-fade-duration': 180 } });
  });
  return { version: 8, sources, layers };
}

const ESRI = 'https://server.arcgisonline.com/ArcGIS/rest/services';
const ESRI_ATTRIB = '© Esri — World Street Map';
const ESRI_DARK_ATTRIB = '© Esri — Dark Gray Base';

export const MAP_FALLBACK_STYLES = {
  light: [
    rasterFallbackStyle('light', [
      { tiles: ['/api/map/tile/esri-street/{z}/{x}/{y}'], maxzoom: 19, attribution: ESRI_ATTRIB },
    ]),
    rasterFallbackStyle('light', [
      { tiles: [`${ESRI}/World_Street_Map/MapServer/tile/{z}/{y}/{x}`], maxzoom: 19, attribution: ESRI_ATTRIB },
    ]),
  ],
  dark: [
    rasterFallbackStyle('dark', [
      { tiles: ['/api/map/tile/esri-dark-base/{z}/{x}/{y}'], maxzoom: 16, attribution: ESRI_DARK_ATTRIB },
      { tiles: ['/api/map/tile/esri-dark-ref/{z}/{x}/{y}'], maxzoom: 16 },
    ]),
    rasterFallbackStyle('dark', [
      { tiles: [`${ESRI}/Canvas/World_Dark_Gray_Base/MapServer/tile/{z}/{y}/{x}`], maxzoom: 16, attribution: ESRI_DARK_ATTRIB },
      { tiles: [`${ESRI}/Canvas/World_Dark_Gray_Reference/MapServer/tile/{z}/{y}/{x}`], maxzoom: 16 },
    ]),
  ],
};

const wibTimeFmt = new Intl.DateTimeFormat('id-ID', { timeZone: 'Asia/Jakarta', hour: '2-digit', minute: '2-digit', hour12: false });
const wibDateTimeFmt = new Intl.DateTimeFormat('id-ID', { timeZone: 'Asia/Jakarta', day: '2-digit', month: 'short', hour: '2-digit', minute: '2-digit', hour12: false });
const wibFullDateFmt = new Intl.DateTimeFormat('id-ID', { timeZone: 'Asia/Jakarta', weekday: 'long', day: 'numeric', month: 'long' });

export function fmtWibTime(iso) {
  if (!iso) return '—';
  const d = new Date(iso);
  return Number.isNaN(d.getTime()) ? '—' : `${wibTimeFmt.format(d)} WIB`;
}

export function fmtWibDateTime(iso) {
  if (!iso) return '—';
  const d = new Date(iso);
  return Number.isNaN(d.getTime()) ? '—' : wibDateTimeFmt.format(d);
}

export function fmtWibFullDate(ymd) {
  if (!ymd) return 'Hari ini (WIB)';
  const d = new Date(`${ymd}T00:00:00+07:00`);
  return Number.isNaN(d.getTime()) ? 'Hari ini (WIB)' : wibFullDateFmt.format(d);
}

export function fmtWibClockNow() {
  return new Intl.DateTimeFormat('id-ID', { timeZone: 'Asia/Jakarta', hour: '2-digit', minute: '2-digit', second: '2-digit', hour12: false }).format(new Date());
}

export function fmtEta(sec) {
  if (sec == null || !Number.isFinite(sec)) return '—';
  if (sec <= 0) return 'Tiba';
  if (sec < 60) return `${Math.round(sec)} dtk`;
  return `${Math.round(sec / 60)} mnt`;
}

export function fmtEtaShort(sec) {
  if (sec == null || !Number.isFinite(sec)) return '—';
  if (sec <= 0) return 'Tiba';
  if (sec < 60) return `${Math.round(sec)}d`;
  return `${Math.round(sec / 60)}m`;
}

export function etaRemaining(order, now = Date.now()) {
  if (!order || order.eta_seconds == null || !Number.isFinite(order.eta_seconds)) return null;
  const elapsed = Math.max(0, (now - (order._receivedAt || now)) / 1000);
  return Math.max(0, order.eta_seconds - elapsed);
}

export const fmtEtaFor = (order, now) => fmtEta(etaRemaining(order, now));
export const fmtEtaShortFor = (order, now) => fmtEtaShort(etaRemaining(order, now));

export function arrivalClock(remSec, now = Date.now()) {
  return wibTimeFmt.format(new Date(now + remSec * 1000));
}

export function rupiah(n) {
  return 'Rp ' + Number(n || 0).toLocaleString('id-ID');
}

export function csvCell(value) {
  const s = String(value ?? '');
  return /[",\r\n]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s;
}

export const isActiveOrder = (o) => !!o && ACTIVE_STATUSES.has(o.status);

export function sortedOrders(ordersMap) {
  return [...ordersMap.values()].sort((a, b) => String(b.created_at || '').localeCompare(String(a.created_at || '')));
}

export function activeOrders(ordersMap) {
  return sortedOrders(ordersMap).filter(isActiveOrder);
}

export function colorForOrder(ordersMap, selectedId, id) {
  if (id === selectedId) return SELECTED_COLOR;
  const idx = activeOrders(ordersMap).filter((o) => o.id !== selectedId).findIndex((o) => o.id === id);
  if (idx >= 0) return ORDER_COLORS[idx % ORDER_COLORS.length];
  let hash = 0;
  const s = String(id || '');
  for (let i = 0; i < s.length; i++) hash = (hash * 31 + s.charCodeAt(i)) >>> 0;
  return ORDER_COLORS[hash % ORDER_COLORS.length];
}

export function headlineFor(order) {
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

export function stageFor(status) {
  return { prepare: 0, allocated: 1, ontheway: 2, completed: 3, delivered: 3 }[status] ?? null;
}

export function driverKey(o) {
  return (o.driver_plate || o.driver_name || '').trim().toLowerCase() || `order-${o.id}`;
}

export function shortDriverName(o) {
  return String(o.driver_name || 'Driver').trim().split(/\s+/)[0] || 'Driver';
}

export function prefersReducedMotion() {
  return typeof window.matchMedia === 'function' && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
}

export function buildLastNDays(dailyMap, days) {
  const out = [];
  const now = new Date();
  const wibDayFmt = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Jakarta', year: 'numeric', month: '2-digit', day: '2-digit' });
  const labelFmt = new Intl.DateTimeFormat('id-ID', { timeZone: 'Asia/Jakarta', day: 'numeric', month: 'short' });
  for (let i = days - 1; i >= 0; i--) {
    const d = new Date(now.getTime() - i * 86400000);
    const key = wibDayFmt.format(d);
    out.push({ key, label: labelFmt.format(d), count: (dailyMap && dailyMap[key]) || 0 });
  }
  return out;
}

export const GRAB_URL_PREVIEW_RE = /https:\/\/(?:app\.grab\.com\/(?:s\/[A-Za-z0-9_-]+|open\?[^\s<>()]+)|sharelocation\.grab\.com\/o\/[A-Za-z0-9]+)/gi;

export function detectGrabUrls(text) {
  const matches = [...new Set((String(text || '').match(GRAB_URL_PREVIEW_RE) || []).map((u) => u.replace(/[).,!'"\]}>]+$/g, '')))];
  return matches;
}
