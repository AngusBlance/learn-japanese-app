Dataset `voiced_seed7.json`: 550 drawings. Cells are **% passed**. Want high in the first three columns, low in the last five.

| Marker | clean | natural | owner | messy | wrong_order | reversed | missing | extra | wrong_kana | accept good | reject bad | balanced |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Ours (current) | 100 | 11 | - | 2 | 0 | 6 | 0 | 0 | 0 | 40 | 99 | **70** |
| Ours v2 (prototype) | 100 | 100 | - | 95 | 0 | 0 | 0 | 0 | 3 | 100 | 99 | **100** |
| ML Kit (reads it) | 100 | 93 | - | 88 | 66 | 74 | 44 | 88 | 32 | 96 | 44 | **70** |
| ML Kit + v2 stroke checks | 100 | 93 | - | 88 | 0 | 0 | 0 | 0 | 0 | 96 | 100 | **98** |
| (ML Kit or v2 shape) + v2 stroke checks | 100 | 100 | - | 99 | 0 | 0 | 0 | 0 | 3 | 100 | 99 | **100** |
| ML Kit and v2 both pass | 100 | 93 | - | 84 | 0 | 0 | 0 | 0 | 0 | 96 | 100 | **98** |
| ML Kit + current stroke checks | 100 | 93 | - | 88 | 24 | 38 | 0 | 0 | 0 | 95 | 86 | **91** |

`accept good` = clean + natural passed; `reject bad` = wrong order, reversed, missing, extra and wrong kana failed; `balanced` = their average.

ML Kit speed on the emulator: median 7 ms per drawing.

