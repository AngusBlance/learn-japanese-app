#!/bin/sh
# Builds KanjiCanvas reference patterns for hiragana from the hand-drawn samples in its repo.
# Usage: tools/handwriting_bench/build_kanjicanvas_kana.sh /data/android-dev/handwriting-bench/kanjicanvas
set -e
KC="$1"
sed 's#/home/user/code/convert/xmls#hiragana#' "$KC/read_all.py" > "$KC/read_hiragana.py"
cd "$KC"
{ echo 'KanjiCanvas.refPatterns = ['; python3 read_hiragana.py; echo '];'; } > docs/resources/javascript/hiragana-patterns.js
