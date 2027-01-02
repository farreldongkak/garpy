import * as React from 'react';
import { Slot } from '@radix-ui/react-slot';
import { cva } from 'class-variance-authority';
import { cn } from '../../lib/utils';

const buttonVariants = cva(
  'inline-flex items-center justify-center gap-1.5 whitespace-nowrap font-bold transition-colors disabled:pointer-events-none disabled:opacity-45 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-green [&_svg]:shrink-0',
  {
    variants: {
      variant: {
        default: 'border border-green bg-green text-green-on shadow-[0_8px_20px_-8px_rgba(0,177,79,.55)] hover:border-green-dark hover:bg-green-dark',
        outline: 'border border-border bg-surface text-ink hover:bg-surface2',
        secondary: 'border border-border bg-surface text-ink hover:bg-surface2',
        ghost: 'border border-transparent bg-transparent text-muted hover:bg-surface2 hover:text-ink',
        destructive: 'border border-coral bg-coral text-white hover:brightness-95',
      },
      size: {
        default: 'h-12 rounded-xl px-4 text-sm',
        sm: 'h-9 rounded-[10px] px-3 text-[12.5px]',
        lg: 'h-[50px] rounded-xl px-5 text-[14.5px]',
        icon: 'h-12 w-12 rounded-xl px-0',
        iconSm: 'h-9 w-9 rounded-[10px] px-0',
        iconRound: 'h-10 w-10 rounded-full border-border bg-surface px-0 shadow-pop hover:bg-surface2',
        iconRoundSm: 'h-9 w-9 rounded-full border-border bg-surface px-0 shadow-pop hover:bg-surface2',
      },
    },
    defaultVariants: { variant: 'default', size: 'default' },
  }
);

const Button = React.forwardRef(({ className, variant, size, asChild = false, ...props }, ref) => {
  const Comp = asChild ? Slot : 'button';
  return <Comp ref={ref} className={cn(buttonVariants({ variant, size }), className)} {...props} />;
});
Button.displayName = 'Button';

export { Button, buttonVariants };
