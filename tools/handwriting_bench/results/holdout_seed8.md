Dataset `holdout_seed8.json`: 983 drawings. Cells are **% passed**. Want high in the first three columns, low in the last five.

| Marker | clean | natural | owner | messy | wrong_order | reversed | missing | extra | wrong_kana | accept good | reject bad | balanced |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Ours (current) | 100 | 18 | 0/4 | 9 | 0 | 0 | 0 | 0 | 0 | 45 | 100 | **73** |
| Ours v2 (prototype) | 100 | 100 | 3/4 | 97 | 1 | 0 | 0 | 0 | 17 | 100 | 93 | **97** |
| Zinnia+Tegaki (reads it) | 82 | 70 | 1/4 | 58 | 9 | 45 | 6 | 15 | 3 | 74 | 84 | **79** |
| KanjiCanvas (reads it) | 57 | 46 | 1/4 | 42 | 59 | 37 | 14 | 39 | 4 | 50 | 73 | **61** |
| $P (reads it) | 100 | 70 | 1/4 | 46 | 66 | 65 | 17 | 59 | 2 | 80 | 63 | **71** |
| Zinnia+Tegaki + v2 stroke checks | 82 | 70 | 1/4 | 58 | 0 | 0 | 0 | 0 | 3 | 74 | 99 | **86** |
| KanjiCanvas + v2 stroke checks | 57 | 46 | 1/4 | 42 | 0 | 0 | 0 | 0 | 2 | 50 | 99 | **74** |
| $P + v2 stroke checks | 100 | 70 | 1/4 | 46 | 1 | 0 | 0 | 0 | 1 | 80 | 99 | **90** |
| ML Kit (reads it) (2026-12-15, before S-031) | 99 | 94 | 4/4 | 91 | 84 | 54 | 14 | 85 | 0 | 96 | 60 | **78** |
| ML Kit + v2 stroke checks (2026-12-15, before S-031) | 99 | 94 | 4/4 | 91 | 3 | 0 | 0 | 0 | 0 | 96 | 99 | **98** |
| ML Kit and v2 both pass (2026-12-15, before S-031) | 99 | 94 | 3/4 | 89 | 1 | 0 | 0 | 0 | 0 | 96 | 100 | **98** |
| ML Kit + current stroke checks (2026-12-15, before S-031) | 99 | 94 | 4/4 | 91 | 7 | 13 | 0 | 17 | 0 | 96 | 93 | **95** |

`accept good` = clean + natural passed; `reject bad` = wrong order, reversed, missing, extra and wrong kana failed; `balanced` = their average.

Owner's real drawings (the app scored them こ 24%, き 6%, け 35%, い 4%):

| Marker | こ | き | け | い |
|---|---|---|---|---|
| Ours (current) | ❌ 23% | ❌ 5% | ❌ 50% | ❌ 7% |
| Ours v2 (prototype) | ✅ 67% | ✅ 64% | ✅ 76% | ❌ 55% |
| ML Kit (2026-12-15) | ✅ こ て に | ✅ き も さ | ✅ け は | ✅ い し |
| Zinnia+Tegaki | ❌ え う ら | ❌ け ほ ま | ✅ け や に | ❌ り め に |
| KanjiCanvas | ❌ べ ぺ ぴ | ❌ ぱ ほ ば | ✅ け ほ げ | ❌ り い ぴ |
| $P | ❌ に の ぬ | ❌ ご こ ぜ | ✅ け げ り | ❌ じ り と |

ML Kit answers for this set were recorded on the emulator on 2026-12-15 but not committed, so the ML Kit rows are from that run, before S-031 (its v2 stroke checks now miss fewer wrong orders). ML Kit speed on the emulator: median 5 ms per drawing.
