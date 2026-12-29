import { readFileSync } from 'node:fs';
import { gunzipSync } from 'node:zlib';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
const here = dirname(fileURLToPath(import.meta.url));
import { buildTokenizer, type MiniTokenizer } from '../src/core/tokenizer';

let cached: Promise<MiniTokenizer> | null = null;
export function nodeTokenizer(): Promise<MiniTokenizer> {
  cached ??= buildTokenizer(async (f) => {
    const b = gunzipSync(readFileSync(resolve(here, '../node_modules/kuromoji/dict', f)));
    return b.buffer.slice(b.byteOffset, b.byteOffset + b.byteLength) as ArrayBuffer;
  });
  return cached;
}
