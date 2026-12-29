// kuromoji の辞書ローダーが使う path.join だけのブラウザ用代替
export function join(...parts: string[]): string {
  return parts.filter(Boolean).join('/').replace(/\/+/g, '/');
}
export default { join };
