# S-034: Research — make adding a new *kind* of character cheap (a generic study engine)

| | |
|---|---|
| **Platform** | Android |
| **Status** | backlog (research / spike) |
| **Branch** | `research/generic-study-engine` (from `main`) — no app changes until there's a plan |
| **PR** | - |
| **Related** | S-033 (kanji + the add-a-character pipeline — this story is its "increment 2 was expensive, why?" follow-up), S-007 (Words / `PhraseLesson`), S-018 (character sets as data), S-028 (the picker), the `add-exercise` skill |

## Goal

The owner, 2026-12-20, after asking "is [the kanji pipeline] worth it? Will [it] make updates use less tokens?":

> Add a story for researching to think of how to figure out how to make this easier:
>
> The caveat
> The token cost was never really in the data. It's in the one-time engine + UI work (Increment 2): making the lesson engine study kanji/radicals, the character-tab sections, the Meaning question type, kanji exercises. That's a chunk of work I pay once. After it's done, every future character batch rides on it for almost nothing.

So: S-033 made adding *data* (a new kanji, a new reading, its clip) nearly free. But adding a whole **new kind of thing to study** — kanji, radicals, and in future maybe vocab-as-characters, grammar points, counters, number readings — still costs a big one-time build each time: a new lesson class, a new screen + view-model, new exercise types, a new progress-key prefix, sometimes a new `Skill`.

**This story is research, not a build.** Figure out whether (and how) a single generic study engine + lesson UI could make a new study type "data + a small adapter," the way S-018 made a new *script* data-only. Produce a recommendation and, if it's worth it, a follow-up build story.

Done looks like (a document, not shipped code):
- A clear map of exactly what has to be hand-written today to add a new study type, with file/line evidence.
- 2–3 concrete design options (do nothing / extract a shared core / full generic engine), each with its cost, its risk to the working kana+words app, and what it saves per future type.
- A recommendation with a rough size, and a follow-up build story if recommended.
- A tiny throwaway spike only if needed to prove a design compiles — on `research/…`, never merged into `main`.

## Scope

**May change:** only `agent-notes/` (this story, maybe a new build story), and a throwaway spike branch. **No `app/` changes merge from this story** — any build is a separate, signed-off story.

**Must not change:** nothing on the phone. This is a thinking task.

## Context — what gets hand-written per study type today (the evidence)

Grounded in the code on `feat/kanji` (2026-12-20), after S-033 increment 1–2. The app already has **three** near-parallel study stacks over the *same* mastery engine, which is the whole point: the engine generalised, the lesson loop and UI did **not**.

**The shared core that already generalises (good — reuse this):**
- `data/MasteryEngine.kt` + `data/Progress.kt` (`KanaProgress`, `SkillStat`): operate on `Skill` + a `String` key, **not** on `Kana`. `ProgressRepository.record(key, skill, correct)` stores any key in one `kana-progress.json` (kana under `あ`, words under `word:<id>`, theory under `theory:…`, kanji under `kanji:…`). Adding a key prefix is free.
- `lesson/WorkingSet.kt`: pure `String`-keyed learning-steps queue. Fully reusable as-is.
- `lesson/Card.kt` `CardWeights`: pure functions on `SkillStat`/score. Reusable (the kana-specific `skills()`/`kanaWeight()` are the only `Kana` bits).
- `lesson/ExerciseFactory.kt` `Random.weighted`.

