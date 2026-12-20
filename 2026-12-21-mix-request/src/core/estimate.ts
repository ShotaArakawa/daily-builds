// 見積もりの計算(DOM に依存しない)。
// 相場は「個人で受けている MIX 師」の価格帯を3段階(駆け出し/中堅/人気・プロ)にざっくり分けた目安。
// 実際の料金は MIX 師ごとに違うので、画面と依頼書には必ず「目安」と表示する。

export type Pitch = 'none' | 'light' | 'full';
export type Inst = '2mix' | 'stems';
export type Deadline = 'normal' | 'rush' | 'express';

export interface Job {
  lengthSec: number;
  mainTracks: number; // メインボーカルの本数(デュエットなら2)
  harmonyTracks: number; // ハモり・コーラスの本数
  pitch: Pitch;
  timing: boolean;
  inst: Inst;
  short: boolean; // 動画用ショート版(TikTok / Shorts)の書き出し
  deadline: Deadline;
}

/** 料金表。MIX 師が自分の料金を入れるときもこの形 */
export interface PriceTable {
  base: number; // メイン1本・5分以内・2mix オケ
  extraMain: number; // メインを1本増やすごと
  harmony: number; // ハモり・コーラス1本ごと
  pitchLight: number; // ピッチ補正(軽め)メイン1本あたり
  pitchFull: number; // ピッチ補正(しっかり)メイン1本あたり
  timing: number; // タイミング補正 メイン1本あたり
  stems: number; // パラデータのオケもミックス
  short: number; // ショート版
  lengthPct: number; // 5分を超えた1分ごとの割増(%)
  rushPct: number; // 急ぎ(1週間以内)の割増(%)
  expressPct: number; // 特急(3日以内)の割増(%)
}

export const TIER_LABELS = ['駆け出し', '中堅', '人気・プロ'] as const;

export const MARKET: readonly PriceTable[] = [
  { base: 3000, extraMain: 1500, harmony: 500, pitchLight: 1000, pitchFull: 2500, timing: 1000, stems: 3000, short: 1000, lengthPct: 10, rushPct: 30, expressPct: 50 },
  { base: 8000, extraMain: 3000, harmony: 1000, pitchLight: 2000, pitchFull: 5000, timing: 2000, stems: 8000, short: 2000, lengthPct: 10, rushPct: 30, expressPct: 50 },
  { base: 20000, extraMain: 6000, harmony: 2000, pitchLight: 4000, pitchFull: 10000, timing: 4000, stems: 15000, short: 3000, lengthPct: 10, rushPct: 30, expressPct: 50 },
];

export const BASE_LIMIT_SEC = 5 * 60;

export interface Line {
  label: string;
  amount: number;
}

export interface Estimate {
  lines: Line[];
  total: number;
}

const clampInt = (v: number, lo: number, hi: number) => Math.min(hi, Math.max(lo, Math.round(Number.isFinite(v) ? v : lo)));
const r100 = (v: number) => Math.round(v / 100) * 100;

/** 5分を超えた分の「始まった1分」の数。5:00 ちょうどは0、5:01 は1 */
export function extraMinutes(lengthSec: number): number {
  if (!(lengthSec > BASE_LIMIT_SEC)) return 0;
  return Math.ceil((lengthSec - BASE_LIMIT_SEC) / 60);
}

/** ハモりの補正はメインの半分の手間として数える */
function vocalUnits(job: Job): number {
  return clampInt(job.mainTracks, 1, 8) + clampInt(job.harmonyTracks, 0, 40) * 0.5;
}

export function estimate(job: Job, t: PriceTable): Estimate {
  const main = clampInt(job.mainTracks, 1, 8);
  const harm = clampInt(job.harmonyTracks, 0, 40);
  const lines: Line[] = [{ label: '基本料金(メイン1本・5分以内)', amount: t.base }];
  if (main > 1) lines.push({ label: `メインボーカル追加 ×${main - 1}`, amount: t.extraMain * (main - 1) });
  if (harm > 0) lines.push({ label: `ハモり・コーラス ×${harm}`, amount: t.harmony * harm });
  if (job.pitch !== 'none') {
    const unit = job.pitch === 'light' ? t.pitchLight : t.pitchFull;
    lines.push({ label: `ピッチ補正(${job.pitch === 'light' ? '軽め' : 'しっかり'})`, amount: r100(unit * vocalUnits(job)) });
  }
  if (job.timing) lines.push({ label: 'タイミング補正', amount: r100(t.timing * vocalUnits(job)) });
  if (job.inst === 'stems') lines.push({ label: 'オケもミックス(パラデータ)', amount: t.stems });
  if (job.short) lines.push({ label: 'ショート版の書き出し', amount: t.short });

  let subtotal = lines.reduce((s, l) => s + l.amount, 0);
  const em = extraMinutes(job.lengthSec);
  if (em > 0 && t.lengthPct > 0) {
    const a = r100((subtotal * t.lengthPct * em) / 100);
    lines.push({ label: `尺の割増(5分超 +${em}分)`, amount: a });
    subtotal += a;
  }
  const pct = job.deadline === 'rush' ? t.rushPct : job.deadline === 'express' ? t.expressPct : 0;
  if (pct > 0) {
    const a = r100((subtotal * pct) / 100);
    lines.push({ label: `${job.deadline === 'rush' ? '急ぎ(1週間以内)' : '特急(3日以内)'} +${pct}%`, amount: a });
    subtotal += a;
  }
  return { lines, total: Math.ceil(subtotal / 500) * 500 };
}

export function marketRange(job: Job): Estimate[] {
  return MARKET.map((t) => estimate(job, t));
}

export const yen = (n: number) => `¥${Math.round(n).toLocaleString('ja-JP')}`;

/** "3:45" / "3分45秒" / "225" → 秒。読めなければ NaN */
export function parseDuration(raw: string): number {
  const s = raw.trim().replace(/[:：]/g, ':').replace(/[０-９]/g, (c) => String.fromCharCode(c.charCodeAt(0) - 0xfee0));
  let m = /^(\d{1,2}):(\d{1,2})$/.exec(s);
  if (m && Number(m[2]) < 60) return Number(m[1]) * 60 + Number(m[2]);
  m = /^(\d{1,2})分(?:(\d{1,2})秒?)?$/.exec(s);
  if (m && Number(m[2] ?? 0) < 60) return Number(m[1]) * 60 + Number(m[2] ?? 0);
  if (/^\d{1,4}$/.test(s)) return Number(s);
  return NaN;
}

export const formatDuration = (sec: number) =>
  Number.isFinite(sec) && sec > 0 ? `${Math.floor(sec / 60)}:${String(Math.round(sec % 60)).padStart(2, '0')}` : '';
