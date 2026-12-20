// 依頼書の中身(フォームの状態)と、DM・メールにそのまま貼れるテキストを作る
import { estimate, formatDuration, marketRange, TIER_LABELS, yen, type Job, type PriceTable } from './estimate';

export interface RequestForm extends Job {
  title: string;
  original: string; // 原曲(アーティスト名など)
  originalUrl: string;
  refUrl: string; // 参考にしたい MIX
  bpm: string;
  key: string;
  dueDate: string; // 希望納期(YYYY-MM-DD)
  format: 'wav48' | 'wav44' | 'mp3';
  notes: string;
  singer: string;
  contact: string;
  materials: string[]; // 済んでいる素材チェックの id
}

/** MIX 師が配る依頼フォームの設定(Pro だと料金表・ロゴが使える) */
export interface Mixer {
  name: string;
  contact: string;
  message: string;
  logo: string; // 画像 URL(https のみ)
  table: PriceTable | null; // null なら相場で表示
  pro: boolean;
}

export const MATERIALS = [
  { id: 'dry', label: 'ボーカルはエフェクトなし(ドライ)の WAV' },
  { id: 'head', label: '全トラックの頭(0小節目)をそろえて書き出した' },
  { id: 'peak', label: '音割れなし(ピークは -6dB 前後に余裕あり)' },
  { id: 'name', label: 'ファイル名に「メイン」「ハモ上」などパート名を付けた' },
  { id: 'take', label: '使うテイクを決めた(候補が複数なら番号付き)' },
  { id: 'inst', label: 'オケ(インスト)の音源と使用許可を確認した' },
  { id: 'lyrics', label: '歌詞(ハモりの入る箇所の印付き)を用意した' },
] as const;

export const FORMAT_LABELS: Record<RequestForm['format'], string> = {
  wav48: 'WAV 48kHz / 24bit(動画向け)',
  wav44: 'WAV 44.1kHz / 24bit(配信向け)',
  mp3: 'MP3 320kbps',
};

const PITCH_LABELS = { none: 'なし', light: '軽め(目立つ所だけ)', full: 'しっかり(全体)' } as const;
const DEADLINE_LABELS = { normal: '通常(2〜3週間)', rush: '急ぎ(1週間以内)', express: '特急(3日以内)' } as const;

export function defaultForm(): RequestForm {
  return {
    title: '',
    original: '',
    originalUrl: '',
    refUrl: '',
    bpm: '',
    key: '',
    lengthSec: 240,
    mainTracks: 1,
    harmonyTracks: 2,
    pitch: 'light',
    timing: false,
    inst: '2mix',
    short: false,
    deadline: 'normal',
    dueDate: '',
    format: 'wav48',
    notes: '',
    singer: '',
    contact: '',
    materials: [],
  };
}

/** 依頼書テキスト。mixer があればその人あての文面・料金表で見積もる */
export function buildRequestText(f: RequestForm, mixer?: Mixer | null): string {
  const L: string[] = [];
  const to = mixer?.name ? `${mixer.name} 様` : 'MIX 師さま';
  L.push(`【MIX 依頼書】${f.title || '(曲名未入力)'}`);
  L.push('');
  L.push(`${to}`);
  L.push(`はじめまして、${f.singer || '(お名前)'}と申します。歌ってみたの MIX をお願いしたく、ご連絡しました。`);
  L.push('');
  L.push('■ 曲');
  L.push(`・曲名: ${f.title || '—'}${f.original ? `(原曲: ${f.original})` : ''}`);
  if (f.originalUrl) L.push(`・原曲 URL: ${f.originalUrl}`);
  L.push(`・尺: ${formatDuration(f.lengthSec) || '—'}  BPM: ${f.bpm || '—'}  キー: ${f.key || '—'}`);
  L.push('');
  L.push('■ 内容');
  L.push(`・メインボーカル: ${f.mainTracks}本 / ハモり・コーラス: ${f.harmonyTracks}本`);
  L.push(`・ピッチ補正: ${PITCH_LABELS[f.pitch]} / タイミング補正: ${f.timing ? 'あり' : 'なし'}`);
  L.push(`・オケ: ${f.inst === 'stems' ? 'パラデータ(オケのミックスもお願いします)' : '2mix(1本のオケ)'}`);
  L.push(`・ショート版: ${f.short ? '必要(TikTok / Shorts 用)' : '不要'}`);
  L.push(`・書き出し形式: ${FORMAT_LABELS[f.format]}`);
  L.push(`・納期: ${DEADLINE_LABELS[f.deadline]}${f.dueDate ? ` 希望日 ${f.dueDate.replace(/-/g, '/')}` : ''}`);
  if (f.refUrl) L.push(`・参考にしたい MIX: ${f.refUrl}`);
  if (f.notes.trim()) {
    L.push('');
    L.push('■ ご要望');
    for (const line of f.notes.trim().split(/\r?\n/)) L.push(`・${line.replace(/^[・\-*]\s*/, '')}`);
  }
  L.push('');
  L.push('■ 素材');
  for (const m of MATERIALS) L.push(`${f.materials.includes(m.id) ? '☑' : '☐'} ${m.label}`);
  L.push('');
  if (mixer?.table) {
    L.push(`■ 見積もり(${mixer.name || 'MIX 師'}さんの料金表で計算): ${yen(estimate(f, mixer.table).total)}`);
  } else {
    const r = marketRange(f);
    L.push(`■ 予算の目安(相場): ${yen(r[0].total)}〜${yen(r[2].total)}(中堅 ${yen(r[1].total)})`);
  }
  L.push('');
  L.push('お見積もりと、お引き受けいただけるかどうかをご連絡いただけると嬉しいです。');
  L.push('よろしくお願いいたします。');
  if (f.contact) L.push(`連絡先: ${f.contact}`);
  return L.join('\n');
}

export { TIER_LABELS };
