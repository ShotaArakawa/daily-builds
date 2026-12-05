// 有名なコード進行(アプリ内の一覧と、検索流入用の解説ページの両方で使う)
export interface Famous {
  slug: string;
  name: string;
  alias: string;
  p: string; // 度数表記
  genre: string;
  tempo: number;
  desc: string;
  tips: string;
}

export const FAMOUS: Famous[] = [
  {
    slug: 'ouodou', name: '王道進行', alias: '4536 / Royal Road', p: 'IVM7 V7 IIIm7 VIm', genre: 'jpop', tempo: 120,
    desc: 'J-POP・アニソンのサビで最もよく使われる進行。サブドミナントから始まり、IIIm7→VIm で切なさと高揚感を同時に作れます。',
    tips: '7thを外して IV V IIIm VIm にすると素直で明るめ。最後を VIm→V/VII にすると次の小節へ自然につながります。',
  },
  {
    slug: 'komuro', name: '小室進行', alias: '6451', p: 'VIm IV V I', genre: 'jpop', tempo: 128,
    desc: 'マイナーの VIm から始まり、IV→V→I と解決する90年代J-POPでおなじみの進行。疾走感のあるサビやEDMにも合います。',
    tips: 'ループ前提なら最後の I を半小節にして V を挟むと推進力が増します。',
  },
  {
    slug: 'canon', name: 'カノン進行', alias: 'パッヘルベルのカノン', p: 'I V VIm IIIm IV I IV V', genre: 'ballad', tempo: 76,
    desc: 'ベースが1音ずつ下がっていく美しい進行。卒業ソングやバラードの定番で、聴き手に安心感を与えます。',
    tips: 'I V/VII VIm I/V のように分数コードにすると下降ベースがはっきりします。',
  },
  {
    slug: 'marusa', name: '丸サ進行', alias: 'Just The Two Of Us進行', p: 'IVM7 III7 VIm7 Vm7:2 I7:2', genre: 'citypop', tempo: 100,
    desc: 'おしゃれ系J-POP・シティポップ・ボカロで大人気の進行。III7 のセカンダリードミナントと Vm7→I7 の流れが都会的な雰囲気を作ります。',
    tips: 'ピアノは7thを含めたボイシングで、ベースはルートを8分で刻むとそれらしくなります。',
  },
  {
    slug: 'iivi', name: 'ツーファイブワン', alias: 'II-V-I', p: 'IIm7 V7 IM7 IM7', genre: 'jazz', tempo: 120,
    desc: 'ジャズの基本中の基本。IIm7→V7 で緊張を作り IM7 で解決します。Lo-fi Hip Hop のループにもよく使われます。',
    tips: 'IM7 の代わりに IIIm7 や VIm7 へ進む「偽終止」にすると、ループが単調になりません。',
  },
  {
    slug: 'kanbe', name: 'イチロクニーゴー', alias: '1625 / 循環コード', p: 'IM7 VIm7 IIm7 V7', genre: 'lofi', tempo: 84,
    desc: '何周でもループできる循環コード。Aメロやイントロ、作業用BGMの土台に便利です。',
    tips: 'VIm7 を VI7 にすると IIm7 への引力が強まり、ぐっとジャジーになります。',
  },
  {
    slug: '50s', name: '50年代進行', alias: 'Doo-wop / 1645', p: 'I VIm IV V', genre: 'jpop', tempo: 110,
    desc: 'オールディーズやポップスの王道ループ。明るく覚えやすいメロディを乗せやすい進行です。',
    tips: 'IV を IIm7 に替えると、ほんの少し大人っぽい響きになります。',
  },
  {
    slug: 'cliche', name: 'クリシェ進行', alias: 'ラインクリシェ', p: 'VIm VImM7 VIm7 VIm6', genre: 'ballad', tempo: 80,
    desc: '同じコードの中で1音だけが半音ずつ下がっていく進行。切ないAメロやイントロで、静かに動きを出したいときに。',
    tips: 'この後に IVM7 へ進むと、下降していたラインがきれいに着地します。',
  },
];
