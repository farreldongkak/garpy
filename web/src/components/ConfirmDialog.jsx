import { Button } from './ui/button';
import { Dialog, DialogContent, DialogTitle, DialogDescription } from './ui/dialog';

export function ConfirmDialog({ store }) {
  const { confirm, setConfirm, confirmDelete } = store;
  if (!confirm) return null;
  return (
    <Dialog open onOpenChange={(open) => { if (!open) setConfirm(null); }}>
      <DialogContent side="center" hideClose>
        <DialogTitle className="text-[17px] leading-snug">{confirm.title}</DialogTitle>
        <DialogDescription>{confirm.body}</DialogDescription>
        <div className="mt-[18px] flex justify-end gap-2">
          <Button variant="outline" size="sm" onClick={() => setConfirm(null)}>Batal</Button>
          <Button variant="destructive" size="sm" onClick={confirmDelete}>{confirm.okLabel}</Button>
        </div>
      </DialogContent>
    </Dialog>
  );
}
