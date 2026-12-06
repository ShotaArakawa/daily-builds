// 動画の候補サービスのキーを1行ずつ出す(ワークフローのプレビュー用)
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { loadServicesFromFiles } from './src/select';

const here = dirname(fileURLToPath(import.meta.url));
for (const s of loadServicesFromFiles(join(here, '..', 'deployed.json'), join(here, 'services.json'))) console.log(s.key);
