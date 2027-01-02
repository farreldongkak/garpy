import animate from 'tailwindcss-animate';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const root = path.dirname(fileURLToPath(import.meta.url));

export default {
  darkMode: ['selector', '[data-theme="dark"]'],
  content: [path.resolve(root, 'index.html'), path.resolve(root, 'src/**/*.{js,jsx}')],
  theme: {
    extend: {
      screens: { md: '901px' },
      colors: {
        bg: 'var(--bg)',
        surface: 'var(--surface)',
        surface2: 'var(--surface-2)',
        track: 'var(--track)',
        ink: 'var(--ink)',
        slate: 'var(--slate)',
        muted: 'var(--muted)',
        faint: 'var(--faint)',
        border: 'var(--border)',
        bordersoft: 'var(--border-soft)',
        green: { DEFAULT: 'var(--green)', dark: 'var(--green-dark)', tint: 'var(--green-tint)', on: 'var(--on-green)' },
        orange: { DEFAULT: 'var(--orange)', tint: 'var(--orange-tint)', ink: 'var(--orange-ink)' },
        coral: { DEFAULT: 'var(--coral)', tint: 'var(--coral-tint)', ink: 'var(--coral-ink)' },
        blue: { DEFAULT: 'var(--blue)', tint: 'var(--blue-tint)' },
        sunflower: 'var(--sunflower)',
      },
      fontFamily: {
        sans: ['Inter', 'system-ui', '-apple-system', 'Segoe UI', 'sans-serif'],
        mono: ['"JetBrains Mono"', 'ui-monospace', 'monospace'],
      },
      boxShadow: {
        card: '0 1px 2px rgba(16,24,40,.05)',
        pop: '0 1px 2px rgba(16,24,40,.08), 0 6px 16px rgba(16,24,40,.12)',
        sheet: '0 1px 2px rgba(16,24,40,.06), 0 20px 44px -10px rgba(16,24,40,.22)',
      },
      keyframes: {
        'fade-in': { from: { opacity: 0 }, to: { opacity: 1 } },
        'fade-out': { from: { opacity: 1 }, to: { opacity: 0 } },
        'slide-up': { from: { opacity: 0, transform: 'translateY(10px)' }, to: { opacity: 1, transform: 'translateY(0)' } },
        'sheet-in-right': { from: { transform: 'translateX(100%)' }, to: { transform: 'translateX(0)' } },
        'sheet-in-bottom': { from: { transform: 'translateY(100%)' }, to: { transform: 'translateY(0)' } },
        'sheet-out-right': { from: { transform: 'translateX(0)' }, to: { transform: 'translateX(100%)' } },
        'sheet-out-bottom': { from: { transform: 'translateY(0)' }, to: { transform: 'translateY(100%)' } },
      },
      animation: {
        'fade-in': 'fade-in .16s ease-out',
        'fade-out': 'fade-out .15s ease-in forwards',
        'slide-up': 'slide-up .18s ease-out',
        'sheet-in-right': 'sheet-in-right .24s cubic-bezier(.32,.72,0,1)',
        'sheet-in-bottom': 'sheet-in-bottom .26s cubic-bezier(.32,.72,0,1)',
        'sheet-out-right': 'sheet-out-right .2s cubic-bezier(.4,0,1,1) forwards',
        'sheet-out-bottom': 'sheet-out-bottom .2s cubic-bezier(.4,0,1,1) forwards',
      },
    },
  },
  plugins: [animate],
};
