// 公開済みサービスを1つ選んで、紹介用の縦動画と投稿文を out/ に作る
// 使い方: VIDEO_DATE=2026-12-07 [SERVICE=ext-it-quiz] OUT_DIR=out npx vite-node make.ts
// 必要なもの: ffmpeg、Playwright の Chromium、日本語フォント(Noto Sans CJK)、公開サイトへのネット接続
import { mkdirSync, writeFileSync } from 'node:fs';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import { makeChordrollVideo } from './src/chordroll-video';
import { PORTFOLIO, postsMarkdown, sitePosts, type Posts } from './src/copy';
import { loadServicesFromFiles, pickService } from './src/select';
import { makeSiteVideo } from './src/site-video';

const here = dirname(fileURLToPath(import.meta.url));
const jstToday = () => new Date(Date.now() + 9 * 3600_000).toISOString().slice(0, 10);
const date = process.env.VIDEO_DATE || jstToday();
const out = resolve(process.env.OUT_DIR || 'out');
const tmp = join(out, 'tmp');
mkdirSync(tmp, { recursive: true });

const services = loadServicesFromFiles(process.env.DEPLOYED_JSON || join(here, '..', 'deployed.json'), join(here, 'services.json'));
const service = pickService(services, date, process.env.SERVICE || undefined);
console.log(`${date}: ${service.key}(${service.url})/ 候補 ${services.length} 件`);

let title: string;
let hook: string;
let headline: string;
let posts: Posts;
let url = service.url;
let seconds: number;

if (service.kind === 'chordroll') {
  const r = await makeChordrollVideo(date, out, tmp);
  title = 'ChordRoll';
  hook = r.plan.hook;
  headline = `**${r.plan.hook}** — ${r.plan.names.join(' → ')}(キー${r.plan.keyName} / ${r.plan.tempo}BPM)`;
  posts = r.posts;
  url = r.plan.url;
  seconds = r.seconds;
} else {
  const r = await makeSiteVideo(service, date, out, tmp);
  title = r.info.title;
  hook = r.info.hook.join('');
  headline = `**${hook}** — ${r.info.description}`;
  posts = sitePosts(r.info);
  seconds = r.seconds;
}

writeFileSync(join(out, 'post.md'), postsMarkdown(date, title, headline, posts));
writeFileSync(
  join(out, 'post.json'),
  JSON.stringify({ date, service: service.key, title, url, siteUrl: service.url, hook, seconds: Math.round(seconds), portfolio: PORTFOLIO, ...posts }, null, 2),
);
writeFileSync(join(out, 'title.txt'), title);
console.log(`できました: ${title} / ${seconds.toFixed(1)}秒`);
