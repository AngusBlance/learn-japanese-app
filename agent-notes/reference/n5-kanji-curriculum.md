# JLPT N5 kanji curriculum (reference)

The full JLPT N5 kanji set — **80 kanji** — as the source of truth for S-033. Edit this file to change the set, the readings, or which reading the character tab teaches; the app data (`app/.../data/Kanji.kt`) is kept in step with it.

**Source:** [jlptsensei.com/jlpt-n5-kanji-list](https://jlptsensei.com/jlpt-n5-kanji-list/) (read in full, 2026-12-20; the page lists exactly 80, numbered 1–80, "total: (80)"). JLPT publishes no official kanji list since 2010, so lists differ slightly between sites; this is the one we're standardising on. Readings transcribed from that page.

## How the app uses this

- **Character ("leftmost") tab = shape ↔ meaning** (S-033 Round 2, owner 2026-12-21: "change the kanji so that it gives us a general meaning to individual kanji rather than sounds"). The learner sees the kanji and picks its general meaning, or sees a meaning and picks the kanji. The **taught reading** is still carried and playable (▶ button, tap a grid cell) but is **not** a question. Real readings-in-context are the Words tab's job.
- **Meaning column** is the source of truth for what the tab teaches: `Kanji.meanings` holds **all** of a kanji's meanings (most common first). No two kanji may share the exact meaning string (the data guard enforces it, so a choice is never ambiguous).
- **Taught reading** is the single reading voiced here (hiragana). Usually the kun'yomi when the kanji is commonly said alone (水→みず, 山→やま), the on'yomi otherwise. **Review and change freely** — it must be one of the on/kun readings listed (the data-guard test checks that).
- Readings: on'yomi in カタカナ, kun'yomi in ひらがな (okurigana in parentheses), exactly as the source gives them.

## The 80 kanji (jlptsensei order ≈ by frequency)

| # | Kanji | Taught reading (sound) | On'yomi | Kun'yomi | Meaning (taught here) |
|---|---|---|---|---|---|
| 1 | 日 | ひ | ニチ, ジツ | ひ, -び, -か | day, sun |
| 2 | 一 | いち | イチ | ひと(つ) | one |
| 3 | 国 | くに | コク | くに | country |
| 4 | 人 | ひと | ジン, ニン | ひと | person |
| 5 | 年 | ねん | ネン | とし | year |
| 6 | 大 | おお | ダイ, タイ | おお(きい) | large, big |
| 7 | 十 | じゅう | ジュウ | とお, と | ten |
| 8 | 二 | に | ニ, ジ | ふた(つ) | two |
| 9 | 本 | ほん | ホン | もと | book, origin |
| 10 | 中 | なか | チュウ | なか, うち | middle, inside |
| 11 | 長 | なが | チョウ | なが(い), おさ | long, leader |
| 12 | 出 | で | シュツ, スイ | で(る), だ(す) | exit, go out |
| 13 | 三 | さん | サン | み(つ) | three |
| 14 | 時 | とき | ジ | とき, -どき | time, hour |
| 15 | 行 | い | コウ, ギョウ, アン | い(く), ゆ(く), おこな(う) | go, carry out |
| 16 | 見 | み | ケン | み(る), み(せる) | see, look |
| 17 | 月 | つき | ゲツ, ガツ | つき | month, moon |
| 18 | 分 | ふん | ブン, フン, ブ | わ(ける) | minute, part, understand |
| 19 | 後 | あと | ゴ, コウ | のち, うし(ろ), あと | behind, after, later |
| 20 | 前 | まえ | ゼン | まえ | in front, before |
| 21 | 生 | せい | セイ, ショウ | い(きる), う(む), なま | life, birth |
| 22 | 五 | ご | ゴ | いつ(つ) | five |
| 23 | 間 | あいだ | カン, ケン | あいだ, ま, あい | interval, space |
| 24 | 上 | うえ | ジョウ, ショウ | うえ, うわ-, かみ, あ(げる), のぼ(る) | above, up |
| 25 | 東 | ひがし | トウ | ひがし | east |
| 26 | 四 | よん | シ | よ(つ), よん | four |
| 27 | 今 | いま | コン, キン | いま | now |
| 28 | 金 | かね | キン, コン, ゴン | かね, かな- | gold, money |
| 29 | 九 | きゅう | キュウ, ク | ここの(つ) | nine |
| 30 | 入 | はい | ニュウ | い(る), はい(る) | enter |
| 31 | 学 | がく | ガク | まな(ぶ) | study, learning |
| 32 | 高 | たか | コウ | たか(い) | tall, high, expensive |
| 33 | 円 | えん | エン | まる(い) | circle, yen |
| 34 | 子 | こ | シ, ス, ツ | こ, ね | child |
| 35 | 外 | そと | ガイ, ゲ | そと, ほか, はず(す) | outside |
| 36 | 八 | はち | ハチ | や(つ), よう | eight |
| 37 | 六 | ろく | ロク | む(つ), むい | six |
| 38 | 下 | した | カ, ゲ | した, しも, もと, さ(げる), くだ(る) | below, down |
| 39 | 来 | く | ライ, タイ | く(る), きた(る) | come, next |
| 40 | 気 | き | キ, ケ | いき | spirit, mind, air |
| 41 | 小 | ちい | ショウ | ちい(さい), こ-, お- | little, small |
| 42 | 七 | なな | シチ | なな(つ), なの | seven |
| 43 | 山 | やま | サン, セン | やま | mountain |
| 44 | 話 | はなし | ワ | はな(す), はなし | talk, story |
| 45 | 女 | おんな | ジョ | おんな, め | woman |
| 46 | 北 | きた | ホク | きた | north |
| 47 | 午 | ご | ゴ | うま | noon |
| 48 | 百 | ひゃく | ヒャク, ビャク | もも | hundred |
| 49 | 書 | か | ショ | か(く) | write |
| 50 | 先 | さき | セン | さき, ま(ず) | before, ahead, previous |
| 51 | 名 | な | メイ, ミョウ | な | name |
| 52 | 川 | かわ | セン | かわ | river |
| 53 | 千 | せん | セン | ち | thousand |
| 54 | 水 | みず | スイ | みず | water |
| 55 | 半 | はん | ハン | なか(ば) | half |
| 56 | 男 | おとこ | ダン, ナン | おとこ, お | man, male |
| 57 | 西 | にし | セイ, サイ | にし | west |
| 58 | 電 | でん | デン | — | electricity |
| 59 | 校 | こう | コウ | — | school |
| 60 | 語 | ご | ゴ | かた(る) | language, word |
| 61 | 土 | つち | ド, ト | つち | soil, earth, ground |
| 62 | 木 | き | ボク, モク | き, こ- | tree, wood |
| 63 | 聞 | き | ブン, モン | き(く) | hear, listen, ask |
| 64 | 食 | た | ショク, ジキ | く(う), た(べる), は(む) | eat, food |
| 65 | 車 | くるま | シャ | くるま | car, wheel |
| 66 | 何 | なに | カ | なに, なん | what |
| 67 | 南 | みなみ | ナン, ナ | みなみ | south |
| 68 | 万 | まん | マン, バン | — | ten thousand |
| 69 | 毎 | まい | マイ | ごと(に) | every |
| 70 | 白 | しろ | ハク, ビャク | しろ(い) | white |
| 71 | 天 | てん | テン | あまつ | heavens, sky |
| 72 | 母 | はは | ボ | はは, かあ | mother |
| 73 | 火 | ひ | カ | ひ, -び, ほ- | fire |
| 74 | 右 | みぎ | ウ, ユウ | みぎ | right (direction) |
| 75 | 読 | よ | ドク, トク, トウ | よ(む) | read |
| 76 | 友 | とも | ユウ | とも | friend |
| 77 | 左 | ひだり | サ, シャ | ひだり | left |
| 78 | 休 | やす | キュウ | やす(む) | rest, day off |
| 79 | 父 | ちち | フ | ちち, とう | father |
| 80 | 雨 | あめ | ウ | あめ, あま | rain |

## Notes on taught-reading picks worth a second look

- **Numbers 4/7/9** (四 七 九): I set the everyday spoken forms よん / なな / きゅう rather than the on-readings シ / シチ / ク. Change if you'd rather drill the on-readings.
- **Verbs** (出 行 見 入 来 書 聞 食 読 休): taught as the kun stem (で, い, み, はい, く, か, き, た, よ, やす) — the sound you say in the word. The on-readings are listed too.
- **Elements/days** (日 月 火 水 木 金 土): taught as the standalone kun (ひ つき ひ みず き かね つち). Note 日 and 火 are both taught as ひ — expected (they share the sound; meaning/word context tells them apart on the Words tab).
- **電 校 万**: the source left kun'yomi blank (they're on-only in practice), so the taught reading is the on-reading (でん こう まん).
