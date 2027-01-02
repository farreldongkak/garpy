# GARP v2 — GrabFood Live Order Tracker (`garpy`)

Self-hosted GrabFood Live Order Tracker dengan backend **Node.js ≥ 22.5 zero-dependency** (`node:http` + `node:sqlite`), **Unified SSE** anti-bocor untuk multi-order aktif bersamaan, frontend **React 18 + Vite + Tailwind CSS + komponen shadcn/ui (Radix)** dengan **Light & Dark Theme** ala Grab (Map-First Edge-to-Edge di mobile), serta app **Android native Kotlin + Jetpack Compose** dengan tampilan yang sama.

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
- **UI/UX "Satu Tiket" + Light & Dark Theme**
  - **Palet Grab-inspired**: tipografi **Inter + JetBrains Mono** (self-hosted di `public/fonts/`, aman offline), aksen Grab Green `#00B14F`, permukaan putih/abu bersih dengan border halus, **sidebar desktop yang bisa di-compact jadi rail ikon** (tersimpan di `localStorage`, dengan tooltip), dan bottom tab di mobile, peta light/dark custom.
  - **Komponen shadcn/ui (Radix)**: Button, Badge/StatusPill, Card, Tabs, Dialog (drawer detail + konfirmasi), Tooltip — semua di-styling dengan token desain GARP; source di `web/src/`, hasil build masuk `public/`.
  - **Peta tahan jaringan HP**: style/tile/font/sprite OpenFreeMap diproxy lewat server GARP (`/api/map/...`), jadi HP cukup konek ke server; kalau OpenFreeMap gagal, otomatis fallback ke raster Esri (light/dark) dan tombol **Coba lagi** tanpa reload aplikasi.
  - **Map-First "Satu Tiket"**: peta full-bleed dengan kontrol mengambang, kartu tiket fokus di bawah (status, headline, ETA + jam sampai, progress 4 segmen, merchant, driver + rating, aksi **Buka di Grab** / refresh / detail), pager `< 1 / 4 >` + swipe antar order aktif, double-order banner dari `multi_stop`, marker driver digabung per driver (badge jumlah order) dengan label `Nama · ETA`, rute terpilih hijau dengan casing + dash flow, order lain ghosted putus-putus, tombol **Lihat semua** dan bottom sheet yang bisa di-drag.
  - **Pesanan**: daftar lapang dengan pencarian (`/` shortcut), tab filter berhitung (Semua/Aktif/Selesai/Batal), pager, detail drawer dengan timeline, konfirmasi hapus via dialog, dan **Ekspor CSV**.
  - **Rapor**: hero angka hari ini + ringkasan KPI, grafik Chart.js bertema, rentang **7H / 30H / 90H**, top merchant, dan distribusi status.
  - **Navigasi hash** (`#/peta`, `#/pesanan`, `#/analitik`, `#/tempel`) — tombol Back browser & deep link berfungsi; perpindahan halaman beranimasi slide/fade, baris daftar & kartu muncul bertahap, indikator bottom tab meluncur, drawer/dialog beranimasi buka-tutup, dan layout mobile aman dari overflow horizontal.
  - **ETA countdown lokal** per detik, tema Light / Dark tersimpan di `localStorage` dan sinkron ke MapLibre + Chart.js, serta dukungan `prefers-reduced-motion` dan `focus-visible`.
  - Zona waktu **WIB (`Asia/Jakarta`)** akurat untuk semua jam dan statistik.
- **Android Native App (`android/`) — Kotlin + Jetpack Compose**
  - Native **Jetpack Compose** + **MapLibre Android SDK** (bukan WebView): tema & tipografi sama (Inter + JetBrains Mono, palet Grab light/dark), peta full-bleed dengan kartu tiket "Satu Tiket" yang bisa di-drag & di-swipe, pager order, marker driver digabung per driver, rute hijau + dash flow, dan banner double order.
  - Layar native untuk **Peta, Pesanan (daftar lapang + cari/filter/pager), Rapor (hero + ringkasan + grafik bar + top merchant + distribusi status), Tempel link, dan Detail tiket** — semua bicara ke REST + SSE `/api/stream` yang sama dengan web.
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

## Frontend Web (React + Vite + Tailwind + shadcn/ui)

Source ada di `web/` (React 18, Vite, Tailwind CSS, Radix UI / komponen shadcn-style). Hasil build di-commit ke `public/` supaya runtime server & Docker tetap zero-dependency tanpa langkah build.

```bash
npm install          # sekali saja (devDependencies frontend)
npm run build:web    # build web/ → public/ (index.html + assets/)
npm run dev:web      # opsional: Vite dev server :5173, proxy /api → :3000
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
| `GET` | `/api/map/ofm/*` | Proxy style/tile/font/sprite OpenFreeMap (URL di-rewrite ke server GARP) |
| `GET` | `/api/map/tile/esri-*` | Proxy tile raster fallback Esri (street / dark gray base + reference) |
| `GET` | `/api/orders/:id/stream` | SSE per-order (kompatibilitas) |
