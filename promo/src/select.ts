// deployed.json から公開済みサービスを読み、日付から今日の1つを選ぶ
import { readFileSync } from 'node:fs';

export interface Override {
  kind?: 'site' | 'chordroll';
  skip?: boolean;
  title?: string;
  description?: string;
  hook?: [string, string];
  points?: string[];
  audience?: string;
  hashtags?: string[];
}

export interface Service {
  key: string;
  kind: 'site' | 'chordroll';
  url: string;
  title?: string;
  description?: string;
  category?: string;
  githubUrl?: string;
  override: Override;
}

interface DeployedEntry {
  kind?: string;
  url?: string;
  githubUrl?: string;
  portfolio?: { title?: string; description?: string; category?: string };
}

export function loadServices(deployed: Record<string, DeployedEntry>, overrides: Record<string, Override | string>): Service[] {
  return Object.entries(deployed)
    .filter(([, v]) => v.kind === 'web' && typeof v.url === 'string' && /^https?:\/\//.test(v.url))
    .map(([key, v]) => {
      const o = typeof overrides[key] === 'object' ? (overrides[key] as Override) : {};
      return {
        key,
        kind: o.kind === 'chordroll' ? 'chordroll' : 'site',
        url: v.url!.replace(/\/$/, ''),
        title: o.title ?? v.portfolio?.title,
        description: o.description ?? v.portfolio?.description,
        category: v.portfolio?.category,
        githubUrl: v.githubUrl,
        override: o,
      } satisfies Service;
    })
    .filter((s) => !s.override.skip)
    .sort((a, b) => a.key.localeCompare(b.key));
}

export function loadServicesFromFiles(deployedPath: string, overridesPath: string): Service[] {
  return loadServices(JSON.parse(readFileSync(deployedPath, 'utf8')), JSON.parse(readFileSync(overridesPath, 'utf8')));
}

export function dayNumber(date: string): number {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) throw new Error(`日付の形式が違います: ${date}`);
  const [y, m, d] = date.split('-').map(Number);
  return Math.floor(Date.UTC(y, m - 1, d) / 86_400_000);
}

/** 日付ごとに順番に1つ選ぶ(サービスが増えても全部に順番が回る) */
export function pickService(services: Service[], date: string, forceKey?: string): Service {
  if (services.length === 0) throw new Error('公開済みのサービスがありません');
  if (forceKey) {
    const s = services.find((x) => x.key === forceKey || x.key.endsWith(forceKey));
    if (!s) throw new Error(`サービスが見つかりません: ${forceKey}(候補: ${services.map((x) => x.key).join(', ')})`);
    return s;
  }
  return services[dayNumber(date) % services.length];
}
