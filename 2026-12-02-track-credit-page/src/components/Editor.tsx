"use client";

import { useEffect, useMemo, useState } from "react";
import {
  EMPTY_PAGE,
  LIMITS,
  encodePage,
  normalizePage,
  validatePage,
  type PageData,
} from "@/lib/page-data";
import { detectPlatform } from "@/lib/platforms";
import { TrackPageView } from "./TrackPageView";
import { track } from "@/lib/track";

const ROLE_PRESETS = ["Vocal", "Music", "Lyrics", "Arrange", "Mix", "Mastering", "Illust", "Movie", "Guitar", "Bass", "Drums"];
const DRAFT_KEY = "trackpage:draft";

type Result = { url: string; editUrl?: string } | null;

export function Editor() {
  const [page, setPage] = useState<PageData>(EMPTY_PAGE);
  const [storage, setStorage] = useState(false);
  const [editing, setEditing] = useState<{ slug: string; key: string } | null>(null);
  const [result, setResult] = useState<Result>(null);
  const [errors, setErrors] = useState<string[]>([]);
  const [busy, setBusy] = useState(false);
  const [copied, setCopied] = useState(false);

  // 初期化: 保存モード判定 / 編集リンクからの読み込み / 下書き復元
  useEffect(() => {
    fetch("/api/pages")
      .then((r) => r.json())
      .then((j) => setStorage(Boolean(j.storage)))
      .catch(() => setStorage(false));

    const q = new URLSearchParams(location.search);
    const slug = q.get("edit");
    const key = q.get("key");
    if (slug && key) {
      setEditing({ slug, key });
      fetch(`/api/pages?slug=${encodeURIComponent(slug)}`)
        .then((r) => r.json())
        .then((j) => j.page && setPage({ ...EMPTY_PAGE, ...j.page }))
        .catch(() => {});
      return;
    }
    try {
      const d = localStorage.getItem(DRAFT_KEY);
      if (d) setPage({ ...EMPTY_PAGE, ...JSON.parse(d) });
    } catch {}
  }, []);

  useEffect(() => {
    try {
      localStorage.setItem(DRAFT_KEY, JSON.stringify(page));
    } catch {}
  }, [page]);

  const preview = useMemo(() => normalizePage(page), [page]);
  const set = <K extends keyof PageData>(k: K, v: PageData[K]) => setPage((p) => ({ ...p, [k]: v }));

  async function publish() {
    const clean = normalizePage(page);
    const errs = validatePage(clean);
    setErrors(errs);
    setCopied(false);
    if (errs.length) return;

    const origin = location.origin;
    if (!storage) {
      setResult({ url: `${origin}/p?d=${encodePage(clean)}` });
      track("page_publish");
      return;
    }
    setBusy(true);
    try {
      const res = await fetch("/api/pages", {
        method: editing ? "PUT" : "POST",
        headers: { "content-type": "application/json" },
        body: JSON.stringify(editing ? { ...editing, editKey: editing.key, page: clean } : { page: clean }),
      });
      const j = await res.json();
      if (!res.ok) {
        setErrors(j.errors ?? [`保存に失敗しました(${j.error ?? res.status})`]);
        return;
      }
      track(editing ? "page_update" : "page_publish");
      const key = editing?.key ?? j.editKey;
      setEditing({ slug: j.slug, key });
      setResult({
        url: `${origin}/s/${j.slug}`,
        editUrl: `${origin}/?edit=${j.slug}&key=${encodeURIComponent(key)}`,
      });
    } catch {
      setErrors(["通信に失敗しました"]);
    } finally {
      setBusy(false);
    }
  }

  async function copy(text: string) {
    try {
      await navigator.clipboard.writeText(text);
      setCopied(true);
      track("url_copy");
    } catch {}
  }

  const shareText = encodeURIComponent(`${preview.title} / ${preview.artist}\n各サービスで配信中🎧`);

  return (
    <div className="editor">
      <form className="ed-form" onSubmit={(e) => (e.preventDefault(), publish())}>
        <fieldset>
          <legend>曲の情報</legend>
          <label>
            曲名 *
            <input value={page.title} maxLength={LIMITS.title} onChange={(e) => set("title", e.target.value)} placeholder="例: 夜明けのメロディ" />
          </label>
          <label>
            アーティスト名 *
            <input value={page.artist} maxLength={LIMITS.artist} onChange={(e) => set("artist", e.target.value)} placeholder="例: 〇〇 feat. 初音ミク" />
          </label>
          <label>
            ジャケット画像URL
            <input value={page.coverUrl ?? ""} onChange={(e) => set("coverUrl", e.target.value)} placeholder="https://..." />
          </label>
          <div className="row">
            <label>
              リリース日
              <input type="date" value={page.releaseDate ?? ""} onChange={(e) => set("releaseDate", e.target.value)} />
            </label>
            <label>
              テーマ色
              <input type="color" value={page.accent} onChange={(e) => set("accent", e.target.value)} />
            </label>
          </div>
          <label>
            ひとこと
            <textarea value={page.description ?? ""} maxLength={LIMITS.description} rows={2} onChange={(e) => set("description", e.target.value)} />
          </label>
        </fieldset>

        <fieldset>
          <legend>配信・動画リンク</legend>
          {page.links.map((l, i) => (
            <div className="row" key={i}>
              <input
                value={l.url}
                placeholder="Spotify / YouTube / ニコニコ などのURL"
                onChange={(e) => set("links", page.links.map((x, j) => (j === i ? { ...x, url: e.target.value } : x)))}
              />
              <span className="chip">{l.url ? detectPlatform(l.url).label : "—"}</span>
              <button type="button" aria-label="削除" onClick={() => set("links", page.links.filter((_, j) => j !== i))}>
                ×
              </button>
            </div>
          ))}
          {page.links.length < LIMITS.links && (
            <button type="button" className="add" onClick={() => set("links", [...page.links, { url: "" }])}>
              + リンクを追加
            </button>
          )}
        </fieldset>

        <fieldset>
          <legend>クレジット</legend>
          <datalist id="roles">
            {ROLE_PRESETS.map((r) => (
              <option key={r} value={r} />
            ))}
          </datalist>
          {page.credits.map((c, i) => (
            <div className="row" key={i}>
              <input
                className="role"
                list="roles"
                value={c.role}
                placeholder="役割"
                onChange={(e) => set("credits", page.credits.map((x, j) => (j === i ? { ...x, role: e.target.value } : x)))}
              />
              <input
                value={c.name}
                placeholder="名前"
                onChange={(e) => set("credits", page.credits.map((x, j) => (j === i ? { ...x, name: e.target.value } : x)))}
              />
              <input
                value={c.url ?? ""}
                placeholder="X等のURL(任意)"
                onChange={(e) => set("credits", page.credits.map((x, j) => (j === i ? { ...x, url: e.target.value } : x)))}
              />
              <button type="button" aria-label="削除" onClick={() => set("credits", page.credits.filter((_, j) => j !== i))}>
                ×
              </button>
            </div>
          ))}
          {page.credits.length < LIMITS.credits && (
            <button type="button" className="add" onClick={() => set("credits", [...page.credits, { role: "", name: "" }])}>
              + クレジットを追加
            </button>
          )}
        </fieldset>

        {errors.length > 0 && (
          <ul className="errors">
            {errors.map((e) => (
              <li key={e}>{e}</li>
            ))}
          </ul>
        )}

        <button className="publish" disabled={busy}>
          {busy ? "保存中…" : editing ? "更新する" : "ページを公開する"}
        </button>
        {!storage && <p className="note">※ 現在は「URL共有モード」:ページ内容がURLに埋め込まれます(サーバー保存なし)。</p>}

        {result && (
          <div className="result">
            <p>公開URL</p>
            <code>{result.url}</code>
            <div className="row">
              <button type="button" onClick={() => copy(result.url)}>
                {copied ? "コピーしました" : "コピー"}
              </button>
              <a
                className="btn"
                href={`https://x.com/intent/post?text=${shareText}&url=${encodeURIComponent(result.url)}`}
                target="_blank"
                rel="noopener noreferrer"
              >
                Xでシェア
              </a>
              <a className="btn" href={result.url} target="_blank" rel="noopener noreferrer">
                開く
              </a>
            </div>
            {result.editUrl && (
              <>
                <p>編集用URL(他人に見せないで保存してください)</p>
                <code>{result.editUrl}</code>
              </>
            )}
          </div>
        )}
      </form>

      <aside className="ed-preview" aria-label="プレビュー">
        <TrackPageView page={{ ...preview, title: preview.title || page.title }} />
      </aside>
    </div>
  );
}
