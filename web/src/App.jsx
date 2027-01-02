import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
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

const PAGE_ANIM_FALLBACK_MS = 600;

function usePageLayers(page) {
  const [layers, setLayers] = useState(() => (
    page === 'map' ? [] : [{ id: 0, page, exiting: false, exitMode: 'behind' }]
  ));
  const prevRef = useRef(page);
  const seqRef = useRef(1);

  useEffect(() => {
    if (prevRef.current === page) return;
    prevRef.current = page;
    const id = seqRef.current++;
    const exitMode = page === 'map' ? 'fade' : 'behind';
    setLayers((cur) => [
      ...cur.filter((l) => !l.exiting).map((l) => ({ ...l, exiting: true, exitMode })),
      ...(page === 'map' ? [] : [{ id, page, exiting: false, exitMode }]),
    ]);
    const timer = setTimeout(() => {
      setLayers((cur) => cur.filter((l) => !l.exiting));
    }, PAGE_ANIM_FALLBACK_MS);
    return () => clearTimeout(timer);
  }, [page]);

  const removeLayer = useCallback((id) => {
    setLayers((cur) => cur.filter((l) => l.id !== id));
  }, []);

  return { layers, removeLayer };
}

export default function App() {
  const store = useGarp();
  const [tick, setTick] = useState(0);

  useEffect(() => {
    const t = setInterval(() => setTick((v) => v + 1), 1000);
    return () => clearInterval(t);
  }, []);

  const activeCount = useMemo(() => activeOrders(store.orders).length, [store.orders]);
  const { page } = store;
  const { layers, removeLayer } = usePageLayers(page);

  return (
    <TooltipProvider delayDuration={120}>
      <div className="flex h-full w-full overflow-hidden bg-bg">
        <Sidebar store={store} />
        <div className="relative flex h-full min-w-0 flex-1 flex-col">
          <main className="relative min-h-0 min-w-0 flex-1 overflow-hidden">
            <MapPage store={store} tick={tick} />
            {layers.map((layer) => (
              <div
                key={layer.id}
                aria-hidden={layer.exiting || undefined}
                onAnimationEnd={(e) => {
                  if (layer.exiting && e.target === e.currentTarget) removeLayer(layer.id);
                }}
                className={[
                  'garp-page absolute inset-0 z-40 overflow-x-hidden overflow-y-auto bg-bg',
                  layer.exiting
                    ? `${layer.exitMode === 'fade' ? 'page-exit' : 'page-exit-behind'} pointer-events-none`
                    : 'page-enter',
                ].join(' ')}
              >
                {layer.page === 'orders' && <OrdersPage store={store} />}
                {layer.page === 'analytics' && <AnalyticsPage store={store} />}
                {layer.page === 'add' && <AddPage store={store} />}
              </div>
            ))}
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
