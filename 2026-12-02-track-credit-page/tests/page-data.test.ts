import { describe, expect, it } from "vitest";
import { decodePage, encodePage, normalizePage, validatePage } from "@/lib/page-data";
import { detectPlatform } from "@/lib/platforms";

describe("detectPlatform", () => {
  it.each([
    ["https://open.spotify.com/track/abc", "spotify"],
    ["https://music.apple.com/jp/album/x/1", "apple"],
    ["https://music.youtube.com/watch?v=1", "ytmusic"],
    ["https://www.youtube.com/watch?v=1", "youtube"],
    ["https://youtu.be/xyz", "youtube"],
    ["https://www.nicovideo.jp/watch/sm9", "niconico"],
    ["https://nico.ms/sm9", "niconico"],
    ["https://artist.bandcamp.com/track/a", "bandcamp"],
    ["https://music.line.me/webapp/track/1", "linemusic"],
    ["https://music.amazon.co.jp/albums/1", "amazon"],
    ["https://x.com/user", "x"],
    ["https://example.com", "other"],
    ["not a url", "other"],
  ])("%s → %s", (url, id) => {
    expect(detectPlatform(url).id).toBe(id);
  });

  it("ホスト名の部分一致に騙されない", () => {
    expect(detectPlatform("https://spotify.com.evil.example/x").id).toBe("other");
  });
});

describe("normalizePage", () => {
  it("危険なURL・空行を除去し、上限で切る", () => {
    const p = normalizePage({
      title: "  曲  ",
      artist: "A",
      coverUrl: "javascript:alert(1)",
      accent: "red",
      releaseDate: "2026/12/02",
      links: [{ url: "" }, { url: "javascript:alert(1)" }, { url: "https://youtu.be/a", label: "MV" }],
      credits: [{ role: "Vocal", name: "" }, { role: "Mix", name: "B", url: "data:text/html,x" }],
    });
    expect(p.title).toBe("曲");
    expect(p.coverUrl).toBeUndefined();
    expect(p.accent).toBe("#7C5CFF");
    expect(p.releaseDate).toBeUndefined();
    expect(p.links).toEqual([{ url: "https://youtu.be/a", label: "MV" }]);
    expect(p.credits).toEqual([{ role: "Mix", name: "B" }]);
  });

  it("不正な入力でも落ちない", () => {
    expect(normalizePage(null).links).toEqual([]);
    expect(normalizePage({ links: "x", credits: [null] }).credits).toEqual([]);
  });

  it("リンク数を上限で打ち切る", () => {
    const links = Array.from({ length: 40 }, (_, i) => ({ url: `https://e.com/${i}` }));
    expect(normalizePage({ links }).links).toHaveLength(15);
  });
});

describe("validatePage", () => {
  it("必須項目をチェック", () => {
    expect(validatePage(normalizePage({}))).toHaveLength(3);
    expect(validatePage(normalizePage({ title: "t", artist: "a", credits: [{ role: "Vo", name: "x" }] }))).toEqual([]);
  });
});

describe("encode/decode (URL共有モード)", () => {
  it("日本語を含めて往復できる", () => {
    const page = normalizePage({
      title: "夜明けのメロディ",
      artist: "テスト feat. 初音ミク",
      accent: "#ff8800",
      releaseDate: "2026-12-02",
      links: [{ url: "https://open.spotify.com/track/1" }, { url: "https://youtu.be/a", label: "MV" }],
      credits: [{ role: "Vocal", name: "うた", url: "https://x.com/uta" }, { role: "Mix", name: "ミキサー" }],
    });
    const enc = encodePage(page);
    expect(enc).toMatch(/^[A-Za-z0-9_-]+$/);
    expect(decodePage(enc)).toEqual(page);
  });

  it("壊れた値は null", () => {
    expect(decodePage("!!!")).toBeNull();
    expect(decodePage("e30")).toBeNull(); // {} は曲名なしで null
  });
});
