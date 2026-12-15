# S-011: Sync progress to gus-server

| | |
|---|---|
| **Platform** | Android (the server and lakehouse parts are listed below; they'd be stories in the gus-server repos) |
| **Status** | backlog (parked: the owner said "write a story for it but we wont do", 2026-12-15) |
| **Branch** | - |
| **PR** | - |
| **Related** | S-009 (Progress tab needs history), S-010 (spacing could use real forgetting curves), S-007, S-012 |

## Goal

As the owner, I want every answer I give in the app saved on my always-on server, so that progress survives a lost phone, works across devices, and lands in my lakehouse for analysis ("I would want to save everything here if anything").

## Design (agreed in conversation, not built)

- **Offline-first app.** It keeps the local JSON as now, plus a queue of answer events. It syncs when gus-server is reachable over Tailscale, and nothing is lost while offline.
- **Save events, not just scores.** Each answer records:
  - item (kana/word/quiz question)
  - skill and exercise type
  - right/wrong and time taken
  - drawing match score, and optionally the strokes
  - session id, device and timestamp

  Scores can be rebuilt from events, not the other way round.
- **No accounts.** The API is on the tailnet only, via `tailscale serve`, which adds the caller's Tailscale login (`Tailscale-User-Login`) to each request. Only the owner's devices can reach it. No Google sign-in, no Firebase, no public Postgres.
- **Server side** (gus-server, same pattern as server-portal and the website):
  - A small FastAPI service writing to SQLite (e.g. `~/data/learn-japanese/progress.db`), exposed with `tailscale serve`.
- **Lakehouse** (`database-projects`), following the website's flow:
  - A nightly DAG: SQLite → raw → bronze → silver star (`fact_answers` + dims for item, skill, exercise type, session, device) → gold (daily accuracy, time to learn, forgetting).
  - Gold is copied back to SQLite, and the app reads it for the Progress tab.
- **Merging two devices**: per item and skill, the latest `lastPracticed` wins. Events are append-only, so they never conflict.

## Context

- Progress today: `data/ProgressRepository.kt` saves `filesDir/kana-progress.json` after every answer. Android Auto Backup may already restore it on a new phone; that hasn't been verified.
- gus-server facts (from the owner's server notes, 2026-11-18):
  - Tailscale-only
  - the website moved Postgres → SQLite, synced daily with the lakehouse (SeaweedFS, Unity Catalog, Iceberg, Airflow)
  - Polars and `uv`
  - tables are classes on the `lakehouse` library templates
- The owner's Pixel 8 is on the tailnet.

## Open questions

1. **Friends ever using the app?** If yes, the tailnet-only design needs rethinking (sharing nodes, or a public endpoint with real auth). (answer: pending)
2. **Store drawn strokes?** Useful for analysing handwriting and making it bigger. (answer: pending)

## Checklist

- [ ] Owner un-parks this story
- [ ] Server API story written in gus-server's agent-notes, and lakehouse pipeline story in database-projects (ask before changing those repos)
- [ ] App: answer-event queue in local storage; sync client with retry; settings screen showing last sync
- [ ] Verify Auto Backup restores progress on a fresh install (cheap win even without sync)

### Sign-off (every story; do not remove)

- [ ] Everything above is ticked, and the whole test suite and lint pass
- [ ] CI is green on the PR, including every other platform's jobs
- [ ] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [ ] Branch pushed and PR open, **not merged**
- [ ] Shown to the owner working: how to try it, what was verified, what isn't covered
- [ ] **Owner signed off** in their own words: "..." (date)
- [ ] Merged into `origin` only after the line above is ticked

## Context log

- 2026-12-15: Written after the owner asked about accounts and saving data. Parked by the owner.
