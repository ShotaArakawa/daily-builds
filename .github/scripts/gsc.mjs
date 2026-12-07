// Google Search Console への自動登録(外部ライブラリなし)
//
// 使い方:
//   node gsc.mjs token <publicフォルダ>   … 所有権確認用の HTML ファイルを <publicフォルダ> に書き出す(ビルド前に実行)
//   node gsc.mjs register <公開URL>       … 所有権の確認 → オーナー追加 → プロパティ追加 → sitemap.xml 送信(デプロイ後に実行)
//
// 環境変数:
//   GOOGLE_SA_KEY    サービスアカウントの鍵(JSON をそのまま)
//   GSC_OWNER_EMAIL  Search Console を見る自分の Google アカウント(オーナーとして追加する)

import crypto from "node:crypto";
import fs from "node:fs";
import path from "node:path";

const SCOPES = [
  "https://www.googleapis.com/auth/siteverification",
  "https://www.googleapis.com/auth/webmasters",
];

function fail(msg) {
  console.log(`::warning::${msg}`);
  process.exit(1);
}

function loadKey() {
  const raw = process.env.GOOGLE_SA_KEY;
  if (!raw) fail("GOOGLE_SA_KEY が未設定です");
  try {
    return JSON.parse(raw);
  } catch {
    fail("GOOGLE_SA_KEY が JSON として読めません(鍵ファイルの中身をそのまま貼ってください)");
  }
}

const b64url = (buf) => Buffer.from(buf).toString("base64").replace(/=+$/, "").replace(/\+/g, "-").replace(/\//g, "_");

async function accessToken(key) {
  const now = Math.floor(Date.now() / 1000);
  const header = b64url(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const claim = b64url(
    JSON.stringify({ iss: key.client_email, scope: SCOPES.join(" "), aud: key.token_uri, iat: now, exp: now + 3600 }),
  );
  const sig = crypto.createSign("RSA-SHA256").update(`${header}.${claim}`).sign(key.private_key);
  const res = await fetch(key.token_uri, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion: `${header}.${claim}.${b64url(sig)}`,
    }),
  });
  const json = await res.json();
  if (!res.ok) fail(`アクセストークンを取得できません: ${JSON.stringify(json)}`);
  return json.access_token;
}

async function api(token, method, url, body) {
  const res = await fetch(url, {
    method,
    headers: { Authorization: `Bearer ${token}`, ...(body ? { "Content-Type": "application/json" } : {}) },
    body: body ? JSON.stringify(body) : undefined,
  });
  const text = await res.text();
  let json = null;
  try { json = text ? JSON.parse(text) : null; } catch { /* 空レスポンス等 */ }
  return { ok: res.ok, status: res.status, json, text };
}

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

// 1. 確認用ファイルを public に置く(Vite も Next.js も public の中身がそのまま公開される)
async function cmdToken(publicDir) {
  const key = loadKey();
  const token = await accessToken(key);
  // FILE 方式のトークン(ファイル名)はアカウントごとに共通なので、identifier はどのURLでもよい
  const r = await api(token, "POST", "https://www.googleapis.com/siteVerification/v1/token", {
    site: { type: "SITE", identifier: "https://example.com/" },
    verificationMethod: "FILE",
  });
  if (!r.ok) fail(`確認用トークンを取得できません(Site Verification API は有効ですか?): ${r.text}`);
  const file = r.json.token; // 例: google1234abcd.html
  fs.mkdirSync(publicDir, { recursive: true });
  fs.writeFileSync(path.join(publicDir, file), `google-site-verification: ${file}`);
  console.log(`確認用ファイル ${file} を ${publicDir} に置きました`);
}

// 2. 公開後に登録とサイトマップ送信
async function cmdRegister(siteUrl) {
  if (!siteUrl) fail("公開URLが空なので Search Console 登録をスキップしました");
  if (!siteUrl.endsWith("/")) siteUrl += "/";
  const key = loadKey();
  const token = await accessToken(key);
  const summary = [];

  // 所有権の確認(公開直後は反映待ちのことがあるので数回試す)
  let resource = null;
  for (let i = 1; i <= 5 && !resource; i++) {
    const r = await api(token, "POST", "https://www.googleapis.com/siteVerification/v1/webResource?verificationMethod=FILE", {
      site: { type: "SITE", identifier: siteUrl },
    });
    if (r.ok) resource = r.json;
    else {
      console.log(`所有権の確認に失敗(${i}/5): ${r.status} ${r.text.slice(0, 300)}`);
      await sleep(15000);
    }
  }
  if (!resource) fail(`${siteUrl} の所有権を確認できませんでした(確認用ファイルが公開されているか確認してください)`);
  summary.push("所有権の確認: OK");

  // 自分の Google アカウントをオーナーに追加(Search Console の画面から見られるようにする)
  const owner = process.env.GSC_OWNER_EMAIL;
  if (owner) {
    const owners = new Set(resource.owners || []);
    if (!owners.has(owner)) {
      owners.add(owner);
      const r = await api(
        token, "PUT",
        `https://www.googleapis.com/siteVerification/v1/webResource/${encodeURIComponent(resource.id)}`,
        { site: resource.site, owners: [...owners] },
      );
      summary.push(r.ok ? `オーナー追加(${owner}): OK` : `オーナー追加: 失敗 ${r.status} ${r.text.slice(0, 200)}`);
    } else summary.push(`オーナー(${owner}): 追加済み`);
  } else summary.push("GSC_OWNER_EMAIL が未設定のため、自分のアカウントはオーナーに追加していません");

  // Search Console にプロパティを追加
  const site = encodeURIComponent(siteUrl);
  const add = await api(token, "PUT", `https://searchconsole.googleapis.com/webmasters/v3/sites/${site}`);
  summary.push(add.ok ? "プロパティ追加: OK" : `プロパティ追加: 失敗 ${add.status} ${add.text.slice(0, 200)}`);

  // sitemap.xml があれば送信
  const sitemapUrl = `${siteUrl}sitemap.xml`;
  const sm = await fetch(sitemapUrl).catch(() => null);
  const body = sm && sm.ok ? await sm.text() : "";
  if (body.includes("<urlset") || body.includes("<sitemapindex")) {
    const r = await api(token, "PUT", `https://searchconsole.googleapis.com/webmasters/v3/sites/${site}/sitemaps/${encodeURIComponent(sitemapUrl)}`);
    summary.push(r.ok ? `サイトマップ送信(${sitemapUrl}): OK` : `サイトマップ送信: 失敗 ${r.status} ${r.text.slice(0, 200)}`);
  } else {
    summary.push(`サイトマップ: ${sitemapUrl} が見つからないので送信していません(public/sitemap.xml を置いてください)`);
  }

  const text = [`### Search Console: ${siteUrl}`, ...summary.map((s) => `- ${s}`)].join("\n");
  console.log(text);
  if (process.env.GITHUB_STEP_SUMMARY) fs.appendFileSync(process.env.GITHUB_STEP_SUMMARY, text + "\n");
}

const [cmd, arg] = process.argv.slice(2);
if (cmd === "token") await cmdToken(arg || "public");
else if (cmd === "register") await cmdRegister(arg);
else fail("使い方: node gsc.mjs token <publicフォルダ> | register <公開URL>");
