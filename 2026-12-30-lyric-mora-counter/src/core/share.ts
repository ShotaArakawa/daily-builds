// 共有URL: 歌詞とメロの音数を圧縮して URL の # 以降に入れる(サーバーには送られない)
export interface ShareData {
  title: string;
  lyrics: string;
  melody: string;
  mode: 'mora' | 'syllable';
}

function toB64url(bytes: Uint8Array): string {
  let s = '';
  for (let i = 0; i < bytes.length; i += 0x8000) s += String.fromCharCode(...bytes.subarray(i, i + 0x8000));
  return btoa(s).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

function fromB64url(s: string): Uint8Array {
  const b = atob(s.replace(/-/g, '+').replace(/_/g, '/'));
  const out = new Uint8Array(b.length);
  for (let i = 0; i < b.length; i++) out[i] = b.charCodeAt(i);
  return out;
}

async function pipe(bytes: Uint8Array, stream: CompressionStream | DecompressionStream): Promise<Uint8Array> {
  const res = new Response(new Blob([bytes as BlobPart]).stream().pipeThrough(stream));
  return new Uint8Array(await res.arrayBuffer());
}

export const MAX_SHARE_CHARS = 6000;

export async function encodeShare(d: ShareData): Promise<string> {
  const json = JSON.stringify({ v: 1, t: d.title.slice(0, 80), l: d.lyrics.slice(0, MAX_SHARE_CHARS), m: d.melody.slice(0, 3000), o: d.mode === 'syllable' ? 's' : 'm' });
  return toB64url(await pipe(new TextEncoder().encode(json), new CompressionStream('deflate-raw')));
}

export async function decodeShare(s: string): Promise<ShareData | null> {
  try {
    const raw = await pipe(fromB64url(s), new DecompressionStream('deflate-raw'));
    const o = JSON.parse(new TextDecoder().decode(raw));
    if (!o || typeof o !== 'object' || typeof o.l !== 'string') return null;
    return {
      title: typeof o.t === 'string' ? o.t.slice(0, 80) : '',
      lyrics: o.l.slice(0, MAX_SHARE_CHARS),
      melody: typeof o.m === 'string' ? o.m.slice(0, 3000) : '',
      mode: o.o === 's' ? 'syllable' : 'mora',
    };
  } catch {
    return null;
  }
}
