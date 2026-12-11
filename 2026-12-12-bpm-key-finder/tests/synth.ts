// テスト用の合成音源(乱数は固定シード)
export const SR = 11025;

function rng(seed: number) {
  let s = seed >>> 0;
  return () => {
    s = (s * 1664525 + 1013904223) >>> 0;
    return s / 4294967296 - 0.5;
  };
}

/** キック(4分)・スネア(2,4拍)・ハイハット(8分)のループ */
export function drumLoop(bpm: number, seconds: number, opts: { offset?: number; swingJitter?: number; seed?: number } = {}): Float32Array {
  const out = new Float32Array(Math.round(seconds * SR));
  const rand = rng(opts.seed ?? 1);
  const beat = 60 / bpm;
  const offset = opts.offset ?? 0;
  const hit = (t: number, kind: 'kick' | 'snare' | 'hat') => {
    const start = Math.round(t * SR);
    const len = Math.round((kind === 'hat' ? 0.05 : 0.2) * SR);
    for (let i = 0; i < len && start + i < out.length; i++) {
      if (start + i < 0) continue;
      const tt = i / SR;
      let v = 0;
      if (kind === 'kick') v = Math.sin(2 * Math.PI * (50 + 80 * Math.exp(-tt * 30)) * tt) * Math.exp(-tt * 12);
      if (kind === 'snare') v = (rand() * 1.2 + 0.3 * Math.sin(2 * Math.PI * 190 * tt)) * Math.exp(-tt * 20);
      if (kind === 'hat') v = rand() * 0.4 * Math.exp(-tt * 80);
      out[start + i] += v * 0.6;
    }
  };
  for (let n = 0; offset + n * beat < seconds; n++) {
    const jitter = () => (opts.swingJitter ?? 0) * rand();
    const t = offset + n * beat;
    hit(t + jitter(), 'kick');
    if (n % 2 === 1) hit(t + jitter(), 'snare');
    hit(t + jitter(), 'hat');
    hit(t + beat / 2 + jitter(), 'hat');
  }
  return out;
}

const midiHz = (m: number, a4 = 440) => a4 * 2 ** ((m - 69) / 12);

/** コード進行(MIDI ノート番号の配列の配列)を倍音つきの音で鳴らす。ベースは各コードの最低音の1オクターブ下 */
export function chordSong(chords: number[][], secondsPerChord: number, repeats: number, a4 = 440): Float32Array {
  const total = chords.length * repeats * secondsPerChord;
  const out = new Float32Array(Math.round(total * SR));
  let t0 = 0;
  for (let r = 0; r < repeats; r++) {
    for (const chord of chords) {
      const start = Math.round(t0 * SR);
      const len = Math.round(secondsPerChord * SR);
      const notes = [...chord, chord[0] - 12];
      for (const m of notes) {
        const f = midiHz(m, a4);
        for (let i = 0; i < len && start + i < out.length; i++) {
          const tt = i / SR;
          const env = Math.min(1, tt * 50) * Math.exp(-tt * 0.8);
          let v = 0;
          for (let h = 1; h <= 5; h++) if (f * h < SR / 2) v += Math.sin(2 * Math.PI * f * h * tt) / h;
          out[start + i] += v * env * 0.08;
        }
      }
      t0 += secondsPerChord;
    }
  }
  return out;
}

export function mix(a: Float32Array, b: Float32Array): Float32Array {
  const out = new Float32Array(Math.max(a.length, b.length));
  for (let i = 0; i < out.length; i++) out[i] = (a[i] ?? 0) + (b[i] ?? 0);
  return out;
}

// よく使う進行(ルート位置の三和音、C4=60 付近)
const triad = (root: number, minor = false) => [root, root + (minor ? 3 : 4), root + 7];
/** メジャーキー: I–V–vi–IV */
export const popProgression = (tonic: number) => {
  const r = 60 + tonic;
  return [triad(r), triad(r + 7 - 12), triad(r + 9 - 12, true), triad(r + 5)];
};
/** マイナーキー: i–iv–V–i(和声的短音階のドミナント) */
export const minorProgression = (tonic: number) => {
  const r = 57 + tonic;
  return [triad(r, true), triad(r + 5, true), triad(r + 7), triad(r, true)];
};
