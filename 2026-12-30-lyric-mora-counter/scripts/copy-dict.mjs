// kuromoji の辞書を public/dict にコピーする(ビルド・開発前に自動で実行)。
// 拡張子を .bin にして、配信側で Content-Encoding: gzip を付けられて二重展開になるのを避ける。
import { copyFileSync, mkdirSync, readdirSync, statSync, writeFileSync } from 'node:fs';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = resolve(dirname(fileURLToPath(import.meta.url)), '..');
const src = join(root, 'node_modules/kuromoji/dict');
const dst = join(root, 'public/dict');
mkdirSync(dst, { recursive: true });
const files = {};
for (const f of readdirSync(src).filter((f) => f.endsWith('.dat.gz'))) {
  const to = f.replace(/\.gz$/, '.bin');
  copyFileSync(join(src, f), join(dst, to));
  files[f] = statSync(join(src, f)).size;
}
writeFileSync(join(dst, 'manifest.json'), JSON.stringify({ files }));
const total = Object.values(files).reduce((a, b) => a + b, 0);
console.log(`dict: ${Object.keys(files).length} files, ${(total / 1e6).toFixed(1)} MB → public/dict`);
