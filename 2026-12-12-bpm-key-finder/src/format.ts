// 結果の文字列化(コピー・CSV・シェア)。DOM 非依存
import type { Analysis } from './dsp/analyze';
import { camelot, keyJa, keyName, keyShort } from './keys';

export interface Row {
  name: string;
  analysis: Analysis;
  /** ÷2 / ×2 で切り替えた後の表示 BPM */
  bpm: number | null;
}

export function fmtTime(sec: number): string {
  const s = Math.round(sec);
  return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`;
}

export function fmtBpm(bpm: number | null): string {
  if (bpm == null) return '—';
  return Number.isInteger(bpm) ? `${bpm}` : bpm.toFixed(1);
}

export function confidenceLabel(c: number): '高' | '中' | '低' {
  return c >= 0.5 ? '高' : c >= 0.25 ? '中' : '低';
}

export function rowText(r: Row): string {
  const k = r.analysis.key?.key;
  const key = k ? `${keyName(k)}(${keyJa(k)} / ${camelot(k)})` : '判定できず';
  return `${r.name}\tBPM ${fmtBpm(r.bpm)}\tKey ${key}`;
}

const csvCell = (v: string | number) => {
  const s = String(v);
  return /[",\n]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s;
};

export function toCsv(rows: Row[]): string {
  const head = ['ファイル名', 'BPM', 'キー', 'キー(日本語)', 'Camelot', '長さ', 'チューニング(Hz)', 'ピーク(dBFS)'];
  const lines = [head.join(',')];
  for (const r of rows) {
    const k = r.analysis.key?.key;
    lines.push(
      [
        r.name,
        fmtBpm(r.bpm),
        k ? keyShort(k) : '',
        k ? keyJa(k) : '',
        k ? camelot(k) : '',
        fmtTime(r.analysis.duration),
        r.analysis.key ? r.analysis.key.tuningHz : '',
        Number.isFinite(r.analysis.peakDb) ? r.analysis.peakDb : '',
      ]
        .map(csvCell)
        .join(','),
    );
  }
  // Excel で文字化けしないよう BOM を付ける
  return '﻿' + lines.join('\r\n') + '\r\n';
}

/** X に投稿する文(ファイル名は拡張子を外す) */
export function shareText(r: Row, url: string): string {
  const title = r.name.replace(/\.[^.]+$/, '');
  const k = r.analysis.key?.key;
  return `♪ ${title}\nBPM ${fmtBpm(r.bpm)} / Key ${k ? keyName(k) : '?'}${k ? `(${camelot(k)})` : ''}\n#KeyTempo ${url}`;
}
