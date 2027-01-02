// Server-side map proxy so phones only need to reach the GARP server.
// Proxies OpenFreeMap styles/tiles/fonts/sprites and raster fallbacks (CARTO/OSM).
const OFM_BASE = 'https://tiles.openfreemap.org';
const FETCH_TIMEOUT_MS = 12000;
const BROWSER_UA = 'Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36';
const MAX_CACHE_BYTES = 24 * 1024 * 1024;

const OFM_PREFIXES = ['styles', 'planet', 'fonts', 'sprites', 'natural_earth'];

const ESRI_BASE = 'https://server.arcgisonline.com/ArcGIS/rest/services';
const TILE_UPSTREAMS = {
  'esri-street': (z, x, y) => `${ESRI_BASE}/World_Street_Map/MapServer/tile/${z}/${y}/${x}`,
  'esri-dark-base': (z, x, y) => `${ESRI_BASE}/Canvas/World_Dark_Gray_Base/MapServer/tile/${z}/${y}/${x}`,
  'esri-dark-ref': (z, x, y) => `${ESRI_BASE}/Canvas/World_Dark_Gray_Reference/MapServer/tile/${z}/${y}/${x}`,
};
const TILE_MAX_ZOOM = {
  'esri-street': 19,
  'esri-dark-base': 16,
  'esri-dark-ref': 16,
};

const cache = new Map();
let cacheBytes = 0;

function cacheGet(key) {
  const item = cache.get(key);
  if (!item) return null;
  if (Date.now() - item.ts > item.ttl) {
    cache.delete(key);
    cacheBytes -= item.body.length;
    return null;
  }
  cache.delete(key);
  cache.set(key, item);
  return item;
}

function cacheSet(key, item) {
  if (item.body.length > MAX_CACHE_BYTES / 4) return;
  const old = cache.get(key);
  if (old) {
    cacheBytes -= old.body.length;
    cache.delete(key);
  }
  cache.set(key, item);
  cacheBytes += item.body.length;
  while (cacheBytes > MAX_CACHE_BYTES && cache.size > 1) {
    const first = cache.entries().next().value;
    if (!first) break;
    cache.delete(first[0]);
    cacheBytes -= first[1].body.length;
  }
}

function rewriteOfmJson(value, origin) {
  if (typeof value === 'string') {
    if (value.startsWith(`${OFM_BASE}/`)) {
      return `${origin}/api/map/ofm/${value.slice(OFM_BASE.length + 1)}`;
    }
    return value;
  }
  if (Array.isArray(value)) return value.map((v) => rewriteOfmJson(v, origin));
  if (value && typeof value === 'object') {
    const out = {};
    for (const [k, v] of Object.entries(value)) out[k] = rewriteOfmJson(v, origin);
    return out;
  }
  return value;
}

