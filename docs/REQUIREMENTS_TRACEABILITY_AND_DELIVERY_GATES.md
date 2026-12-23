# Requirements Traceability & Delivery Gates — Football Intelligence

**Review date:** 23 December 2026  
**Target branch:** `beta-reactive-match-engine`  
**Related PR:** #13  
**Status vocabulary:** DONE = code and tests/evidence support completion; PARTIAL = foundation exists but acceptance contract is not fully met; OPEN = not implemented or no reliable evidence; BLOCKED = external input/device/binary required.

This matrix is the operational source of truth for delivery planning. A screen, model, helper or notification alone does not close a requirement. Closure requires domain behavior, UI, persistence, downstream consequences and regression coverage where applicable.

## 1. Executive status

| Workstream | Status | Current evidence | Next acceptance gate |
|---|---|---|---|
| Global database manual import and persistence | PARTIAL | ZIP audit and import path recorded in PR #13 | Test clean install, import, app restart, save restore and invalid archive handling |
| Automatic bundled database installation | BLOCKED | Reviewed 31.5 MB ZIP is not in app assets | Add exact reviewed binary to assets and verify APK contents + first-launch install |
| Global career club selection | PARTIAL | Imported clubs, rosters, stadium and same-country simulated league | End-to-end career creation, season rollover, market and rival roster regression |
| Live match integrity | PARTIAL | Opponent roster, symmetric cards/injuries, minimum-player adapter, abandonment stop | Typed participation as source of truth; all incidents/UI/recovery/competition decisions |
| Batch/live simulation parity | OPEN — P0 | `MatchEngine.play` and `ReactiveMatchEngine.advance` remain separate | Shared seeded event generator/reducer and same-seed parity tests |
| Shoot-out procedure | PARTIAL — P0 | Kicker-order/equalisation helpers exist; legacy live flow remains | Wire alternating kick state, eligible roster equalisation, no-repeat-first-cycle, goalkeeper and dismissal cases |
| Competition match-rule profiles | PARTIAL | Live state snapshots `CompetitionMatchRules` and uses substitution limits/minimum players | Per-competition profile catalog; fixture snapshot; tie resolution, concussion, return subs and abandonment rules |
| Tactical changes and substitutions | PARTIAL | Approach/pressing and queued stoppage substitutions exist | Validate every live/interval/extra-time route, red-card reorganisation and UI reflection |
| Career calendar | OPEN — P1 | `advanceCalendarWeeks` uses 30-day month / 360-day year arithmetic | Civil-date calendar and event scheduler with save migration |
| Competition result commit | PARTIAL | Career fixtures, tables, cups and parallel fixtures exist | Idempotent commit across table/bracket/report/finances/discipline and abandonment |
| Market and player lifecycle | PARTIAL | Contracts, offers, loans/free agents and player stats models exist | Negotiation lifecycle, AI market actions, development/retirement and season consequences |
| Club, board, press and supporters | PARTIAL | State models and event surfaces exist | Demonstrate recurring causal effects on objectives, cash, morale, jobs and attendance |
| UX/navigation/accessibility | PARTIAL | Compact navigation and contextual match UX contracts exist | Physical-device validation, Android Back, small screens, large fonts, landscape and accessibility |
| Modular architecture | OPEN — P1 | MainActivity remains a large coordinator | Extract domain/use-case and screen responsibilities without behavior regression |
| CI/build | DONE for head validated by run #506 | Unit tests and debug APK build succeeded | Re-run after subsequent source changes |
| Physical Android QA | BLOCKED | No physical-device evidence | Execute scripted QA on a real Android device |
| International official divisions | BLOCKED by source data | Current global league is explicitly simulated by country/reputation | Obtain reliable club-to-competition/division mapping before claiming official structure |

## 2. P0 — Match domain correctness

### MATCH-001 — One authoritative match simulation
**Status: OPEN.** Batch and reactive paths are separate. Batch uses independent random decisions and directly mutates season-level player state; reactive advances minute-by-minute and stores live events.  
**Required:** a shared immutable match input snapshot, persisted seed, typed event ledger, deterministic generator and reducer. Fast simulation must fast-forward the same state machine.  
**Tests:** same seed/input gives identical authoritative score, event types, player participation, discipline, injuries, substitutions, statistics and report in live and fast modes; user team home/away parity.

### MATCH-002 — Player participation lifecycle
**Status: PARTIAL.** Adapter infers participation from lineup and legacy event strings.  
**Required:** persist explicit per-player participation, side and match-scoped identity. Do not infer authoritative state from translated descriptions or event text.  
**Tests:** no duplicate player identity across teams; dismissed/substituted players cannot re-enter; injured player can only return where rules allow; restored match retains participation.

### MATCH-003 — Symmetric discipline
**Status: PARTIAL.** Opponent lineup and yellow/dismissal fields exist.  
**Required:** typed player-linked caution, second caution and direct dismissal events for both sides; venue home/away must remain distinct from managed/opponent.  
**Tests:** both teams receive yellow, second yellow and direct red; pending substitution invalidated by dismissal; event owner remains correct when user club plays away.

