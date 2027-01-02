import { X, Star } from 'lucide-react';
import { Button } from './ui/button';
import { StatusPill } from './ui/badge';
import { Dialog, DialogContent, DialogTitle, DialogDescription } from './ui/dialog';
import { isActiveOrder, fmtEtaFor, fmtWibTime, fmtWibDateTime } from '../lib/format';

function SectionTitle({ children }) {
  return <h4 className="mb-1 text-[11px] font-semibold text-faint">{children}</h4>;
}

function KvRow({ label, children }) {
  return (
    <div className="flex items-start justify-between gap-3 border-b border-bordersoft py-2 text-[13px]">
      <span className="shrink-0 text-muted">{label}</span>
      <span className="break-words text-right font-medium text-ink">{children}</span>
    </div>
  );
}

export function DetailSheet({ store }) {
  const { drawerOrderId, setDrawerOrderId, orders, askDelete, setPage, selectOrder } = store;
  const order = drawerOrderId ? orders.get(drawerOrderId) : null;
  if (!drawerOrderId || !order) return null;
  const active = isActiveOrder(order);
  const events = Array.isArray(order.events) ? order.events : [];

  return (
    <Dialog open onOpenChange={(open) => { if (!open) setDrawerOrderId(null); }}>
      <DialogContent side="sheet" hideClose>
        <div className="flex items-start justify-between gap-3 border-b border-border px-5 pb-3.5 pt-[18px]">
          <div className="min-w-0">
            <span className="font-mono text-[10.5px] text-muted">{order.booking_code || order.id}</span>
            <DialogTitle className="mt-0.5 text-[18px] leading-tight">{order.merchant || 'Detail Tiket'}</DialogTitle>
            <DialogDescription className="sr-only">Detail tiket {order.merchant || order.id}</DialogDescription>
          </div>
          <Button variant="outline" size="iconRoundSm" onClick={() => setDrawerOrderId(null)} aria-label="Tutup detail">
            <X className="size-4" />
          </Button>
        </div>

        <div className="flex-1 overflow-y-auto px-5 pb-2 pt-4">
          <section className="mb-[18px]">
            <SectionTitle>Status</SectionTitle>
            <div>
              <KvRow label="Keadaan"><StatusPill status={order.status} /></KvRow>
              {order.status_message && <KvRow label="Pesan">{order.status_message}</KvRow>}
              <KvRow label="Estimasi tiba"><span className="font-mono">{fmtEtaFor(order)}</span></KvRow>
              {order.multi_stop && <KvRow label="Pengantaran"><span className="font-semibold text-orange-ink">Double order (multi-stop)</span></KvRow>}
            </div>
          </section>

          <section className="mb-[18px]">
            <SectionTitle>Driver &amp; Kendaraan</SectionTitle>
            <div>
              <KvRow label="Nama">
                <span className="inline-flex items-center gap-1">
                  {order.driver_name || '—'}
                  {order.driver_rating != null && (
                    <span className="inline-flex items-center gap-0.5 text-[12px] text-slate">
                      <Star className="size-3 fill-sunflower text-sunflower" />{Number(order.driver_rating).toFixed(1)}
                    </span>
                  )}
                </span>
              </KvRow>
              <KvRow label="Kendaraan">{order.driver_vehicle || '—'}</KvRow>
              <KvRow label="Plat nomor"><span className="font-mono">{order.driver_plate || '—'}</span></KvRow>
              <KvRow label="Tujuan">{order.dest_text || '—'}</KvRow>
            </div>
          </section>

          <section className="mb-[18px]">
            <SectionTitle>Waktu (WIB)</SectionTitle>
            <div>
              <KvRow label="Masuk"><span className="font-mono">{fmtWibDateTime(order.created_at)}</span></KvRow>
              <KvRow label="Diperbarui"><span className="font-mono">{fmtWibDateTime(order.updated_at)}</span></KvRow>
              {order.complete_time && <KvRow label="Selesai"><span className="font-mono">{fmtWibDateTime(order.complete_time)}</span></KvRow>}
            </div>
          </section>

          <section className="mb-[18px]">
            <SectionTitle>Log Aktivitas</SectionTitle>
            {events.length === 0 ? (
              <p className="text-[12.5px] text-muted">Belum ada riwayat kejadian.</p>
            ) : (
              <ul className="mt-2 space-y-3">
                {events.map((ev, i) => (
                  <li key={ev.id ?? i} className="relative flex gap-2.5 pl-0.5">
                    <span className="mt-1 size-2 shrink-0 rounded-full bg-green" />
                    <div className="min-w-0">
                      <span className="block font-mono text-[10px] text-faint">{fmtWibTime(ev.ts)}</span>
                      <span className="block text-[12.5px] leading-snug text-slate">{ev.text}</span>
                    </div>
                  </li>
                ))}
              </ul>
            )}
          </section>
        </div>

        <div className="flex items-center gap-2 border-t border-border px-5 pb-[calc(14px+env(safe-area-inset-bottom))] pt-3">
          <Button variant="ghost" size="sm" onClick={() => askDelete(order)}>Hapus</Button>
          <div className="ml-auto flex gap-2">
            {order.link && (
              <Button asChild variant="outline" size="sm">
                <a href={order.link} target="_blank" rel="noopener noreferrer">Buka Grab</a>
              </Button>
            )}
            {active && (
              <Button size="sm" onClick={() => { setDrawerOrderId(null); setPage('map'); selectOrder(order.id); }}>
                Lihat di Peta
              </Button>
            )}
          </div>
        </div>
      </DialogContent>
    </Dialog>
  );
}
