Dataset `dataset.json`: 983 drawings. Cells are **% passed**. Want high in the first three columns, low in the last five.

| Marker | clean | natural | owner | messy | wrong_order | reversed | missing | extra | wrong_kana | accept good | reject bad | balanced |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Ours (current) | 100 | 20 | 0/4 | 8 | 0 | 0 | 0 | 0 | 0 | 47 | 100 | **73** |
| Ours v2 (prototype) | 100 | 100 | 3/4 | 99 | 3 | 0 | 0 | 0 | 15 | 100 | 94 | **97** |
| Hanzi Writer | 100 | 39 | 0/4 | 29 | 0 | 0 | 0 | 0 | 1 | 60 | 99 | **80** |
| ML Kit (reads it) | 99 | 95 | 4/4 | 90 | 86 | 59 | 14 | 89 | 0 | 96 | 58 | **77** |
| Zinnia+Tegaki (reads it) | 81 | 66 | 1/4 | 68 | 4 | 48 | 6 | 24 | 3 | 71 | 83 | **77** |
| KanjiCanvas (reads it) | 60 | 49 | 1/4 | 40 | 47 | 27 | 6 | 37 | 4 | 53 | 78 | **66** |
| $P (reads it) | 100 | 76 | 1/4 | 48 | 87 | 76 | 23 | 70 | 1 | 84 | 55 | **69** |
| ML Kit + v2 stroke checks | 99 | 95 | 4/4 | 90 | 3 | 0 | 0 | 0 | 0 | 96 | 99 | **98** |
| Zinnia+Tegaki + v2 stroke checks | 81 | 66 | 1/4 | 68 | 3 | 0 | 0 | 0 | 3 | 71 | 98 | **85** |
| KanjiCanvas + v2 stroke checks | 60 | 49 | 1/4 | 40 | 4 | 0 | 0 | 0 | 3 | 53 | 98 | **76** |
| $P + v2 stroke checks | 100 | 76 | 1/4 | 48 | 6 | 0 | 0 | 0 | 1 | 84 | 99 | **91** |
| (ML Kit or v2 shape) + v2 stroke checks | 100 | 100 | 4/4 | 100 | 4 | 0 | 0 | 0 | 15 | 100 | 94 | **97** |
| ML Kit and v2 both pass | 99 | 95 | 3/4 | 89 | 1 | 0 | 0 | 0 | 0 | 96 | 100 | **98** |
| 2 of 3 recognisers + v2 stroke checks | 91 | 79 | 1/4 | 77 | 1 | 0 | 0 | 0 | 0 | 83 | 100 | **92** |
| ML Kit + current stroke checks | 99 | 95 | 4/4 | 90 | 6 | 13 | 0 | 17 | 0 | 96 | 94 | **95** |

`accept good` = clean + natural passed; `reject bad` = wrong order, reversed, missing, extra and wrong kana failed; `balanced` = their average.

Owner's real drawings (the app scored them こ 24%, き 6%, け 35%, い 4%):

| Marker | こ | き | け | い |
|---|---|---|---|---|
| Ours (current) | ❌ 23% | ❌ 5% | ❌ 50% | ❌ 7% |
| Ours v2 (prototype) | ✅ 67% | ✅ 64% | ✅ 76% | ❌ 55% |
| Hanzi Writer | ❌ 50% | ❌ 50% | ❌ 67% | ❌ 50% |
| ML Kit | ✅ こ て に | ✅ き も さ | ✅ け は | ✅ い し じ |
| Zinnia+Tegaki | ❌ え う ら | ❌ け ほ ま | ✅ け や に | ❌ り め に |
| KanjiCanvas | ❌ べ ぺ ぴ | ❌ ぱ ほ ば | ✅ け ほ げ | ❌ り い ぴ |
| $P | ❌ に の ぬ | ❌ こ て け | ✅ け り せ | ❌ り と な |

ML Kit speed on the emulator: median 5 ms per drawing.

