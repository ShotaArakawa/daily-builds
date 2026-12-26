// 「画像で保存」用の結果カード(1080×1350 の縦長 PNG。X・Instagram・LINE で見やすいサイズ)
import { yen, type Inputs, type Result } from './core/calc';

export function drawCard(i: Inputs, r: Result, be: number | null, title: string): HTMLCanvasElement {
  const W = 1080;
  const H = 1350;
  const c = document.createElement('canvas');
  c.width = W;
  c.height = H;
  const g = c.getContext('2d')!;
  const font = (w: number, s: number) => `${w} ${s}px "Hiragino Sans", "Noto Sans JP", "Yu Gothic", system-ui, sans-serif`;
  const loss = r.perMember < 0;

  g.fillStyle = '#0e1a16';
  g.fillRect(0, 0, W, H);
  g.fillStyle = loss ? '#3a1d1d' : '#123b2e';
  g.fillRect(0, 0, W, 520);

  g.fillStyle = '#ffffff';
  g.font = font(700, 48);
  g.fillText(clip(g, title || 'ライブ収支', W - 160), 80, 120);
  g.font = font(400, 34);
  g.fillStyle = '#c9d6d1';
  g.fillText(`集客 ${i.audience}人 ・ ノルマ ${i.quota}枚 × ${yen(i.ticket)} ・ ${i.members}人`, 80, 180);

  g.fillStyle = '#c9d6d1';
  g.font = font(500, 40);
  g.fillText(loss ? 'メンバー1人あたりの持ち出し' : 'メンバー1人あたりの受け取り', 80, 290);
  g.fillStyle = loss ? '#ff8a80' : '#7ee2b8';
  g.font = font(800, 140);
  g.fillText(yen(Math.abs(r.perMember)), 80, 440);

  const rows: [string, number][] = [
    ['ノルマ不足', -r.shortfall],
    ['チャージバック', r.back],
    ['出演者ドリンク', -r.drinks],
    ['経費', -r.costs],
    ['物販(粗利)', r.merchProfit],
  ];
  let y = 620;
  g.font = font(500, 40);
  for (const [label, v] of rows) {
    g.fillStyle = '#c9d6d1';
    g.fillText(label, 80, y);
    g.fillStyle = v < 0 ? '#ff8a80' : '#ffffff';
    const s = yen(v);
    g.fillText(s, W - 80 - g.measureText(s).width, y);
    y += 72;
  }
  g.strokeStyle = '#3c4b46';
  g.lineWidth = 3;
  g.beginPath();
  g.moveTo(80, y - 30);
  g.lineTo(W - 80, y - 30);
  g.stroke();
  y += 30;
  g.font = font(700, 48);
  g.fillStyle = '#ffffff';
  g.fillText('バンド全体', 80, y);
  const net = yen(r.net);
  g.fillStyle = r.net < 0 ? '#ff8a80' : '#7ee2b8';
  g.fillText(net, W - 80 - g.measureText(net).width, y);

  y += 110;
  g.fillStyle = '#f5c84c';
  g.font = font(700, 46);
  g.fillText(be === null ? 'この条件だと何人呼んでも赤字' : be <= i.audience ? `黒字ライン ${be}人 — 達成!` : `黒字ライン ${be}人(あと${be - i.audience}人)`, 80, y);

  g.fillStyle = '#7f918b';
  g.font = font(400, 30);
  g.fillText('ノルマ電卓 normacalc.pages.dev', 80, H - 70);
  return c;
}

function clip(g: CanvasRenderingContext2D, s: string, max: number): string {
  if (g.measureText(s).width <= max) return s;
  let t = s;
  while (t.length > 1 && g.measureText(t + '…').width > max) t = t.slice(0, -1);
  return t + '…';
}
