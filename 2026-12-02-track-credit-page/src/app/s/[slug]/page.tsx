import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { TrackPageView } from "@/components/TrackPageView";
import { countView, getPage } from "@/lib/store";

type Props = { params: Promise<{ slug: string }> };

export async function generateMetadata({ params }: Props): Promise<Metadata> {
  const { slug } = await params;
  const stored = await getPage(slug);
  if (!stored) return { title: "ページが見つかりません" };
  const p = stored.data;
  const title = `${p.title} / ${p.artist}`;
  const description = p.description || `${p.title}(${p.artist})の配信リンクとクレジット`;
  return {
    title,
    description,
    openGraph: { title, description, images: p.coverUrl ? [p.coverUrl] : [] },
    twitter: { card: p.coverUrl ? "summary_large_image" : "summary", title, description },
  };
}

export default async function SavedPage({ params }: Props) {
  const { slug } = await params;
  const stored = await getPage(slug);
  if (!stored) notFound();
  countView(slug).catch(() => {});
  return (
    <main className="public">
      <TrackPageView page={stored.data} showBadge={!stored.is_pro} />
    </main>
  );
}
