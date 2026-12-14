// 利用イベントを service-metrics に送る(計測スクリプトが無い環境では何もしない)
export function track(name: string): void {
  try {
    (window as unknown as { svc?: (n: string) => void }).svc?.(name);
  } catch {}
}