### MATCH-004 — Injury and medical incidents
**Status: PARTIAL.** Injury events affect availability and allow managed-side replacement; full medical decision lifecycle is not established.  
**Required:** assessment states (can continue / doubtful / unable), temporary treatment, goalkeeper replacement, concussion protocol only when competition enables it, blocking incident persistence.  
**Tests:** injury during queued substitution; seven-player threshold; goalkeeper with/without eligible replacement; restore while decision is pending.

### MATCH-005 — Substitution legality
**Status: PARTIAL.** Rule snapshot drives substitution limits/windows; queued substitutions are supported.  
**Required:** competition profile catalog, revalidation at execution, correct half-time and extra-time windows, substitution ordering and cancellation/repair of stale requests.  
**Tests:** exhausted count/window; multiple changes at one stoppage; injury/red card while queued; interval changes; extra-time allowance; no re-entry unless profile permits.

### MATCH-006 — Minimum players and abandonment
**Status: PARTIAL.** Live adapter stops when either side is below configured minimum; partial score is not committed.  
**Required:** typed transition to awaiting competition decision, preserve snapshot and resolve through competition regulations (forfeit/replay/other) without universal invented score. Shoot-out has its own exception and must not use the ordinary in-play minimum rule.  
**Tests:** starts with 11/10/9; falls to six through injury/dismissal; opponent falls below; abandonment restored; replay creates distinct fixture; shoot-out player reduction.

### MATCH-007 — Penalty shoot-out
**Status: PARTIAL — P0.** Helper for next kicker/equalisation exists, but README/current live path documents a simplified interaction and cycling order.  
**Required:** full persisted alternating kick state, eligibility/equalisation, first-cycle uniqueness, sudden death, mathematical early finish, dismissals, goalkeeper exception and restart.  
**Tests:** unequal eligible rosters; all first kicks before repeats; red during shoot-out; keeper injury; early finish; save/load between kicks.

### MATCH-008 — Structured event ledger and report
**Status: PARTIAL.** Current live events are string-kind records and reports include text-oriented output.  
**Required:** stable event ID, monotonic sequence, phase, side, player IDs, typed payload, resolution state and visibility class. Report and player match stats must be projections from the same ledger.  
**Tests:** event replay/recovery; no duplicate alerts; report/stat totals reconcile with event ledger.

## 3. P1 — Career and world integration

### CAREER-001 — Civil-date calendar
**Status: OPEN.** Current `AlphaGameState.advanceCalendarWeeks` derives months/years from 30/360 arithmetic.  
**Required:** actual dates, leap years, season boundaries, scheduled fixtures, training, recovery, contract expiry, loans and transfer windows. Preserve old-save semantics through versioned migration.  
**Tests:** month lengths, leap day, year rollover, week boundaries, migration and no career-time advance during active match.

### CAREER-002 — Idempotent post-match commit
**Status: PARTIAL.** Fixture and season systems exist; complete cross-domain atomic/idempotent commit is not evidenced.  
**Required:** one match finalization ID and one commit operation for fixture, standings/bracket, player stats, discipline, injuries, recovery, finances, morale, press and career history.  
**Tests:** repeated finalize does not double-count; crash/restart at each commit stage; cup and league paths; abandonment path.

### CAREER-003 — Parallel fixtures
**Status: PARTIAL.** README documents lockstep simulation and persistence of parallel fixtures.  
**Required:** parallel fixtures consume same match rules and shared event model as managed match; no provisional display result can diverge from persisted table.  
**Tests:** same matchday, partial app close, managed match abandonment and cup bracket.

### CAREER-004 — Competition rule ownership
**Status: PARTIAL.** Table rules and match rules are separate concepts, but a complete profile catalog is not wired.  
**Required:** explicit profiles per competition/format, tie resolution, extra time, shoot-out, away goals where applicable, abandonment and administrative result. Fixture snapshots the profile at kickoff.  
**Tests:** league draw, cup tie, two-leg aggregate, neutral venue, extra time and competition-specific abandonment.

### CAREER-005 — Market and player lifecycle
**Status: PARTIAL.** Contract, offer, free-agent and loan data structures exist.  
**Required:** complete negotiation state machine, competing offers, player/agent expectations, AI club budget and squad needs, loan return/purchase option, development, decline and retirement.  
**Tests:** financial invariants, contract/loan expiry, AI transfer collisions, save/load and season rollover.

### CAREER-006 — Club ecosystem consequences
**Status: PARTIAL.** Board, press, supporter, stadium and club-state foundations exist.  
**Required:** causal links between performance/finances/attendance, objectives, morale, confidence, manager jobs, rivalries and facilities. Avoid isolated random messages without consequences.  
**Tests:** controlled scenarios showing each event changes the intended downstream state once.

