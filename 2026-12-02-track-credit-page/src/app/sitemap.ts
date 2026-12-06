import type { MetadataRoute } from "next";

// 本番の公開URL(NEXT_PUBLIC_SITE_URL が未設定でもサイトマップは本番URLで出す)
export const PUBLIC_SITE_URL = (
  process.env.NEXT_PUBLIC_SITE_URL && !process.env.NEXT_PUBLIC_SITE_URL.includes("localhost")
    ? process.env.NEXT_PUBLIC_SITE_URL
    : "https://trackpage.arakawa-shota-769.workers.dev"
).replace(/\/$/, "");

export default function sitemap(): MetadataRoute.Sitemap {
  return [{ url: `${PUBLIC_SITE_URL}/`, lastModified: new Date("2026-12-06") }];
}
