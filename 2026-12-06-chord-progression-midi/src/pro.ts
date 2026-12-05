// Pro(買い切り)のライセンス確認。
// v0.1 は静的サイトのみで動かすため、BOOTH/Gumroad等で販売したキーを端末内で形式チェックするだけの簡易方式。
// 本格運用時は Lemon Squeezy の License API などでの照合に差し替える(README の TODO 参照)。
const STORAGE_KEY = 'chordroll.pro';
const ALPHA = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';

/** CR-XXXX-XXXX-XXXX 形式。最後の1文字が前11文字のチェック文字 */
export function isValidKey(raw: string): boolean {
  const key = raw.trim().toUpperCase();
  const m = /^CR-([A-Z2-9]{4})-([A-Z2-9]{4})-([A-Z2-9]{4})$/.exec(key);
  if (!m) return false;
  const body = (m[1] + m[2] + m[3]).split('');
  const check = body.pop()!;
  return checkChar(body.join('')) === check;
}

export function checkChar(body: string): string {
  let h = 7;
  for (const ch of body) h = (h * 31 + ALPHA.indexOf(ch) + 1) % 1_000_003;
  return ALPHA[h % ALPHA.length];
}

export function isPro(): boolean {
  try {
    const k = localStorage.getItem(STORAGE_KEY);
    return !!k && isValidKey(k);
  } catch {
    return false;
  }
}

export function activate(key: string): boolean {
  if (!isValidKey(key)) return false;
  try {
    localStorage.setItem(STORAGE_KEY, key.trim().toUpperCase());
  } catch {
    /* 保存できない環境でもこのページ内では有効にする */
  }
  return true;
}

export function deactivate() {
  try {
    localStorage.removeItem(STORAGE_KEY);
  } catch {
    /* noop */
  }
}
