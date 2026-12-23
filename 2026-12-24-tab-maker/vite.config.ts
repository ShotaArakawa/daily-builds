import { resolve } from 'node:path';
import { defineConfig } from 'vitest/config';

// 静的なマルチページ(ツール本体+検索流入用の読みものページ3つ)
export default defineConfig({
  build: {
    outDir: 'dist',
    rollupOptions: {
      input: {
        main: resolve(__dirname, 'index.html'),
        kakikata: resolve(__dirname, 'kakikata/index.html'),
        kigou: resolve(__dirname, 'kigou/index.html'),
        bass: resolve(__dirname, 'bass/index.html'),
      },
    },
  },
  test: { environment: 'node' },
});
