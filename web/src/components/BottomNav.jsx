import { Map, List, BarChart3, Plus } from 'lucide-react';
import { cn } from '../lib/utils';

const NAV = [
  { id: 'map', label: 'Peta', icon: Map },
  { id: 'orders', label: 'Pesanan', icon: List },
  { id: 'analytics', label: 'Rapor', icon: BarChart3 },
  { id: 'add', label: 'Tempel', icon: Plus },
];

export function BottomNav({ store, activeCount }) {
  const { page, setPage } = store;
  const activeIndex = Math.max(0, NAV.findIndex((n) => n.id === page));

  return (
    <nav
      className="h-[68px] shrink-0 border-t border-border bg-surface px-2 pb-[env(safe-area-inset-bottom)] md:hidden"
      aria-label="Navigasi mobile"
    >
      <div className="relative flex h-full items-center">
        <span aria-hidden="true" className="pointer-events-none absolute inset-x-0 inset-y-[6px]">
          <span
            className="absolute inset-y-0 left-0 w-1/4 rounded-2xl bg-green-tint transition-transform duration-300 ease-[cubic-bezier(.32,.72,0,1)]"
            style={{ transform: `translateX(${activeIndex * 100}%)` }}
          />
        </span>
        {NAV.map(({ id, label, icon: Icon }) => {
          const active = page === id;
          return (
            <button
              key={id}
              type="button"
              onClick={() => setPage(id)}
              aria-current={active ? 'page' : undefined}
              className={cn(
                'relative z-10 flex h-full flex-1 flex-col items-center justify-center gap-1 rounded-xl text-[10.5px] transition-colors duration-200',
                active ? 'font-bold text-green-dark' : 'font-medium text-faint hover:text-muted'
              )}
            >
              <span className={cn('relative transition-transform duration-200', active && 'scale-110')}>
                <Icon className="size-[21px]" />
                {id === 'map' && activeCount > 0 && (
                  <span className="absolute -right-3 -top-1.5 grid h-4 min-w-[16px] place-items-center rounded-full bg-green px-1 font-mono text-[9px] font-bold text-green-on">
                    {activeCount}
                  </span>
                )}
              </span>
              <span>{label}</span>
            </button>
          );
        })}
      </div>
    </nav>
  );
}