**What is copy-pasted per type today (the cost):**
1. **A lesson class** — `lesson/QuestionPicker.kt` (kana, 234 ln), `lesson/PhraseLesson.kt` (words, 210 ln), `lesson/KanjiLesson.kt` (kanji, S-033). All three reimplement the *same* loop: a `WorkingSet`, `fill()` newcomers under `Tuning.IN_PROGRESS`/`MAX_NEW`, check-ups for stale items, a `question()` that mixes due / lucky-dip / outside-share / in-set draws by `CardWeights`, per-item `skills()` gating, and `options()`. They differ only in the item type, which skills it has, and which exercise each skill maps to.
2. **Exercise types** — `lesson/Exercise.kt` (`Exercise.Choice/Pairs/TypeSequence/Draw/Run` over `Kana`), `PhraseExercise` (over `Phrase`), `KanjiExercise` (over `Kanji`/`Radical`). Same shapes (a choice, a typed answer, an intro card), different payload types.
3. **A screen + view-model** — `ui/lesson/LessonScreen.kt` + `LessonViewModel.kt` (kana), `ui/words/PhraseLessonScreen.kt` + `PhraseLessonViewModel.kt` (words), `ui/kana/KanjiLessonScreen.kt` + VM (kanji, S-033). Same skeleton: top bar (close, `ScoreBar`, "n / total", `MuteButton`), a card area that switches on the exercise, a feedback banner + Continue, a summary. The choice/type cards are nearly identical; only the prompt text and the payload differ.
4. **Sometimes a `Skill`** — S-033 added `Skill.MEANING` for kanji, which rippled into `Kana.skills`, `ProgressSummary`, `ProgressScreen` and several tests (all had to exclude it for kana). A generic engine should make a type declare its own skill set without touching the others.
5. **Wiring** — a `NavKey` + an `entry<>` in `Navigation.kt`, a section/tab entry in the UI, a `*Test` for the loop.

So the per-type cost is ≈ 2 big files (lesson loop + screen) + 1 exercise file + nav/UI wiring + tests, each a near-copy. **That is the "chunk paid once per type."**

## Open questions (for the research to answer, not the owner)

1. **Is consolidation worth it?** We have 3 types now and maybe 2–4 more ever. A generic engine is only worth it if the per-type saving × remaining types > the one-time extraction cost + the risk to the working app. *Recommendation to test:* probably **yes for the UI screen** (the three screens are the most duplicated and least risky to unify), **maybe for the lesson loop** (riskier — it holds the golden-snapshot behaviour), **no for a grand unified `Studyable`** of the whole engine (highest risk, the kana engine is load-bearing and tested).
2. **What's the smallest useful extraction?** Candidates, cheapest first: (a) a shared `StudyExercise` sealed set + shared `ChoiceCard`/`TypeCard`/`IntroCard`/`Summary` composables the three screens call; (b) a generic `StudyLesson<T>` the three loops delegate to, parameterised by `item→key`, `item→skills`, `skill→exercise`, `options`; (c) a `StudyType` descriptor object that bundles items + skills + key-prefix + exercise mapping, so a new type is one object + its data.
3. **How to keep the kana golden snapshot (`GoldenBehaviourTest`) byte-identical** through any lesson-loop extraction? (If it can't be, the extraction isn't free and should stop at the UI layer.)
4. **Does a type need its own `Skill` set without rippling?** e.g. make `Kana.skills`/`Phrase`/`Kanji` each own their skill list and never reference `Skill.entries`, so a new facet for one type doesn't touch the others (the `MEANING` ripple in S-033 is the anti-pattern to design out).

## Checklist

- [ ] Re-read the three stacks on current `main` and confirm the duplication map above (paths + line counts still accurate)
- [ ] Write the "what's hand-written per type" map with evidence (done in draft above; verify)
- [ ] 2–3 design options with cost / risk / per-type saving each
- [ ] If a spike is needed, do it on `research/generic-study-engine`, prove it compiles, **do not merge**
- [ ] Recommendation + rough size; a follow-up build story if recommended (and a note in `decisions.md` if it sets an app-wide direction)
- [ ] This is docs-only (`agent-notes/**`) → may go straight to `main`, no preview APK, no CI

### Sign-off (every story; do not remove)

- [ ] Everything above is ticked, and the whole test suite and lint pass
- [ ] CI is green on the PR, including every other platform's jobs
- [ ] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [ ] Branch pushed and PR open, **not merged**
- [ ] Shown to the owner working: how to try it, what was verified, what isn't covered
- [ ] **Owner signed off** in their own words: "..." (date)
- [ ] Merged into `origin` only after the line above is ticked

## Context log

- 2026-12-20: Story written at the owner's request, as the "why was S-033 increment 2 expensive, and how do we make the *next* new study type cheap?" follow-up. Grounded in reading the three parallel study stacks (`QuestionPicker`/`PhraseLesson`/`KanjiLesson`, their screens, `Exercise`/`PhraseExercise`/`KanjiExercise`) while building S-033 increment 2. Key finding: the **mastery engine already generalised** (keyed by `String` + `Skill`), but the **lesson loop and lesson UI are copy-pasted per type** — that's the real one-time cost. No app changes; research only.
