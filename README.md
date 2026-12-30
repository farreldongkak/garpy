# GARP v2 — GrabFood Live Order Tracker (`garpy`)

Self-hosted GrabFood Live Order Tracker dengan backend **Node.js ≥ 22.5 zero-dependency** (`node:http` + `node:sqlite`), **Unified SSE** anti-bocor untuk multi-order aktif bersamaan, UI/UX **Light & Dark Theme** (Map-First Edge-to-Edge di mobile), serta app **Android native Kotlin + Jetpack Compose** dengan tampilan Papan Dispatch yang sama.

## Fitur Utama

- **Integrasi Penuh GrabFood Share-My-Ride API (`src/grab.mjs`)**
  - Ekstraksi otomatis satu atau banyak URL dari teks share GrabFood lengkap.
  - Resolver 3-fallback (`GET` manual redirect → `GET` follow → `HEAD` manual) + cache `short_code → token` + hint merchant dari `og_description`.
  - Decoder polyline jalan aktual presisi **`1e6`** + segmen `traffic` (`0` lancar / `1` padat).
  - Deteksi kondisi terminal gabungan (`COMPLETED`, `completeFlag=1`, `"Thanks for ordering"`), filter reset GPS `(0, 0)`, dan deteksi double-order (`plannedSteps` → `multi_stop`).
- **Arsitektur Multi-Order Aktif Anti-Bug**
  - **1 Unified SSE Stream (`GET /api/stream`)** untuk semua order aktif + statistik sekaligus.
  - **Concurrent Isolated Poller (`Promise.allSettled`)** per order dengan lock `inFlight` dan backoff `429` terpisah.
  - Deduplikasi berdasarkan `link`, `share_id`, dan `orderId`.
- **UI/UX "Papan Dispatch" + Light & Dark Theme**
  - **Karakter kertas-tinta**: tipografi **Bricolage Grotesque + DM Mono** (self-hosted di `public/fonts/`, aman offline), header masthead bersih dengan jam WIB live + LED koneksi, kartu tiket dengan hard shadow, peta warm palette custom di light/dark.
  - **Map-First Edge-to-Edge** di mobile: tanpa topbar di halaman Peta, tab order mengambang, bottom sheet tiket yang bisa di-**drag** (tap atau geser untuk expand/collapse), marker driver beranimasi halus antar poll, rute terpilih dengan dash flow.
  - **Buku Pesanan**: ledger dengan filter berhitung, pencarian (`/` shortcut), konfirmasi hapus via dialog, dan **Ekspor CSV**.
  - **Rapor**: hero angka hari ini + ringkasan ala struk, grafik Chart.js bertema, rentang **7H / 30H / 90H**, dan distribusi status.
  - **Navigasi hash** (`#/peta`, `#/pesanan`, `#/analitik`, `#/tempel`) — tombol Back browser & deep link berfungsi; transisi halaman pakai View Transitions API.
  - **ETA countdown lokal** per detik, tema Light / Dark tersimpan di `localStorage` dan sinkron ke MapLibre + Chart.js, serta dukungan `prefers-reduced-motion` dan `focus-visible`.
  - Zona waktu **WIB (`Asia/Jakarta`)** akurat untuk semua jam dan statistik.
- **Android Native App (`android/`) — Kotlin + Jetpack Compose**
  - Ditulis ulang native dengan **Jetpack Compose** dan **MapLibre Android SDK** (bukan WebView): peta live dengan palette kertas-tinta custom di light/dark, rute GeoJSON + dash flow, marker driver beranimasi, chip order aktif, dan bottom sheet inspector yang bisa di-drag.
  - Layar native untuk **Peta, Pesanan (ledger + cari/filter/hapus), Rapor (hero + struk + grafik bar + top merchant + distribusi status), Tempel link, dan Detail tiket** — semua bicara ke REST + SSE `/api/stream` yang sama dengan web.
  - Fitur utama **Share via GARP** tetap jalan lewat `ACTION_SEND` (`text/plain`): share link GrabFood → langsung ditambahkan & dipantau; plus pengaturan URL server, tema Light/Dark tersimpan, dan build APK otomatis via GitHub Actions (`.github/workflows/android-build.yml`, artifact `garp-debug-apk` & `garp-release-apk-unsigned`).

## Jalankan Lokal

```bash
# Node.js >= 22.5 (tanpa npm install)
node server.mjs
# http://localhost:3000
```

Jalankan test:

```bash
npm test
```

## Deployment & Build APK

Lihat panduan lengkap di **[DEPLOY.md](./DEPLOY.md)** (Docker Compose, systemd, Caddy/Nginx SSE, Cloudflare Tunnel, Railway/Render, dan download APK dari GitHub Actions).

## Endpoint API

| Method | Path | Keterangan |
|---|---|---|
| `GET` | `/health` | Health check |
| `GET` | `/api/orders` | Daftar semua pesanan (terbaru dulu) |
| `GET` | `/api/orders/:id` | Detail satu pesanan + log `events` |
| `POST` | `/api/orders` | Tambah 1 atau banyak link Grab (`{"link": "..."}`) |
| `POST` | `/api/orders/:id/refresh` | Poll ulang langsung satu pesanan |
| `DELETE` | `/api/orders/:id` | Hapus pesanan |
| `GET` | `/api/stats` | Statistik WIB (`today_count`, `daily`, `top_merchants`, `status_breakdown`, `avg_eta_seconds`) |
| `GET` | `/api/stream` | Unified SSE untuk semua pesanan & statistik |
| `GET` | `/api/orders/:id/stream` | SSE per-order (kompatibilitas) |
