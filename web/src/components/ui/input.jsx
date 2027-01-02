import * as React from 'react';
import { cn } from '../../lib/utils';

const inputClass =
  'w-full rounded-xl border border-border bg-surface2 px-3.5 py-2.5 text-[13px] text-ink placeholder:text-faint transition-colors focus-visible:border-green focus-visible:bg-surface focus-visible:shadow-[0_0_0_3px_rgba(0,177,79,.15)] focus-visible:outline-none disabled:opacity-50';

const Input = React.forwardRef(({ className, ...props }, ref) => (
  <input ref={ref} className={cn(inputClass, 'h-11 py-0', className)} {...props} />
));
Input.displayName = 'Input';

const Textarea = React.forwardRef(({ className, ...props }, ref) => (
  <textarea ref={ref} className={cn(inputClass, 'min-h-[120px] resize-y leading-relaxed', className)} {...props} />
));
Textarea.displayName = 'Textarea';

export { Input, Textarea, inputClass };
