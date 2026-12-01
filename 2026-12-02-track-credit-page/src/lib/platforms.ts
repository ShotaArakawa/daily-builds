// 配信/動画サービスの判定。URLのホスト名からラベルと色を決める。
export type PlatformId =
  | "spotify"
  | "apple"
  | "youtube"
  | "ytmusic"
  | "niconico"
  | "soundcloud"
  | "bandcamp"
  | "linemusic"
  | "amazon"
  | "awa"
  | "tiktok"
  | "x"
  | "instagram"
  | "booth"
  | "other";

export interface Platform {
  id: PlatformId;
  label: string;
  color: string;
}

export const PLATFORMS: Record<PlatformId, Platform> = {
  spotify: { id: "spotify", label: "Spotify", color: "#1DB954" },
  apple: { id: "apple", label: "Apple Music", color: "#FA243C" },
  youtube: { id: "youtube", label: "YouTube", color: "#FF0000" },
  ytmusic: { id: "ytmusic", label: "YouTube Music", color: "#FF0033" },
  niconico: { id: "niconico", label: "ニコニコ動画", color: "#252525" },
  soundcloud: { id: "soundcloud", label: "SoundCloud", color: "#FF5500" },
  bandcamp: { id: "bandcamp", label: "Bandcamp", color: "#1DA0C3" },
  linemusic: { id: "linemusic", label: "LINE MUSIC", color: "#06C755" },
  amazon: { id: "amazon", label: "Amazon Music", color: "#25D1DA" },
  awa: { id: "awa", label: "AWA", color: "#1F1F1F" },
  tiktok: { id: "tiktok", label: "TikTok", color: "#000000" },
  x: { id: "x", label: "X", color: "#000000" },
  instagram: { id: "instagram", label: "Instagram", color: "#E1306C" },
  booth: { id: "booth", label: "BOOTH", color: "#FC4D50" },
  other: { id: "other", label: "リンク", color: "#555555" },
};

// 先にマッチしたものを採用(music.youtube.com を youtube より先に置く)
const RULES: Array<[RegExp, PlatformId]> = [
  [/(^|\.)open\.spotify\.com$|(^|\.)spotify\.(com|link)$/, "spotify"],
  [/(^|\.)music\.apple\.com$|(^|\.)itunes\.apple\.com$/, "apple"],
  [/(^|\.)music\.youtube\.com$/, "ytmusic"],
  [/(^|\.)youtube\.com$|(^|\.)youtu\.be$/, "youtube"],
  [/(^|\.)nicovideo\.jp$|(^|\.)nico\.ms$/, "niconico"],
  [/(^|\.)soundcloud\.com$|(^|\.)on\.soundcloud\.com$/, "soundcloud"],
  [/(^|\.)bandcamp\.com$/, "bandcamp"],
  [/(^|\.)music\.line\.me$|(^|\.)lin\.ee$/, "linemusic"],
  [/(^|\.)music\.amazon\.(co\.jp|com)$/, "amazon"],
  [/(^|\.)awa\.fm$|(^|\.)s\.awa\.fm$/, "awa"],
  [/(^|\.)tiktok\.com$/, "tiktok"],
  [/(^|\.)(x|twitter)\.com$/, "x"],
  [/(^|\.)instagram\.com$/, "instagram"],
  [/(^|\.)booth\.pm$/, "booth"],
];

export function detectPlatform(url: string): Platform {
  let host: string;
  try {
    host = new URL(url).hostname.toLowerCase().replace(/^www\./, "");
  } catch {
    return PLATFORMS.other;
  }
  for (const [re, id] of RULES) {
    if (re.test(host)) return PLATFORMS[id];
  }
  return PLATFORMS.other;
}
