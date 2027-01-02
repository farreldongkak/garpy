import { useEffect, useMemo, useState } from 'react';
import { TooltipProvider } from './components/ui/tooltip';
import { Sidebar } from './components/Sidebar';
import { BottomNav } from './components/BottomNav';
import { MapPage } from './components/MapPage';
import { OrdersPage } from './components/OrdersPage';
import { AnalyticsPage } from './components/AnalyticsPage';
import { AddPage } from './components/AddPage';
import { DetailSheet } from './components/DetailSheet';
import { ConfirmDialog } from './components/ConfirmDialog';
import { Toasts } from './components/Toasts';
import { useGarp } from './lib/useGarp';
import { activeOrders } from './lib/format';

export default function App() {
  const store = useGarp();
  const [tick, setTick] = useState(0);

  useEffect(() => {
    const t = setInterval(() => setTick((v) => v + 1), 1000);
    return () => clearInterval(t);
  }, []);

  const activeCount = useMemo(() => activeOrders(store.orders).length, [store.orders]);
  const { page } = store;

  return (
    <TooltipProvider delayDuration={120}>
      <div className="flex h-full overflow-hidden bg-bg">
        <Sidebar store={store} />
        <div className="relative flex h-full min-w-0 flex-1 flex-col">
          <main className="relative min-h-0 flex-1 overflow-hidden">
            <MapPage store={store} tick={tick} />
            {page !== 'map' && (
              <div className="absolute inset-0 z-40 overflow-y-auto bg-bg">
                {page === 'orders' && <OrdersPage store={store} />}
                {page === 'analytics' && <AnalyticsPage store={store} />}
                {page === 'add' && <AddPage store={store} />}
              </div>
            )}
          </main>
          {page !== 'map' && <BottomNav store={store} activeCount={activeCount} />}
        </div>
        <DetailSheet store={store} />
        <ConfirmDialog store={store} />
        <Toasts toast={store.toast} clearToast={store.clearToast} />
      </div>
    </TooltipProvider>
  );
}
