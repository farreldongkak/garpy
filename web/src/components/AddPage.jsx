import { useState } from 'react';
import { Plus } from 'lucide-react';
import { Button } from './ui/button';
import { Card } from './ui/card';
import { Textarea } from './ui/input';
import { detectGrabUrls } from '../lib/format';

export function AddPage({ store }) {
  const { addBusy, addFeedback, setAddFeedback, addOrderFromText, showToast } = store;
  const [draft, setDraft] = useState('');
  const urls = detectGrabUrls(draft);

  const onChange = (value) => {
    setDraft(value);
    if (addFeedback) setAddFeedback(null);
  };

  return (
    <div className="mx-auto flex w-full max-w-[1120px] justify-center px-4 pb-10 pt-[18px] md:px-7 md:pt-7">
      <Card className="mt-0 w-full max-w-[560px] rounded-3xl p-[22px] md:mt-[4vh] md:p-7">
        <h1 className="m-0 text-2xl font-extrabold tracking-[-0.5px] text-ink">Tempel link Grab</h1>
        <p className="mt-1.5 text-[13px] leading-relaxed text-muted">
          Satu atau beberapa link sekaligus — tempel share text dari Grab juga bisa.
        </p>

        <form
          className="mt-4"
          onSubmit={(e) => {
            e.preventDefault();
            addOrderFromText(draft);
          }}
        >
          <Textarea
            rows={4}
            value={draft}
            onChange={(e) => onChange(e.target.value)}
            aria-label="Teks atau tautan Grab"
            placeholder="Contoh: Lacak pesanan saya dari Dunia Sop Soetomo. https://app.grab.com/s/..."
          />

          {urls.length > 0 && (
            <div className="mt-2.5 flex flex-wrap gap-1.5">
              {urls.map((u) => (
                <span key={u} className="max-w-full truncate rounded-full bg-green-tint px-2 py-1 font-mono text-[10.5px] font-semibold text-green-dark">
                  ✓ {u.replace(/^https:\/\//, '')}
                </span>
              ))}
            </div>
          )}

          <div className="mt-4 flex flex-wrap gap-2">
            <Button type="submit" size="lg" className="min-w-[140px] flex-1" disabled={!draft.trim() || addBusy}>
              <Plus className="size-4" />
              <span>{addBusy ? 'Menghubungkan ke Grab…' : 'Pantau'}</span>
            </Button>
            <Button
              type="button"
              variant="outline"
              size="lg"
              onClick={async () => {
                try {
                  const text = await navigator.clipboard.readText();
                  if (text) onChange(text);
                } catch {
                  showToast('Izinkan akses clipboard atau tempel manual', true);
                }
              }}
            >
              Tempel clipboard
            </Button>
          </div>

          {addFeedback && (
            <p className={`mt-3 rounded-xl px-3 py-2.5 text-[12.5px] leading-snug ${addFeedback.error ? 'bg-coral-tint text-coral-ink' : 'bg-green-tint text-green-dark'}`} role="status">
              {addFeedback.text}
            </p>
          )}

          <button
            type="button"
            className="mt-3.5 text-xs text-muted underline transition-colors hover:text-ink"
            onClick={() => onChange('Lacak pesanan saya dari Warung Soto Ambyar. https://app.grab.com/s/6fErEvQn')}
          >
            Isi contoh link dummy
          </button>
        </form>
      </Card>
    </div>
  );
}
