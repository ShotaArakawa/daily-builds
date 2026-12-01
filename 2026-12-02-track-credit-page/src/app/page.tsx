import { Editor } from "@/components/Editor";

const proLink = process.env.NEXT_PUBLIC_PRO_PAYMENT_LINK;

export default function Home() {
  return (
    <main className="home">
      <header className="hero">
        <h1>
          新曲の<span>配信リンク</span>と<span>クレジット</span>を、1ページに。
        </h1>
        <p>歌ってみた・ボカロP・バンドの新曲告知に。登録不要・無料で、X や YouTube 概要欄に貼れるページが30秒で作れます。</p>
      </header>

      <Editor />

      <section className="plans">
        <h2>料金</h2>
        <div className="plan-grid">
          <div className="plan">
            <h3>Free</h3>
            <p className="price">¥0</p>
            <ul>
              <li>ページ作成 無制限</li>
              <li>主要配信サービスを自動判別</li>
              <li>クレジット30件まで</li>
            </ul>
          </div>
          <div className="plan pro">
            <h3>Pro</h3>
            <p className="price">
              ¥300<small>/月</small> または ¥2,400<small>/年</small>
            </p>
            <ul>
              <li>「TrackPageで作成」バッジ非表示</li>
              <li>閲覧数・クリック数の確認</li>
              <li>独自デザインテーマ・独自ドメイン(予定)</li>
            </ul>
            {proLink ? (
              <a className="btn" href={proLink} target="_blank" rel="noopener noreferrer">
                Proにする
              </a>
            ) : (
              <p className="note">近日提供</p>
            )}
          </div>
        </div>
      </section>

      <footer className="foot">© TrackPage</footer>
    </main>
  );
}
