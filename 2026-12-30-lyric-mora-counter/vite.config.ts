import { resolve } from 'node:path';
import { defineConfig } from 'vitest/config';

// 静的なマルチページ(ツール本体+検索流入用の読みもの2ページ)
export default defineConfig({
  resolve: {
    // kuromoji の辞書ローダーが使う path.join をブラウザ用の小さな代替に
    alias: [{ find: /^path$/, replacement: resolve(__dirname, 'src/shims/path.ts') }],
  },
  build: {
    outDir: 'dist',
    rollupOptions: {
      input: {
        main: resolve(__dirname, 'index.html'),
        mora: resolve(__dirname, 'mora/index.html'),
        rhyme: resolve(__dirname, 'rhyme/index.html'),
      },
    },
  },
  test: { environment: 'node', testTimeout: 30000 },
});
