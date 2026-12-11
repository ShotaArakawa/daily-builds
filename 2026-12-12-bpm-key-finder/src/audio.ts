// ブラウザでの音声の読み込み(デコード → 解析用のモノラル 11025Hz に変換)と、クリックを重ねた再生
import { ANALYSIS_RATE } from './dsp/analyze';

let ctx: AudioContext | null = null;
export function audioContext(): AudioContext {
  if (!ctx) ctx = new AudioContext();
  return ctx;
}

/** 長すぎるファイルは最初の15分だけ解析する */
export const MAX_SECONDS = 15 * 60;

export async function decodeFile(file: File): Promise<AudioBuffer> {
  const data = await file.arrayBuffer();
  return await audioContext().decodeAudioData(data);
}

/** OfflineAudioContext でモノラル化+リサンプル(ブラウザのリサンプラーが折り返しを防ぐ) */
export async function toAnalysisPcm(buf: AudioBuffer): Promise<Float32Array> {
  const seconds = Math.min(buf.duration, MAX_SECONDS);
  const length = Math.max(1, Math.ceil(seconds * ANALYSIS_RATE));
  const off = new OfflineAudioContext(1, length, ANALYSIS_RATE);
  const src = off.createBufferSource();
  src.buffer = buf;
  src.connect(off.destination);
  src.start();
  const rendered = await off.startRendering();
  return rendered.getChannelData(0).slice();
}

export interface Playback {
  stop(): void;
}

/** 音源に、推定した拍のクリックを重ねて再生する(1拍目は高い音) */
export function playWithClick(buf: AudioBuffer, bpm: number, firstBeat: number, from = 0, clickGain = 0.5): Playback {
  const ac = audioContext();
  void ac.resume();
  const t0 = ac.currentTime + 0.08;
  const src = ac.createBufferSource();
  src.buffer = buf;
  src.connect(ac.destination);
  src.start(t0, from);
  const beat = 60 / bpm;
  const clicks: OscillatorNode[] = [];
  const master = ac.createGain();
  master.gain.value = clickGain;
  master.connect(ac.destination);
  // 先の拍を少しずつ予約する(長い曲でも一度に数千個作らない)
  let n = Math.max(0, Math.ceil((from - firstBeat) / beat));
  let timer = 0;
  const schedule = () => {
    const horizon = ac.currentTime + 1.5;
    for (;;) {
      const songT = firstBeat + n * beat;
      if (songT > buf.duration) return;
      const t = t0 + (songT - from);
      if (t > horizon) break;
      if (t >= ac.currentTime) {
        const osc = ac.createOscillator();
        const g = ac.createGain();
        osc.frequency.value = n % 4 === 0 ? 1600 : 1000;
        g.gain.setValueAtTime(1, t);
        g.gain.exponentialRampToValueAtTime(0.001, t + 0.05);
        osc.connect(g).connect(master);
        osc.start(t);
        osc.stop(t + 0.06);
        clicks.push(osc);
        if (clicks.length > 64) clicks.shift();
      }
      n++;
    }
    timer = window.setTimeout(schedule, 400);
  };
  schedule();
  return {
    stop() {
      clearTimeout(timer);
      try {
        src.stop();
      } catch {
        /* 既に停止 */
      }
      for (const c of clicks) {
        try {
          c.stop();
        } catch {
          /* 既に停止 */
        }
      }
      master.disconnect();
    },
  };
}
