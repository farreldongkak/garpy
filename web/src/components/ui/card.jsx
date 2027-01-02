import * as React from 'react';
import { cn } from '../../lib/utils';

const Card = React.forwardRef(({ className, ...props }, ref) => (
  <div ref={ref} className={cn('rounded-[20px] border border-border bg-surface shadow-card', className)} {...props} />
));
Card.displayName = 'Card';

export { Card };
