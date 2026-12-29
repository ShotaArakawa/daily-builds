// 漢字の読みを出すための形態素解析(kuromoji + IPADIC)。
// 辞書の読み込み方法(ブラウザは fetch、テストは fs)を外から渡せるように、ローダーだけ差し替えて使う。
import DictionaryLoader from 'kuromoji/src/loader/DictionaryLoader.js';
import Tokenizer from 'kuromoji/src/Tokenizer.js';

export interface Tok {
  surface_form: string;
  reading?: string;
  pronunciation?: string;
  pos: string;
  word_type: string;
  word_position: number;
}

export interface MiniTokenizer {
  tokenize(text: string): Tok[];
}

export const DICT_FILES = [
  'base.dat.gz', 'check.dat.gz', 'tid.dat.gz', 'tid_pos.dat.gz', 'tid_map.dat.gz', 'cc.dat.gz',
  'unk.dat.gz', 'unk_pos.dat.gz', 'unk_map.dat.gz', 'unk_char.dat.gz', 'unk_compat.dat.gz', 'unk_invoke.dat.gz',
];

/** load には辞書ファイル名(例: base.dat.gz)が渡る。展開済みの中身を返すこと */
export function buildTokenizer(load: (file: string) => Promise<ArrayBuffer>): Promise<MiniTokenizer> {
  return new Promise((resolve, reject) => {
    const loader = new DictionaryLoader('dict/');
    loader.loadArrayBuffer = (url, cb) => {
      const file = url.split('/').pop() ?? url;
      load(file).then((b) => cb(null, b), (e) => cb(e, null));
    };
    loader.load((err, dic) => (err ? reject(err) : resolve(new Tokenizer(dic))));
  });
}
