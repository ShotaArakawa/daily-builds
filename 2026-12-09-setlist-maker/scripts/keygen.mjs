// Pro ライセンスキーを発行する(BOOTH 等で手動販売する用)。使い方: node scripts/keygen.mjs 5
const ALPHA = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
const checkChar = (body) => {
  let h = 11;
  for (const ch of body) h = (h * 37 + ALPHA.indexOf(ch) + 1) % 1_000_003;
  return ALPHA[h % ALPHA.length];
};
const n = Number(process.argv[2] ?? 1);
for (let i = 0; i < n; i++) {
  let body = '';
  for (let j = 0; j < 11; j++) body += ALPHA[Math.floor(Math.random() * ALPHA.length)];
  const s = body + checkChar(body);
  console.log(`ST-${s.slice(0, 4)}-${s.slice(4, 8)}-${s.slice(8, 12)}`);
}
