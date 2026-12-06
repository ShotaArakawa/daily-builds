// サイト紹介動画の文言と、X / TikTok / YouTube ショートの投稿文
export const PORTFOLIO = 'https://shotaarakawa.github.io/';

export interface SiteInfo {
  title: string;
  description: string;
  url: string;
  hook: [string, string];
  points: string[];
  hashtags: string[];
  audience?: string;
}

export interface Posts {
  x: string;
  tiktok: string;
  youtubeTitle: string;
  youtubeDescription: string;
}

/** X の文字数(全角=2、URL=23 として概算) */
export function xLength(text: string): number {
  const urls = text.match(/https?:\/\/\S+/g) ?? [];
  let rest = text;
  for (const u of urls) rest = rest.replace(u, '');
  return urls.length * 23 + [...rest].reduce((a, c) => a + (c.charCodeAt(0) > 0x10ff ? 2 : 1), 0);
}

const clip = (s: string, n: number) => ([...s].length > n ? [...s].slice(0, n - 1).join('') + '…' : s);

export function sitePosts(info: SiteInfo): Posts {
  const tags = ['#個人開発', ...info.hashtags].slice(0, 4).join(' ');
  const build = (desc: string) =>
    [
      `🛠 ${info.title}|${info.hook.join('')}`,
      ``,
      desc,
      ``,
      ...info.points.slice(0, 3).map((p) => `✅ ${p}`),
      ``,
      `無料で使えます👇`,
      info.url,
      ``,
      tags,
    ].join('\n');
  // X の上限(280)に収まるまで説明文を縮める
  let n = 70;
  let x = build(clip(info.description, n));
  while (xLength(x) > 280 && n > 0) {
    n -= 5;
    x = build(n > 0 ? clip(info.description, n) : '').replace(/\n\n\n/, '\n\n');
  }
  const tiktok = [
    `${info.hook.join('')}🛠`,
    clip(info.description, 80),
    ...info.points.slice(0, 3).map((p) => `・${p}`),
    `無料・ブラウザで使えます(プロフのリンクから)`,
    ['#個人開発', '#便利ツール', ...info.hashtags].slice(0, 6).join(' '),
  ].join('\n');
  const youtubeTitle = clip(`${info.hook.join('')}【${info.title}】#shorts`, 100);
  const youtubeDescription = [
    info.description,
    ``,
    ...info.points.map((p) => `・${p}`),
    ``,
    `▶ ${info.title}(無料)`,
    info.url,
    ``,
    `ほかの個人開発ツール`,
    PORTFOLIO,
    ``,
    ['#個人開発', ...info.hashtags, '#shorts'].join(' '),
  ].join('\n');
  return { x, tiktok, youtubeTitle, youtubeDescription };
}

export function postsMarkdown(date: string, title: string, headline: string, posts: Posts): string {
  const block = (s: string) => ['```', s, '```'].join('\n');
  return [
    `# 今日の紹介動画 ${date}:${title}`,
    ``,
    headline,
    ``,
    `## X`,
    block(posts.x),
    ``,
    `## TikTok`,
    block(posts.tiktok),
    ``,
    `## YouTube ショート`,
    `タイトル:`,
    block(posts.youtubeTitle),
    `説明:`,
    block(posts.youtubeDescription),
    ``,
  ].join('\n');
}

/** 上書きが無いときの文言(公開ページの title / description から) */
export function fallbackInfo(p: { title?: string; description?: string; url: string; pageTitle?: string; pageDescription?: string }): SiteInfo {
  const raw = p.title || p.pageTitle || new URL(p.url).hostname.split('.')[0];
  const title = clip(raw.split(/\s+[-–—:]\s+|[|｜]/)[0].trim() || raw, 24);
  const description = p.description || p.pageDescription || `${title} はブラウザだけで使える無料ツールです。`;
  return {
    title,
    description,
    url: p.url,
    hook: ['無料で使える', title],
    points: ['登録不要', 'ブラウザだけで動く', 'スマホでもPCでも'],
    hashtags: ['#便利ツール', '#Webサービス'],
  };
}
