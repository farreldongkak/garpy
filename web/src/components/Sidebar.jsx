import { Map, List, BarChart3, Plus, Sun, Moon, Settings, PanelLeftClose, PanelLeftOpen } from 'lucide-react';
import { cn } from '../lib/utils';
import { Tooltip, TooltipContent, TooltipTrigger } from './ui/tooltip';

const NAV = [
  { id: 'map', label: 'Peta', icon: Map },
  { id: 'orders', label: 'Pesanan', icon: List },
  { id: 'analytics', label: 'Rapor', icon: BarChart3 },
  { id: 'add', label: 'Tempel', icon: Plus },
];

function RailButton({ collapsed, label, active, onClick, children, badge }) {
  const btn = (
    <button
      type="button"
      onClick={onClick}
      aria-label={label}
      className={cn(
        'relative flex h-9 w-full items-center gap-2.5 rounded-[10px] px-2.5 text-[13px] font-medium text-muted transition-colors hover:bg-surface2 hover:text-ink',
        active && 'bg-green-tint font-semibold text-green-dark hover:bg-green-tint hover:text-green-dark',
        collapsed && 'justify-center px-0'
      )}
    >
      {children}
      {!collapsed && <span className="truncate">{label}</span>}
      {badge != null && badge > 0 && (
        <span
          className={cn(
            'grid h-[18px] min-w-[18px] place-items-center rounded-full bg-green px-1 font-mono text-[10px] font-bold text-green-on',
            active && 'bg-green-dark',
            collapsed ? 'absolute -right-0.5 -top-1 h-4 min-w-[16px] text-[9px]' : 'ml-auto'
          )}
        >
          {badge}
        </span>
      )}
    </button>
  );
  if (!collapsed) return btn;
  return (
    <Tooltip>
      <TooltipTrigger asChild>{btn}</TooltipTrigger>
      <TooltipContent side="right">{label}</TooltipContent>
    </Tooltip>
  );
}

export function Sidebar({ store }) {
  const { page, setPage, sidebarCollapsed, toggleSidebar, theme, toggleTheme, hasAndroidBridge, openAndroidSettings, orders } = store;
  const activeCount = store.orders ? [...store.orders.values()].filter((o) => ['prepare', 'allocated', 'ontheway'].includes(o.status)).length : 0;
  const collapsed = sidebarCollapsed;

  return (
    <aside
      className={cn(
        'relative z-40 hidden shrink-0 flex-col border-r border-border bg-surface pb-3.5 pt-[18px] transition-[width,padding] duration-200 md:flex',
        collapsed ? 'w-[64px] px-2' : 'w-[196px] px-3'
      )}
    >
      <button
        type="button"
        onClick={() => setPage('map')}
        aria-label="GARP Beranda"
        className={cn('flex items-center gap-2 rounded-lg px-2 py-1 text-ink', collapsed && 'justify-center px-0')}
      >
        <span className="size-2.5 shrink-0 rounded-[3px] bg-green" aria-hidden="true" />
        {!collapsed && <span className="text-base font-extrabold tracking-[-0.4px]">GARP</span>}
        <span
          className={cn(
            'size-1.5 shrink-0 rounded-full',
            store.connection === 'connected' ? 'bg-green' : store.connection === 'offline' ? 'bg-orange' : 'bg-faint',
            !collapsed && 'ml-0.5'
          )}
          title={store.connection === 'connected' ? 'Live — tersambung' : store.connection === 'offline' ? 'Menyambung ulang…' : 'Menghubungkan…'}
        />
      </button>

      <nav className="mt-6 flex flex-col gap-0.5" aria-label="Menu">
        {NAV.map(({ id, label, icon: Icon }) => (
          <RailButton
            key={id}
            collapsed={collapsed}
            label={label}
            active={page === id}
            onClick={() => setPage(id)}
            badge={id === 'map' ? activeCount : null}
          >
            <Icon className="size-[17px] shrink-0" />
          </RailButton>
        ))}
      </nav>

      <div className="mt-auto flex flex-col gap-0.5 border-t border-border pt-2.5">
        <RailButton collapsed={collapsed} label={theme === 'dark' ? 'Tema gelap' : 'Tema terang'} onClick={toggleTheme}>
          {theme === 'dark' ? <Moon className="size-[17px] shrink-0" /> : <Sun className="size-[17px] shrink-0" />}
        </RailButton>
        {hasAndroidBridge && (
          <RailButton collapsed={collapsed} label="Server" onClick={openAndroidSettings}>
            <Settings className="size-[17px] shrink-0" />
          </RailButton>
        )}
      </div>

      <button
        type="button"
        onClick={toggleSidebar}
        aria-label={collapsed ? 'Lebarkan sidebar' : 'Ciutkan sidebar'}
        title={collapsed ? 'Lebarkan sidebar' : 'Ciutkan sidebar'}
        className="absolute -right-3 top-[22px] z-50 grid size-6 place-items-center rounded-full border border-border bg-surface text-muted shadow-pop transition-colors hover:text-ink"
      >
        {collapsed ? <PanelLeftOpen className="size-3.5" /> : <PanelLeftClose className="size-3.5" />}
      </button>
    </aside>
  );
}
