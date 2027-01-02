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
  return (
    <nav
      className="flex h-[68px] shrink-0 items-center border-t border-border bg-surface px-2 pb-[env(safe-area-inset-bottom)] md:hidden"
      aria-label="Navigasi mobile"
    >
      {NAV.map(({ id, label, icon: Icon }) => {
        const active = page === id;
        return (
          <button
            key={id}
            type="button"
            onClick={() => setPage(id)}
            className={cn(
              'relative flex h-[64px] flex-1 flex-col items-center justify-center gap-1 rounded-xl text-[10.5px] font-medium text-faint',
              active && 'font-bold text-green-dark'
            )}
          >
            <span className="relative">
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
    </nav>
  );
}
