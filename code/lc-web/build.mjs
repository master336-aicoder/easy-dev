// 构建脚本：本机 `vite build` CLI 会静默退出，改用 Vite Node API。
// 必须用绝对路径调用：node "D:\cework\easydev\低代码平台\code\lc-web\build.mjs"
import { build } from 'vite';
import vue from '@vitejs/plugin-vue';
import { fileURLToPath, URL } from 'node:url';

const root = fileURLToPath(new URL('.', import.meta.url));

await build({
  root,
  configFile: false,
  plugins: [vue()],
  resolve: {
    alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) }
  },
  build: {
    outDir: fileURLToPath(new URL('./dist', import.meta.url)),
    emptyOutDir: true
  }
});

console.log('BUILD_OK');
