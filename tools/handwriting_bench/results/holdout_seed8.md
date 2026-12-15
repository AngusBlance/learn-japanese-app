Dataset `holdout_seed8.json`: 983 drawings. Cells are **% passed**. Want high in the first three columns, low in the last five.

| Marker | clean | natural | owner | messy | wrong_order | reversed | missing | extra | wrong_kana | accept good | reject bad | balanced |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Ours (current) | 100 | 18 | 0/4 | 9 | 0 | 0 | 0 | 0 | 0 | 45 | 100 | **73** |
| Ours v2 (prototype) | 100 | 100 | 3/4 | 97 | 6 | 0 | 0 | 0 | 17 | 100 | 93 | **96** |
| ML Kit (reads it) | 99 | 94 | 4/4 | 91 | 84 | 54 | 14 | 85 | 0 | 96 | 60 | **78** |
| ML Kit + v2 stroke checks | 99 | 94 | 4/4 | 91 | 3 | 0 | 0 | 0 | 0 | 96 | 99 | **98** |
| (ML Kit or v2 shape) + v2 stroke checks | 100 | 100 | 4/4 | 99 | 7 | 0 | 0 | 0 | 17 | 100 | 92 | **96** |
| ML Kit and v2 both pass | 99 | 94 | 3/4 | 89 | 1 | 0 | 0 | 0 | 0 | 96 | 100 | **98** |
| ML Kit + current stroke checks | 99 | 94 | 4/4 | 91 | 7 | 13 | 0 | 17 | 0 | 96 | 93 | **95** |

`accept good` = clean + natural passed; `reject bad` = wrong order, reversed, missing, extra and wrong kana failed; `balanced` = their average.

Owner's real drawings (the app scored them こ 24%, き 6%, け 35%, い 4%):

| Marker | こ | き | け | い |
|---|---|---|---|---|
| Ours (current) | ❌ 23% | ❌ 5% | ❌ 50% | ❌ 7% |
| Ours v2 (prototype) | ✅ 67% | ✅ 64% | ✅ 76% | ❌ 55% |
| ML Kit | ✅ こ て に | ✅ き も さ | ✅ け は | ✅ い し |

ML Kit speed on the emulator: median 5 ms per drawing.

