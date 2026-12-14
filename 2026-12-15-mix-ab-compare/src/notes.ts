// 聴き比べメモの書き出し(Pro)
export interface NoteTrack {
  label: string;
  name: string;
  integrated: number;
  peak: number;
  gain: number;
  offsetMs: number;
  note: string;
}

const fmt = (v: number, unit: string) => (Number.isFinite(v) ? `${v.toFixed(1)} ${unit}` : `— ${unit}`);

export function formatNotes(tracks: NoteTrack[], blind: string | null, date = new Date()): string {
  const d = `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`;
  const lines = [`# 聴き比べメモ(${d})`, ''];
  for (const t of tracks) {
    lines.push(`## ${t.label}: ${t.name}`);
    lines.push(`- ラウドネス: ${fmt(t.integrated, 'LUFS')} / ピーク: ${fmt(t.peak, 'dBFS')}`);
    lines.push(`- 聴き比べ時のゲイン: ${t.gain >= 0 ? '+' : ''}${t.gain.toFixed(1)} dB / 頭のずれ: ${t.offsetMs} ms`);
    if (t.note.trim()) lines.push(`- メモ: ${t.note.trim().replace(/\n+/g, ' / ')}`);
    lines.push('');
  }
  if (blind) lines.push('## ブラインドテスト', blind, '');
  lines.push('Kurabe(https://kurabe.pages.dev/)で作成');
  return lines.join('\n');
}
