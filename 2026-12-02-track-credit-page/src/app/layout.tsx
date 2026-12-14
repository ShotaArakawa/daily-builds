import type { Metadata, Viewport } from "next";
import "./globals.css";

const site = process.env.NEXT_PUBLIC_SITE_URL ?? "http://localhost:3000";
// アクセス解析(service-metrics)。ビルド時に NEXT_PUBLIC_METRICS_URL があるときだけ読み込む
const metrics = process.env.NEXT_PUBLIC_METRICS_URL?.replace(/\/+$/, "");

export const metadata: Metadata = {
  metadataBase: new URL(site),
  title: { default: "TrackPage — 楽曲の配信リンク&クレジットを1ページに", template: "%s | TrackPage" },
  description:
    "歌ってみた・ボカロP・インディーバンド向け。Spotify / Apple Music / YouTube / ニコニコのリンクと参加クレジットを1ページにまとめて、X・YouTube概要欄で共有。登録不要・無料。",
  // Google Search Console 所有権確認
  verification: { google: ["-lHcUMWGAdwAL045_fJX9FEM2SLfyYRQtVfioaiGpP0", "yKho9TRnZ7p71G-ZZ1AVmAr7vnymowPchhkcorFPX1Q"] },
};

export const viewport: Viewport = { width: "device-width", initialScale: 1 };

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="ja">
      {metrics ? (
        <head>
          <script defer src={`${metrics}/m.js`} />
        </head>
      ) : null}
      <body>{children}</body>
    </html>
  );
}