function parseOfmPath(raw) {
  let decoded;
  try {
    decoded = decodeURIComponent(raw);
  } catch {
    return false;
  }
  if (!decoded || decoded.startsWith('/') || decoded.includes('..') || decoded.includes('\\')) return false;
  if (/[?#]/.test(decoded)) return false;
  const top = decoded.split('/')[0];
  return OFM_PREFIXES.includes(top);
}

async function fetchUpstream(upstreamUrl, headers = {}) {
  const res = await fetch(upstreamUrl, {
    headers: {
      'User-Agent': 'GARP-MapProxy/1.0 (self-hosted GrabFood tracker)',
      Accept: '*/*',
      ...headers,
    },
    redirect: 'follow',
    signal: AbortSignal.timeout(FETCH_TIMEOUT_MS),
  });
  if (!res.ok) throw new Error(`upstream ${res.status}`);
  const type = res.headers.get('content-type') || 'application/octet-stream';
  const body = Buffer.from(await res.arrayBuffer());
  return { body, type };
}

function requestOrigin(req) {
  let proto = String(req.headers['x-forwarded-proto'] || '').split(',')[0].trim();
  if (!proto) {
    const forwarded = String(req.headers.forwarded || '');
    const m = forwarded.match(/proto=([a-z]+)/i);
    if (m) proto = m[1].toLowerCase();
  }
  if (!proto && req.headers['front-end-https'] === 'on') proto = 'https';
  if (!proto) proto = req.socket && req.socket.encrypted ? 'https' : 'http';
  const host = String(req.headers['x-forwarded-host'] || req.headers.host || 'localhost').split(',')[0].trim();
  return `${proto}://${host}`;
}

function tileHeaders() {
  return {
    'User-Agent': BROWSER_UA,
    Accept: 'image/avif,image/webp,image/apng,image/svg+xml,image/*,*/*;q=0.8',
  };
}

export async function handleMapProxy(req, res, url, sendJson) {
  if (req.method !== 'GET' && req.method !== 'HEAD') {
    return sendJson(res, 405, { error: 'Method tidak didukung' });
  }
  const p = url.pathname;

  if (p.startsWith('/api/map/ofm/')) {
    const raw = p.slice('/api/map/ofm/'.length);
    if (!parseOfmPath(raw)) return sendJson(res, 400, { error: 'Path peta tidak valid' });

    const cacheKey = `ofm:${raw}`;
    let item = cacheGet(cacheKey);
    if (!item) {
      try {
        const out = await fetchUpstream(`${OFM_BASE}/${raw}`);
        const isJson = /json/i.test(out.type) || raw.startsWith('styles/') || raw === 'planet' || raw.endsWith('.json');
        const ttl = raw.startsWith('styles/') || raw === 'planet'
          ? 5 * 60 * 1000
          : raw.startsWith('sprites/') || raw.startsWith('fonts/')
            ? 24 * 60 * 60 * 1000
            : 60 * 60 * 1000;
        item = { ...out, isJson, ts: Date.now(), ttl };
        cacheSet(cacheKey, item);
      } catch {
        return sendJson(res, 502, { error: 'Gagal memuat resource peta dari upstream' });
      }
    }

    let body = item.body;
    let type = item.type;
    if (item.isJson) {
      try {
        const parsed = JSON.parse(item.body.toString('utf8'));
        body = Buffer.from(JSON.stringify(rewriteOfmJson(parsed, requestOrigin(req))));
        type = 'application/json; charset=utf-8';
      } catch {}
    }
    res.writeHead(200, {
      'content-type': type,
      'cache-control': 'public, max-age=300',
      'content-length': body.length,
      'access-control-allow-origin': '*',
    });
    return res.end(req.method === 'HEAD' ? undefined : body);
  }

  const tileMatch = p.match(/^\/api\/map\/tile\/(esri-street|esri-dark-base|esri-dark-ref)\/(\d{1,2})\/(\d+)\/(\d+)(?:\.(?:png|jpg))?$/);
  if (tileMatch) {
    const [, provider, zs, xs, ys] = tileMatch;
    const z = Number(zs);
    const x = Number(xs);
    const y = Number(ys);
    const max = 2 ** z;
    if (!Number.isInteger(z) || z < 0 || z > TILE_MAX_ZOOM[provider] || x < 0 || y < 0 || x >= max || y >= max) {
      return sendJson(res, 400, { error: 'Koordinat tile tidak valid' });
    }

    const cacheKey = `tile:${provider}:${z}:${x}:${y}`;
    let item = cacheGet(cacheKey);
    if (!item) {
      try {
        const out = await fetchUpstream(TILE_UPSTREAMS[provider](z, x, y), tileHeaders());
        const type = /image\//i.test(out.type) ? out.type : 'image/png';
        item = { ...out, type, ts: Date.now(), ttl: 30 * 60 * 1000 };
        cacheSet(cacheKey, item);
      } catch {
        return sendJson(res, 502, { error: 'Gagal memuat tile peta dari upstream' });
      }
    }
    res.writeHead(200, {
      'content-type': item.type,
      'cache-control': 'public, max-age=1800',
      'content-length': item.body.length,
      'access-control-allow-origin': '*',
    });
    return res.end(req.method === 'HEAD' ? undefined : item.body);
  }

  return sendJson(res, 404, { error: 'Endpoint peta tidak ditemukan' });
}
