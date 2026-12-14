// ブラインドテスト: 毎ラウンド並びをシャッフルし、「好きな方」を選んでもらって集計する
export type Rng = () => number;

/** 0..n-1 の並びをシャッフル(Fisher–Yates)。order[表示番号] = 元のトラック番号 */
export function shuffledOrder(n: number, rng: Rng = Math.random): number[] {
  const a = Array.from({ length: n }, (_, i) => i);
  for (let i = n - 1; i > 0; i--) {
    const j = Math.floor(rng() * (i + 1));
    [a[i], a[j]] = [a[j], a[i]];
  }
  return a;
}

export interface BlindRound {
  order: number[];
  /** 選ばれた表示番号 */
  picked: number;
}

/** トラックごとに選ばれた回数 */
export function tally(rounds: BlindRound[], n: number): number[] {
  const t = new Array(n).fill(0);
  for (const r of rounds) {
    const original = r.order[r.picked];
    if (original !== undefined) t[original]++;
  }
  return t;
}

/** 偶然でもこれ以上選ばれる確率(片側二項検定)。2曲比較で 5回中5回なら約 3% */
export function chanceProbability(wins: number, rounds: number, n: number): number {
  const p = 1 / n;
  let total = 0;
  for (let k = wins; k <= rounds; k++) total += binom(rounds, k) * Math.pow(p, k) * Math.pow(1 - p, rounds - k);
  return Math.min(1, total);
}

function binom(n: number, k: number): number {
  let r = 1;
  for (let i = 1; i <= k; i++) r = (r * (n - k + i)) / i;
  return r;
}