## 4. P1 — UX, platform and data

### UX-001 — Matchday visual truth
**Status: PARTIAL / device QA open.**  
**Required:** pitch and lineup always reflect active participants; visible cautions, dismissals, injuries, queued substitutions, reduced player count, extra time, shoot-out and abandonment. No persistent provenance badges in normal gameplay.  
**Tests:** screenshots/interaction checklist for each incident at small and large font sizes.

### UX-002 — Navigation and Android Back
**Status: PARTIAL.**  
**Required:** all screens have contextual return paths; Android Back preserves active match and pending decision; no silent commit/abandonment; controls fit small screens without hiding functions.  
**Tests:** navigation graph traversal, deep links/entry points, active-match restoration and back-stack tests.

### UX-003 — Tactical agency
**Status: PARTIAL.**  
**Required:** quick changes during open play, full board at pauses, queued substitutions, legal execution and visible consequences. Add player-specific instructions and presets only after core integration.  
**Tests:** tactic change alters next generated events and AI response; queued substitution does not alter active lineup before execution.

### DATA-001 — Bundled global database
**Status: BLOCKED.**  
**Required:** add exact validated archive (SHA-256 `a1f599f1a25cbba1c1e89e0bf434fe6d4321301fb497db26dc093385fd50527d`) as a packaged asset or a supported split asset delivery; verify APK contains it and first launch imports it exactly once. Manual import remains fallback.  
**Tests:** APK asset inspection, first launch, offline restart, update migration and corrupt/missing asset fallback.

### DATA-002 — Global competition authenticity
**Status: PARTIAL / source-blocked.**  
**Required:** do not call generated country cohorts official divisions. Acquire trustworthy club-division-season mapping before enabling official league identity. Preserve source/license/timestamp/confidence internally; no permanent provenance badges in ordinary gameplay.

### PLATFORM-001 — Physical device QA
**Status: BLOCKED.**  
**Required:** real-device installation, clean start/import, career creation, squad/tactics, live match, pause/resume, substitution, dismissal, injury, shoot-out, save/load, Android Back, rotation/background/foreground, low-memory and accessibility checks.

### ARCH-001 — Modularisation
**Status: OPEN.**  
**Required:** extract incrementally by domain ownership and UI responsibility. No large rewrite. Each extraction must preserve navigation, save compatibility and regression tests.

## 5. Delivery order and exit criteria

1. **P0-A:** typed match participants/events and deterministic shared match core.
2. **P0-B:** integrate live and fast-forward modes; pass same-seed parity tests.
3. **P0-C:** complete substitutions, injuries, discipline, abandonment and shoot-out.
4. **P1-A:** idempotent post-match commit and competition profile ownership.
5. **P1-B:** civil calendar and career/world consequences.
6. **P1-C:** UX integration and incremental modularisation.
7. **DATA:** bundle exact database archive and verify first launch.
8. **QA:** full automated regression, Android build, APK inspection and physical-device acceptance.

Do not begin broad P2 feature expansion until P0 is closed. Do not merge to `main` without explicit user approval.

## 6. Evidence and known constraints

- Last confirmed Android CI: run #506, success, commit `2c3b6898d5748f2a272362c7293662cc013f4e4d`; unit tests and debug APK build passed.
- PR #13 remains open; no merge to `main`.
- The reviewed v26 archive is not yet packaged inside the APK. Manual import is the working path.
- Global non-Brazilian competitions are simulated by country/reputation because source data does not provide reliable division mapping.
- No physical-device QA is claimed.
- Batch and live match engines remain separate until MATCH-001 is closed.

## 7. Latest implementation checkpoint

- 2026-12-23, commits `9b2275a2b96a6ee59d334745ace2ce0364a416df` through `bbf25e21fd2c7561cb16ad2e7a6926be4ede040a`: batch simulation now creates one seeded random stream per fixture instead of calling global `Random` independently. An explicit `MatchContext.seed` can be supplied; otherwise a stable fallback seed is derived from club, opponent, career day, opponent strength and venue context. Poisson score sampling, statistics, discipline, injuries, player fitness and event minutes all consume the same stream.
- Added unit tests for reproducibility with an explicit seed and with the deterministic fallback seed. A code-diff review caught and corrected the Poisson helper signature before claiming validation.
- This is a prerequisite for MATCH-001, **not** batch/live unification. The two engines still use different event models and state transitions.
- CI run #511 was triggered for the preceding head `eac529c52e270e654b063e001742e8fcdc8eb67a`; it does not validate the corrected latest head. A new run for `bbf25e21fd2c7561cb16ad2e7a6926be4ede040a` remains pending/unobserved. Run #506 validates only the older baseline.

## 8. Change log

- 2026-12-23: initial consolidated traceability matrix created from current branch code, architecture contract, match-context specification, conflict review, README and PR #13 evidence.
- 2026-12-23: deterministic seeded randomness added to the batch engine; tests added; CI pending.
