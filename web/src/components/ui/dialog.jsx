import * as React from 'react';
import * as DialogPrimitive from '@radix-ui/react-dialog';
import { X } from 'lucide-react';
import { cn } from '../../lib/utils';
import { Button } from './button';

const Dialog = DialogPrimitive.Root;
const DialogTrigger = DialogPrimitive.Trigger;
const DialogClose = DialogPrimitive.Close;

const DialogOverlay = React.forwardRef(({ className, ...props }, ref) => (
  <DialogPrimitive.Overlay
    ref={ref}
    className={cn('fixed inset-0 z-[80] bg-[rgba(16,24,40,.42)] data-[state=open]:animate-fade-in data-[state=closed]:animate-fade-out', className)}
    {...props}
  />
));
DialogOverlay.displayName = DialogPrimitive.Overlay.displayName;

const sideClasses = {
  center: 'left-1/2 top-1/2 w-[min(360px,calc(100vw-32px))] -translate-x-1/2 -translate-y-1/2 rounded-[20px] border p-5 shadow-sheet data-[state=open]:animate-fade-in data-[state=closed]:animate-fade-out',
  sheet:
    'inset-x-0 bottom-0 flex max-h-[88vh] flex-col overflow-hidden rounded-t-[22px] border-t shadow-sheet data-[state=open]:animate-sheet-in-bottom data-[state=closed]:animate-sheet-out-bottom md:inset-x-auto md:inset-y-0 md:right-0 md:max-h-none md:w-[440px] md:rounded-none md:border-l md:border-t-0 md:data-[state=open]:animate-sheet-in-right md:data-[state=closed]:animate-sheet-out-right',
};

const DialogContent = React.forwardRef(({ className, children, side = 'center', hideClose = false, ...props }, ref) => (
  <DialogPrimitive.Portal>
    <DialogOverlay />
    <DialogPrimitive.Content
      ref={ref}
      className={cn('fixed z-[81] border-border bg-surface text-ink focus:outline-none', sideClasses[side], className)}
      {...props}
    >
      {children}
      {!hideClose && side === 'center' && (
        <DialogPrimitive.Close asChild>
          <Button variant="ghost" size="iconSm" className="absolute right-3 top-3" aria-label="Tutup">
            <X className="size-4" />
          </Button>
        </DialogPrimitive.Close>
      )}
    </DialogPrimitive.Content>
  </DialogPrimitive.Portal>
));
DialogContent.displayName = DialogPrimitive.Content.displayName;

const DialogTitle = React.forwardRef(({ className, ...props }, ref) => (
  <DialogPrimitive.Title ref={ref} className={cn('text-base font-extrabold tracking-tight text-ink', className)} {...props} />
));
DialogTitle.displayName = DialogPrimitive.Title.displayName;

const DialogDescription = React.forwardRef(({ className, ...props }, ref) => (
  <DialogPrimitive.Description ref={ref} className={cn('mt-1.5 text-[13px] leading-relaxed text-muted', className)} {...props} />
));
DialogDescription.displayName = DialogPrimitive.Description.displayName;

export { Dialog, DialogTrigger, DialogClose, DialogOverlay, DialogContent, DialogTitle, DialogDescription };
