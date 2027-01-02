import * as React from 'react';
import { cva } from 'class-variance-authority';
import { cn } from '../../lib/utils';
import { STATUS_LABEL } from '../../lib/format';

const badgeVariants = cva(
  'inline-flex items-center gap-1.5 whitespace-nowrap rounded-full px-2.5 py-1 text-[11.5px] font-semibold leading-none',
  {
    variants: {
      variant: {
        default: 'bg-surface2 text-slate',
        green: 'bg-green-tint text-green-dark',
        orange: 'bg-orange-tint text-orange-ink',
        blue: 'bg-blue-tint text-blue',
        coral: 'bg-coral-tint text-coral-ink',
      },
    },
    defaultVariants: { variant: 'default' },
  }
);

function Badge({ className, variant, ...props }) {
  return <span className={cn(badgeVariants({ variant }), className)} {...props} />;
}

const STATUS_VARIANT = {
  ontheway: 'green',
  allocated: 'orange',
  prepare: 'blue',
  cancelled: 'coral',
  expired: 'coral',
};

function StatusPill({ status, children, className }) {
  return (
    <Badge variant={STATUS_VARIANT[status] || 'default'} className={className}>
      <span className="size-1.5 rounded-full bg-current opacity-85" />
      {children ?? STATUS_LABEL[status] ?? status}
    </Badge>
  );
}

export { Badge, StatusPill, badgeVariants };
