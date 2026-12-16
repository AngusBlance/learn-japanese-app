Dataset `katakana_seed7.json`: 1550 drawings. Cells are **% passed**. Want high in the first three columns, low in the last five.

| Marker | clean | natural | owner | messy | wrong_order | reversed | missing | extra | wrong_kana | accept good | reject bad | balanced |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Ours (current) | 100 | 27 | - | 9 | 0 | 1 | 0 | 0 | 0 | 51 | 100 | **76** |
| Ours v2 (prototype) | 100 | 100 | - | 98 | 11 | 0 | 0 | 0 | 5 | 100 | 96 | **98** |
| ML Kit (reads it) | 99 | 94 | - | 85 | 66 | 61 | 18 | 72 | 12 | 95 | 58 | **77** |
| ML Kit + v2 stroke checks | 99 | 94 | - | 85 | 16 | 0 | 0 | 0 | 0 | 95 | 96 | **96** |
| (ML Kit or v2 shape) + v2 stroke checks | 100 | 100 | - | 99 | 20 | 0 | 0 | 0 | 5 | 100 | 94 | **97** |
| ML Kit and v2 both pass | 99 | 94 | - | 84 | 7 | 0 | 0 | 0 | 0 | 95 | 98 | **97** |
| ML Kit + current stroke checks | 99 | 94 | - | 85 | 11 | 23 | 0 | 1 | 0 | 95 | 92 | **94** |

`accept good` = clean + natural passed; `reject bad` = wrong order, reversed, missing, extra and wrong kana failed; `balanced` = their average.

ML Kit speed on the emulator: median 5 ms per drawing.

