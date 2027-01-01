import { resolve } from 'node:path';
import { defineConfig } from 'vitest/config';

// 静的なマルチページ(画像メーカー本体+検索流入用の読みものページ2つ)
export default defineConfig({
  build: {
    outDir: 'dist',
    rollupOptions: {
      input: {
        main: resolve(__dirname, 'index.html'),
        guide: resolve(__dirname, 'guide/index.html'),
        size: resolve(__dirname, 'size/index.html'),
      },
    },
  },
  test: { environment: 'node' },
});
