// Runs KanjiCanvas (MIT, github.com/asdfjkl/kanjicanvas) headless in Node.
// Usage: node kanjicanvas_runner.js <kanjicanvas javascript dir> <samples.json>
// samples.json: [[stroke, ...], ...] with strokes as [[x, y], ...] in a 256 box, y down.
// Prints a JSON list of candidate lists (best first).
const fs = require("fs");
const vm = require("vm");
const path = require("path");

const [dir, input] = process.argv.slice(2);
const ctx = { console: { log() {} }, Math, Array, Object, JSON };
ctx.window = ctx;
ctx.document = { addEventListener() {}, getElementById() { return null; } };
vm.createContext(ctx);
vm.runInContext(fs.readFileSync(path.join(dir, "kanji-canvas.js"), "utf8"), ctx);
// hiragana-patterns.js is built from the repo's hiragana/*.xml samples by build_kanjicanvas_kana.sh (the stock ref-patterns.js has kanji only).
vm.runInContext(fs.readFileSync(path.join(dir, "hiragana-patterns.js"), "utf8"), ctx);
const KC = ctx.KanjiCanvas;
// The app always knows it wants a hiragana, so only compare against hiragana patterns.
KC.refPatterns = KC.refPatterns.filter((p) => /^[\u3041-\u3096]$/.test(p[0]));
KC.redraw = () => {};
KC.canvas_b = { dataset: {} };

const out = JSON.parse(fs.readFileSync(input, "utf8")).map((strokes) => {
  KC.recordedPattern_b = strokes.map((s) => s.map((p) => [p[0], p[1]]));
  try {
    return KC.recognize("b").split("  ").filter((c) => c.trim());
  } catch (e) {
    return [];
  }
});
process.stdout.write(JSON.stringify(out));
