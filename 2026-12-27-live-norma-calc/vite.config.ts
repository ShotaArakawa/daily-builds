import { resolve } from 'node:path';
import { defineConfig } from 'vitest/config';

// 静的なマルチページ(電卓本体+検索流入用の読みものページ2つ)
export default defineConfig({
  build: {
    outDir: 'dist',
    rollupOptions: {
      input: {
        main: resolve(__dirname, 'index.html'),
        norma: resolve(__dirname, 'norma/index.html'),
        chargeback: resolve(__dirname, 'chargeback/index.html'),
      },
    },
  },
  test: { environment: 'node' },
});
