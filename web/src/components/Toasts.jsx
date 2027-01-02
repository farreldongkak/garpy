import { useEffect } from 'react';
import { cn } from '../lib/utils';

export function Toasts({ toast, clearToast }) {
  useEffect(() => {
    if (!toast) return;
    const t = setTimeout(() => clearToast(toast.id), 3200);
    return () => clearTimeout(t);
  }, [toast, clearToast]);

  if (!toast) return null;
  return (
    <div className="pointer-events-none fixed inset-x-0 bottom-6 z-[120] flex justify-center px-5">
      <div
        className={cn(
          'animate-slide-up rounded-full px-4 py-2.5 text-[12.5px] font-semibold leading-snug shadow-sheet',
          toast.error ? 'bg-coral text-white' : 'bg-ink text-surface'
        )}
      >
        {toast.text}
      </div>
    </div>
  );
}
