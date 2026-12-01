import type { PageData } from "@/lib/page-data";
import { detectPlatform } from "@/lib/platforms";

interface Props {
  page: PageData;
  showBadge?: boolean; // 無料プランは「TrackPageで作成」バッジを表示
}

export function TrackPageView({ page, showBadge = true }: Props) {
  const style = { "--accent": page.accent } as React.CSSProperties;
  return (
    <article className="tp" style={style}>
      {page.coverUrl ? (
        // eslint-disable-next-line @next/next/no-img-element
        <img className="tp-cover" src={page.coverUrl} alt={`${page.title} ジャケット`} />
      ) : (
        <div className="tp-cover tp-cover-empty" aria-hidden>
          ♪
        </div>
      )}
      <h1 className="tp-title">{page.title || "曲名"}</h1>
      <p className="tp-artist">{page.artist || "アーティスト"}</p>
      {page.releaseDate && <p className="tp-date">Release {page.releaseDate.replace(/-/g, ".")}</p>}
      {page.description && <p className="tp-desc">{page.description}</p>}

      {page.links.length > 0 && (
        <ul className="tp-links">
          {page.links.map((l, i) => {
            const p = detectPlatform(l.url);
            return (
              <li key={i}>
                <a href={l.url} target="_blank" rel="noopener noreferrer" style={{ borderLeftColor: p.color }}>
                  <span>{l.label || p.label}</span>
                  <span className="tp-go">再生 ›</span>
                </a>
              </li>
            );
          })}
        </ul>
      )}

      {page.credits.length > 0 && (
        <section className="tp-credits">
          <h2>Credits</h2>
          <dl>
            {page.credits.map((c, i) => (
              <div key={i}>
                <dt>{c.role}</dt>
                <dd>
                  {c.url ? (
                    <a href={c.url} target="_blank" rel="noopener noreferrer">
                      {c.name}
                    </a>
                  ) : (
                    c.name
                  )}
                </dd>
              </div>
            ))}
          </dl>
        </section>
      )}

      {showBadge && (
        <a className="tp-badge" href="/">
          TrackPage で無料作成
        </a>
      )}
    </article>
  );
}
