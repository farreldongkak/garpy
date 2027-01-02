import { useEffect, useRef, useState } from 'react';
import { Card } from './ui/card';
import { buildLastNDays, fmtEta, fmtWibFullDate, rupiah, prefersReducedMotion } from '../lib/format';
import { cn } from '../lib/utils';

function SummaryRow({ label, value, last }) {
  return (
    <div className={cn('flex items-center justify-between gap-3 py-[9px]', !last && 'border-b border-bordersoft')}>
      <span className="text-[13px] text-muted">{label}</span>
      <b className="text-[13.5px] font-bold text-ink">{value}</b>
    </div>
  );
}

export function AnalyticsPage({ store }) {
  const { stats, theme } = store;
  const [range, setRange] = useState(30);
  const canvasRef = useRef(null);
  const chartRef = useRef(null);

  useEffect(() => {
    if (!stats || typeof window.Chart === 'undefined' || !canvasRef.current) return;
    const series = buildLastNDays(stats.daily, range);
    const cs = getComputedStyle(document.documentElement);
    const cssVar = (name, fallback) => cs.getPropertyValue(name).trim() || fallback;
    const green = cssVar('--green', '#00B14F');
    const greenDark = cssVar('--green-dark', '#00804A');
    const ink = cssVar('--ink', '#161A1D');
    const muted = cssVar('--muted', '#697078');
    const gridLine = cssVar('--border-soft', '#F0F2F5');
    const surface = cssVar('--surface', '#FFFFFF');
    const reduced = prefersReducedMotion();

    if (chartRef.current) chartRef.current.destroy();
    chartRef.current = new window.Chart(canvasRef.current, {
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
    return () => {
      if (chartRef.current) {
        chartRef.current.destroy();
        chartRef.current = null;
      }
    };
  }, [stats, range, theme]);

  const series = stats ? buildLastNDays(stats.daily, range) : [];
  const sum = series.reduce((acc, d) => acc + d.count, 0);
  const peak = series.reduce((best, d) => (d.count > (best?.count ?? -1) ? d : best), null);
  const note = peak && peak.count > 0
    ? `${sum} pesanan dalam ${range} hari · puncak ${peak.label} (${peak.count})`
    : `${sum} pesanan dalam ${range} hari terakhir`;

  const distRows = stats ? [
    { key: 'ontheway', label: 'Melaju', color: 'var(--green)' },
    { key: 'allocated', label: 'Ke resto', color: 'var(--orange)' },
    { key: 'prepare', label: 'Disiapkan', color: 'var(--blue)' },
    { key: 'completed', label: 'Selesai', color: 'var(--slate)' },
    { key: 'cancelled', label: 'Batal', color: 'var(--coral)' },
    { key: 'expired', label: 'Kedaluwarsa', color: 'var(--faint)' },
  ] : [];

  return (
    <div className="mx-auto w-full max-w-[1120px] px-4 pb-10 pt-[18px] md:px-7 md:pt-7">
      <div className="mb-[18px]">
        <h1 className="m-0 text-[23px] font-extrabold tracking-[-0.6px] text-ink md:text-[26px]">Rapor</h1>
        <p className="mt-1 text-[12.5px] text-muted">Catatan pengantaran · WIB</p>
      </div>

      {!stats ? (
        <Card className="p-[22px] text-[13px] text-muted">Menunggu data dari server…</Card>
      ) : (
        <>
          <div className="list-stagger mb-4 grid min-w-0 gap-4 md:grid-cols-[1.1fr_1fr]">
            <Card className="min-w-0 p-[22px] md:px-6">
              <div className="flex items-center gap-1.5 text-[11.5px] font-semibold text-muted">
                <span className="size-1.5 rounded-full bg-green" />
                Hari ini
              </div>
              <div className="mt-1 text-xs text-faint">{fmtWibFullDate(stats.today)}</div>
              <div className="mt-2 text-[52px] font-extrabold leading-none tracking-[-2.5px] text-ink md:text-[64px]">{stats.today_count ?? 0}</div>
              <div className="mt-1.5 text-[12.5px] text-muted">
                {(stats.active ?? 0) > 0 ? `${stats.active} pengantaran lagi jalan` : 'Belum ada yang jalan saat ini'}
              </div>
            </Card>
            <Card className="flex min-w-0 flex-col justify-center px-[22px] py-3">
              <SummaryRow label="Sedang aktif" value={String(stats.active ?? 0)} />
              <SummaryRow label="Total pesanan" value={String(stats.total ?? 0)} />
              <SummaryRow label="Selesai" value={String(stats.completed ?? 0)} />
              <SummaryRow label="Batal" value={String(stats.cancelled ?? 0)} />
              <SummaryRow label="Estimasi nilai" value={rupiah(stats.value)} />
              <SummaryRow label="Rata-rata tempuh" value={stats.avg_eta_seconds ? fmtEta(stats.avg_eta_seconds) : '—'} last />
            </Card>
          </div>

          <div className="list-stagger grid min-w-0 items-start gap-4 md:grid-cols-[1.5fr_1fr]">
            <Card className="min-w-0 overflow-hidden px-5 pb-4 pt-[18px]">
              <div className="mb-2.5 flex items-start justify-between gap-3">
                <div className="min-w-0">
                  <h3 className="m-0 text-[15px] font-bold text-ink">Pesanan per hari</h3>
                  <p className="mt-0.5 text-xs text-muted">{note}</p>
                </div>
                <div className="flex shrink-0 gap-0.5 rounded-[9px] bg-surface2 p-[3px]">
                  {[7, 30, 90].map((r) => (
                    <button
                      key={r}
                      type="button"
                      onClick={() => setRange(r)}
                      className={cn(
                        'h-7 rounded-[7px] px-2.5 font-mono text-[10.5px] font-semibold transition-colors',
                        range === r ? 'bg-surface text-ink shadow-card' : 'text-muted hover:text-ink'
                      )}
                    >
                      {r}H
                    </button>
                  ))}
                </div>
              </div>
              <div className="relative h-[260px]">
                <canvas ref={canvasRef} />
              </div>
            </Card>

            <div className="flex min-w-0 flex-col gap-4">
              <Card className="min-w-0 px-[18px] py-4">
                <div className="mb-1.5"><h3 className="m-0 text-[15px] font-bold text-ink">Paling sering dipesan</h3></div>
                {(stats.top_merchants || []).length === 0 ? (
                  <p className="text-[12.5px] text-muted">Belum ada data merchant.</p>
                ) : (
                  <ol className="m-0 min-w-0 list-none p-0">
                    {stats.top_merchants.slice(0, 5).map((m, i) => (
                      <li key={`${m.name}-${i}`} className="flex min-w-0 items-center gap-2.5 border-b border-bordersoft py-[7px] text-[12.5px] last:border-b-0">
                        <span className="w-[18px] font-mono text-[10px] text-faint">{String(i + 1).padStart(2, '0')}</span>
                        <span className="min-w-0 flex-1 truncate text-slate" title={m.name}>{m.name}</span>
                        <span className="font-mono text-[11px] font-semibold text-ink">{m.count}×</span>
                      </li>
                    ))}
                  </ol>
                )}
              </Card>

              <Card className="min-w-0 px-[18px] py-4">
                <div className="mb-3"><h3 className="m-0 text-[15px] font-bold text-ink">Distribusi status</h3></div>
                <div className="mb-3 flex h-2.5 overflow-hidden rounded-full bg-surface2">
                  {distRows.filter((r) => (stats.status_breakdown?.[r.key] || 0) > 0).map((r) => (
                    <i
                      key={r.key}
                      className="block h-full"
                      style={{ width: `${((stats.status_breakdown?.[r.key] || 0) / Math.max(1, stats.total || 0)) * 100}%`, background: r.color }}
                      title={`${r.label} ${stats.status_breakdown?.[r.key] || 0}`}
                    />
                  ))}
                </div>
                <ul className="m-0 grid list-none grid-cols-2 gap-x-3.5 gap-y-1.5 p-0">
                  {distRows.map((r) => (
                    <li key={r.key} className="flex items-center gap-1.5 text-[11.5px] text-muted">
                      <span className="size-2 shrink-0 rounded-full" style={{ background: r.color }} />
                      <span className="flex-1 truncate">{r.label}</span>
                      <b className="font-mono text-[11px] font-semibold text-ink">{stats.status_breakdown?.[r.key] || 0}</b>
                    </li>
                  ))}
                </ul>
              </Card>
            </div>
          </div>
        </>
      )}
    </div>
  );
}
