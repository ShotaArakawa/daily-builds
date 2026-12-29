declare module 'kuromoji/src/loader/DictionaryLoader.js' {
  const DictionaryLoader: new (path: string) => {
    loadArrayBuffer: (url: string, cb: (err: unknown, buf: ArrayBuffer | null) => void) => void;
    load: (cb: (err: unknown, dic: unknown) => void) => void;
  };
  export default DictionaryLoader;
}
declare module 'kuromoji/src/Tokenizer.js' {
  const Tokenizer: new (dic: unknown) => { tokenize(text: string): import('./core/tokenizer').Tok[] };
  export default Tokenizer;
}
