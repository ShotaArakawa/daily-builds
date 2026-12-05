// X 等に貼るためのシェア画像(1200x630)を canvas で描く
export interface ShareImageInput {
  title: string;
  keyName: string;
  tempo: number;
  names: string[];
  degrees: string[];
}

export function drawShareImage(input: ShareImageInput): HTMLCanvasElement {
  const W = 1200;
  const H = 630;
  const c = document.createElement('canvas');
  c.width = W;
  c.height = H;
  const g = c.getContext('2d')!;
  const bg = g.createLinearGradient(0, 0, W, H);
  bg.addColorStop(0, '#1b1730');
  bg.addColorStop(1, '#2c1d3f');
  g.fillStyle = bg;
  g.fillRect(0, 0, W, H);

  const font = '"Hiragino Sans","Noto Sans JP","Yu Gothic",system-ui,sans-serif';
  g.fillStyle = '#f5d76e';
  g.font = `700 30px ${font}`;
  g.fillText('♪ ChordRoll', 60, 80);
  g.fillStyle = '#ffffff';
  g.font = `700 44px ${font}`;
  g.fillText(input.title.slice(0, 26), 60, 150);
  g.fillStyle = '#b9b2d6';
  g.font = `400 26px ${font}`;
  g.fillText(`Key ${input.keyName} · ${input.tempo} BPM`, 60, 195);

  const n = input.names.length;
  const cols = n <= 4 ? n : Math.ceil(n / 2);
  const rows = n <= 4 ? 1 : 2;
  const gap = 18;
  const cw = (W - 120 - gap * (cols - 1)) / cols;
  const ch = rows === 1 ? 260 : 150;
  const top = rows === 1 ? 250 : 240;
  for (let i = 0; i < n; i++) {
    const x = 60 + (i % cols) * (cw + gap);
    const y = top + Math.floor(i / cols) * (ch + gap);
    g.fillStyle = 'rgba(255,255,255,0.08)';
    g.beginPath();
    g.roundRect(x, y, cw, ch, 18);
    g.fill();
    g.fillStyle = '#ffffff';
    const size = Math.min(rows === 1 ? 72 : 52, (cw - 20) / Math.max(3, input.names[i].length * 0.62));
    g.font = `700 ${size}px ${font}`;
    g.textAlign = 'center';
    g.fillText(input.names[i], x + cw / 2, y + ch / 2 + size * 0.2);
    g.fillStyle = '#f5d76e';
    g.font = `500 ${rows === 1 ? 28 : 22}px ${font}`;
    g.fillText(input.degrees[i], x + cw / 2, y + ch - 22);
    g.textAlign = 'left';
  }
  g.fillStyle = '#8f88ad';
  g.font = `400 22px ${font}`;
  g.fillText('chordroll.pages.dev で試聴・MIDIダウンロード', 60, H - 30);
  return c;
}
