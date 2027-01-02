import { useEffect, useMemo, useRef, useState } from 'react';
import { Search, Plus } from 'lucide-react';
import { Button } from './ui/button';
import { Card } from './ui/card';
import { StatusPill } from './ui/badge';
import { Tabs, TabsList, TabsTrigger } from './ui/tabs';
import { cn } from '../lib/utils';
import {
  ACTIVE_STATUSES, COMPLETED_STATUSES, CANCELLED_STATUSES, STATUS_LABEL,
  sortedOrders, activeOrders, colorForOrder, isActiveOrder, etaRemaining, fmtEtaFor,
  fmtWibDateTime, csvCell,
} from '../lib/format';

const PAGE_SIZE = 15;
const FILTERS = [
  { id: 'all', label: 'Semua' },
  { id: 'active', label: 'Aktif' },
  { id: 'completed', label: 'Selesai' },
  { id: 'cancelled', label: 'Batal' },
];

export function OrdersPage({ store }) {
  const { orders, selectedId, setPage, selectOrder, setDrawerOrderId, askDelete, showToast } = store;
  const [search, setSearch] = useState('');
  const [filter, setFilter] = useState('all');
  const [page, setPageNum] = useState(1);
  const searchRef = useRef(null);

  const all = useMemo(() => sortedOrders(orders), [orders]);
  const counts = useMemo(() => ({
    all: all.length,
    active: all.filter(isActiveOrder).length,
    completed: all.filter((o) => COMPLETED_STATUSES.has(o.status)).length,
    cancelled: all.filter((o) => CANCELLED_STATUSES.has(o.status)).length,
  }), [all]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return all.filter((o) => {
      if (filter === 'active' && !isActiveOrder(o)) return false;
      if (filter === 'completed' && !COMPLETED_STATUSES.has(o.status)) return false;
      if (filter === 'cancelled' && !CANCELLED_STATUSES.has(o.status)) return false;
      if (q) {
        const hay = `${o.merchant || ''} ${o.booking_code || ''} ${o.driver_name || ''} ${o.dest_text || ''} ${o.id}`.toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });
  }, [all, filter, search]);

  const total = filtered.length;
  const pages = Math.max(1, Math.ceil(total / PAGE_SIZE));
  const current = Math.min(page, pages);
  const slice = filtered.slice((current - 1) * PAGE_SIZE, current * PAGE_SIZE);

  useEffect(() => {
    if (page > pages) setPageNum(pages);
  }, [page, pages]);

  useEffect(() => {
    const onKey = (e) => {
      if (e.key !== '/' || e.metaKey || e.ctrlKey || e.altKey) return;
      const tag = e.target?.tagName || '';
      if (tag === 'INPUT' || tag === 'TEXTAREA' || e.target?.isContentEditable) return;
      e.preventDefault();
      searchRef.current?.focus();
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, []);

  const exportCsv = () => {
    const rows = all;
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
    showToast(`${rows.length} tiket diekspor ke CSV`);
  };

  return (
    <div className="mx-auto w-full max-w-[1120px] px-4 pb-10 pt-[18px] md:px-7 md:pt-7">
      <div className="mb-[18px] flex items-end justify-between gap-4">
        <div>
          <h1 className="m-0 text-[23px] font-extrabold tracking-[-0.6px] text-ink md:text-[26px]">Pesanan</h1>
          <p className="mt-1 text-[12.5px] text-muted">{orders.size} tiket · {counts.active} aktif</p>
        </div>
        <div className="flex items-center gap-2">
          <Button variant="outline" size="sm" onClick={exportCsv}>Ekspor CSV</Button>
          <Button size="sm" className="hidden md:inline-flex" onClick={() => setPage('add')}>
            <Plus className="size-4" />
            <span>Tempel link</span>
          </Button>
        </div>
      </div>

      <div className="flex flex-wrap items-center justify-between gap-x-3.5 border-b border-border">
        <div className="mb-2 flex h-9 min-w-[220px] flex-1 items-center gap-2 rounded-[10px] border border-border bg-surface px-2.5 md:max-w-[300px] md:flex-none md:basis-[300px]">
          <Search className="size-[15px] shrink-0 text-muted" />
          <input
            ref={searchRef}
            type="search"
            value={search}
            onChange={(e) => { setSearch(e.target.value); setPageNum(1); }}
            placeholder="Cari merchant, kode, atau driver…"
            aria-label="Cari pesanan"
            autoComplete="off"
            className="min-w-0 flex-1 bg-transparent text-[13px] text-ink outline-none placeholder:text-faint"
          />
          <kbd className="hidden rounded-[5px] border border-border bg-surface2 px-1.5 py-px font-mono text-[10px] text-muted md:inline">/</kbd>
        </div>
        <Tabs value={filter} onValueChange={(v) => { setFilter(v); setPageNum(1); }}>
          <TabsList className="gap-5 border-b-0 md:gap-5">
            {FILTERS.map((f) => (
              <TabsTrigger key={f.id} value={f.id} className="pb-2.5">
                {f.label}
                {counts[f.id] > 0 && <span>{counts[f.id]}</span>}
              </TabsTrigger>
            ))}
          </TabsList>
        </Tabs>
      </div>

      <Card className="mt-1 overflow-hidden rounded-2xl">
        {slice.length === 0 ? (
          <div className="animate-slide-up px-5 py-12 text-center">
            <p className="font-mono text-[10px] uppercase tracking-[1px] text-faint">Tidak ketemu</p>
            <p className="mt-1.5 text-[15px] font-bold text-ink">Belum ada tiket yang cocok</p>
            <p className="mt-1 text-[12.5px] text-muted">Ubah filter atau kata kunci, atau tempel share link GrabFood baru.</p>
          </div>
        ) : (
          <div role="list" className="orders-stagger">
            {slice.map((o, i) => {
              const active = isActiveOrder(o);
              const color = active ? colorForOrder(orders, selectedId, o.id) : null;
              const hasEta = active && etaRemaining(o) != null;
              const sub = [o.booking_code || o.id, o.driver_name].filter(Boolean).join(' · ');
              return (
                <div
                  key={o.id}
                  role="listitem"
                  onClick={() => setDrawerOrderId(o.id)}
                  style={{ animationDelay: `${Math.min(i, 10) * 24}ms` }}
                  className="group grid cursor-pointer grid-cols-[8px_minmax(0,1fr)_auto] items-center gap-2.5 border-b border-bordersoft px-4 py-3.5 last:border-b-0 hover:bg-surface2 md:grid-cols-[10px_minmax(0,1fr)_108px_96px_auto] md:gap-3 md:px-[18px]"
                >
                  <span
                    className="block size-2 rounded-full md:size-2"
                    style={{ background: color || 'var(--border)' }}
                    aria-hidden="true"
                  />
                  <div className="min-w-0">
                    <div className="truncate text-[14px] font-semibold text-ink">{o.merchant || 'Menunggu data…'}</div>
                    <div className="mt-0.5 truncate font-mono text-[11px] text-muted">{sub}</div>
                  </div>
                  <div className="hidden justify-start md:flex">
                    <StatusPill status={o.status} />
                  </div>
                  <div className={cn('whitespace-nowrap text-right', active ? 'text-[14px] font-extrabold tracking-[-0.2px] text-green md:text-[15px]' : 'font-mono text-[10.5px] font-medium text-muted md:text-[11.5px]')}>
                    {active && hasEta ? fmtEtaFor(o) : fmtWibDateTime(o.created_at)}
                  </div>
                  <div className="hidden justify-end gap-1 opacity-0 transition-opacity group-hover:opacity-100 group-focus-within:opacity-100 md:flex">
                    {active && (
                      <Button variant="outline" size="sm" className="h-[30px] rounded-lg px-2.5 text-[11.5px]" onClick={(e) => { e.stopPropagation(); setPage('map'); selectOrder(o.id); }}>Peta</Button>
                    )}
                    <Button variant="ghost" size="sm" className="h-[30px] rounded-lg px-2.5 text-[11.5px]" onClick={(e) => { e.stopPropagation(); setDrawerOrderId(o.id); }}>Detail</Button>
                    <Button variant="ghost" size="sm" className="h-[30px] rounded-lg px-2.5 text-[11.5px]" onClick={(e) => { e.stopPropagation(); askDelete(o); }}>Hapus</Button>
                  </div>
                </div>
              );
            })}
          </div>
        )}

        {total > PAGE_SIZE && (
          <div className="flex items-center justify-between border-t border-bordersoft px-[18px] py-3">
            <span className="font-mono text-[11px] text-muted">
              {(current - 1) * PAGE_SIZE + 1}–{Math.min(total, current * PAGE_SIZE)} / {total}
            </span>
            <div className="flex items-center gap-1.5">
              <button
                type="button"
                disabled={current <= 1}
                onClick={() => setPageNum(current - 1)}
                className="h-[30px] min-w-[30px] rounded-lg border border-border bg-surface px-2 text-xs text-ink disabled:opacity-40"
              >‹</button>
              <span className="grid h-[30px] place-items-center rounded-lg bg-ink px-2 font-mono text-[12px] font-semibold text-surface">{current}/{pages}</span>
              <button
                type="button"
                disabled={current >= pages}
                onClick={() => setPageNum(current + 1)}
                className="h-[30px] min-w-[30px] rounded-lg border border-border bg-surface px-2 text-xs text-ink disabled:opacity-40"
              >›</button>
            </div>
          </div>
        )}
      </Card>
    </div>
  );
}
