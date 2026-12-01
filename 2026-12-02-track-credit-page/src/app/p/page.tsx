import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { TrackPageView } from "@/components/TrackPageView";
import { decodePage } from "@/lib/page-data";

// URL共有モード: ?d= にページ内容が入っている(DB不要)
type Props = { searchParams: Promise<{ d?: string }> };

export async function generateMetadata({ searchParams }: Props): Promise<Metadata> {
  const { d } = await searchParams;
  const p = d ? decodePage(d) : null;
  if (!p) return { title: "ページが見つかりません" };
  const title = `${p.title} / ${p.artist}`;
  return {
    title,
    description: p.description || `${p.title}の配信リンクとクレジット`,
    openGraph: { title, images: p.coverUrl ? [p.coverUrl] : [] },
    robots: { index: false },
  };
}

export default async function UrlPage({ searchParams }: Props) {
  const { d } = await searchParams;
  const page = d ? decodePage(d) : null;
  if (!page) notFound();
  return (
    <main className="public">
      <TrackPageView page={page} />
    </main>
  );
}
