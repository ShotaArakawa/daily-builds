// ブラウザで辞書(約18MB・初回のみ)を読み込んで kuromoji を使えるようにする
import { buildTokenizer, DICT_FILES, type MiniTokenizer } from './core/tokenizer';

let pending: Promise<MiniTokenizer> | null = null;

async function gunzipIfNeeded(buf: Uint8Array): Promise<ArrayBuffer> {
  if (buf[0] === 0x1f && buf[1] === 0x8b) {
    const res = new Response(new Blob([buf as BlobPart]).stream().pipeThrough(new DecompressionStream('gzip')));
    return res.arrayBuffer();
  }
  // 配信側で展開済み
  return buf.buffer.slice(buf.byteOffset, buf.byteOffset + buf.byteLength) as ArrayBuffer;
}

export function loadTokenizer(onProgress: (loaded: number, total: number) => void): Promise<MiniTokenizer> {
  if (pending) return pending;
  pending = (async () => {
    let sizes: Record<string, number> = {};
    try {
      sizes = (await (await fetch('/dict/manifest.json')).json()).files ?? {};
    } catch {
      /* 進み具合が出ないだけ */
    }
    const total = DICT_FILES.reduce((n, f) => n + (sizes[f] ?? 0), 0) || 18_000_000;
    let loaded = 0;
    onProgress(0, total);
    return buildTokenizer(async (file) => {
      const res = await fetch(`/dict/${file.replace(/\.gz$/, '.bin')}`);
      if (!res.ok || !res.body) throw new Error(`dict ${file}: ${res.status}`);
      const reader = res.body.getReader();
      const chunks: Uint8Array[] = [];
      let n = 0;
      for (;;) {
        const { done, value } = await reader.read();
        if (done) break;
        chunks.push(value);
        n += value.length;
        loaded += value.length;
        onProgress(Math.min(loaded, total), total);
      }
      const buf = new Uint8Array(n);
      let o = 0;
      for (const c of chunks) {
        buf.set(c, o);
        o += c.length;
      }
      return gunzipIfNeeded(buf);
    });
  })();
  pending.catch(() => {
    pending = null;
  });
  return pending;
}
