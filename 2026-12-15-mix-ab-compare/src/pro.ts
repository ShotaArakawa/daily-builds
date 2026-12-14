// Pro(買い切り)のライセンス確認。
// 静的サイトだけで動かすため、BOOTH 等で販売したキーを端末内で形式チェックするだけの簡易方式。
// 売れ始めたら Lemon Squeezy の License API などでの照合に差し替える(README の TODO 参照)。
const STORAGE_KEY = 'kurabe.pro';
const ALPHA = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';

/** KB-XXXX-XXXX-XXXX 形式。最後の1文字が前11文字のチェック文字 */
export function isValidKey(raw: string): boolean {
  const m = /^KB-([A-Z2-9]{4})-([A-Z2-9]{4})-([A-Z2-9]{4})$/.exec(raw.trim().toUpperCase());
  if (!m) return false;
  const body = (m[1] + m[2] + m[3]).split('');
  const check = body.pop()!;
  return checkChar(body.join('')) === check;
}

export function checkChar(body: string): string {
  let h = 11;
  for (const ch of body) h = (h * 37 + ALPHA.indexOf(ch) + 1) % 1_000_003;
  return ALPHA[h % ALPHA.length];
}

let sessionPro = false;

export function isPro(): boolean {
  if (sessionPro) return true;
  try {
    const k = localStorage.getItem(STORAGE_KEY);
    return !!k && isValidKey(k);
  } catch {
    return false;
  }
}

export function activate(key: string): boolean {
  if (!isValidKey(key)) return false;
  sessionPro = true;
  try {
    localStorage.setItem(STORAGE_KEY, key.trim().toUpperCase());
  } catch {
    /* 保存できない環境でもこのページ内では有効 */
  }
  return true;
}

/** 無料版で同時に読み込める曲数 */
export const FREE_TRACK_LIMIT = 2;
/** Pro で同時に読み込める曲数 */
export const PRO_TRACK_LIMIT = 8;
