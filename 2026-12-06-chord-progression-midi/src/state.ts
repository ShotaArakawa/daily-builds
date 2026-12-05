// URL(#以降)にアプリの状態を入れる。共有リンクやXに貼るとそのまま再現できる
import { parseProgression, progressionToText, type Step } from './theory';

export interface ShareState {
  key: number;
  tempo: number;
  genre: string;
  steps: Step[];
}

export function encodeState(s: ShareState): string {
  const p = progressionToText(s.steps).replace(/ /g, ',');
  return `k=${s.key}&t=${Math.round(s.tempo)}&g=${encodeURIComponent(s.genre)}&p=${encodeURIComponent(p)}`;
}

export function decodeState(hash: string): Partial<ShareState> | null {
  const q = new URLSearchParams(hash.replace(/^#/, ''));
  if (!q.has('p')) return null;
  const out: Partial<ShareState> = {};
  try {
    const steps = parseProgression((q.get('p') ?? '').replace(/,/g, ' '));
    if (steps.length === 0 || steps.length > 32) return null;
    out.steps = steps;
  } catch {
    return null;
  }
  const k = Number(q.get('k'));
  if (Number.isInteger(k) && k >= 0 && k < 12) out.key = k;
  const t = Number(q.get('t'));
  if (Number.isFinite(t) && t >= 40 && t <= 240) out.tempo = t;
  const g = q.get('g');
  if (g && /^[a-z0-9-]{1,20}$/.test(g)) out.genre = g;
  return out;
}
