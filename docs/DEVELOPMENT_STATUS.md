# Football Intelligence — Development Status

Last reviewed: 2026-12-23
Active work branch: beta-reactive-match-engine
Pull request: #13 (open; not merged into main)

## Implemented in the current development cycle

- Corrected club-relative match score mapping into home/away fixture scores.
- Persisted active match minute, score, red cards, random seed and event feed in the career save.
- Restored interrupted matches with an explicit resume action.
- Added home/away score regression tests.
- Made transfer listings and free-agent market exhaustion persistent instead of respawning demo listings after the last item is used.
- Updated cash, transfer expenses and monthly wage commitments when signing players; updated payroll and lineup when selling players.
- Prevented selling players who are currently on loan.
- Connected player contracts and loan durations to calendar progression; expired players leave the squad, expired loans return to parent clubs, and wage commitments are adjusted.
- Connected matchday finances to completed fixtures: home gate revenue, away travel/operating costs and weekly payroll.
- Connected league results to career W-D-L, points and goals aggregates, with duplicate-result protection.
- Connected rival, press, integrity and manager systems to calendar progression rather than independent manual week buttons.
- Made manager job acceptance create a new club context, squad and schedule instead of retaining the previous club's squad and fixtures.
- Added manager contract renewal near expiry, subject to board confidence.
- Added career division tracking, season completion, promotion/relegation and next-season fixture generation.
- Added a persistent prompt stack for product and game-design iteration.
- Added a backup career-save snapshot and fallback recovery when the primary save cannot be decoded.
- Added a persistent weekly training plan with technical, balanced, physical, youth and recovery focuses; intensity trades development against fitness recovery.
- Connected training-center level, player age and potential to deterministic weekly development, with injured players protected from training load.
- Added live and post-match statistics for shots, shots on target, possession, corners and fouls; these statistics survive interrupted-match recovery.
- Added substitution participant tracking so both outgoing and incoming players receive correct appearance and event credit.
- Added a paid youth scouting flow with an eight-player academy cap, professional promotion from age 16, contract/payroll creation, and release actions to free academy capacity.
- Connected senior and youth aging to the career-year calendar; academy and senior prospects develop through the weekly plan and facility levels.
- Added formation-fit scoring to the live match engine: goalkeeper, defensive, midfield and forward balance now affect attacking efficiency and opponent chance quality.
- Added a formation-aware automatic lineup optimizer for 4-3-3, 4-2-3-1 and other supported line structures; empty or partially invalid lineups are normalized without losing valid manual choices.
- Unified the 40% minimum fitness rule across lineup selection, match simulation, substitutions and player-stat settlement.
- Connected all four club facilities to gameplay: training center affects senior growth, academy level affects youth growth, medical level reduces injury risk, and pitch quality improves home control while reducing injury risk.
- Added per-player minutes to live match state and save recovery; outgoing starters, substitutes and dismissed players now accumulate distinct playing time, and post-match fitness loss scales with minutes played.
- Added idempotent player-stat settlement keyed to fixture identity and avoided persisting a finished live match as an intermediate state.
- Removed a duplicated imported-competition panel from the Liga screen and corrected the More navigation selected-state mapping; audited all assigned tab destinations against screen branches with no missing route cases.
- Separated the chronological next club fixture from the currently selected competition; the dashboard now opens the actual upcoming fixture and synchronizes the competition context before kickoff, with regression coverage.
- Reaplicou a suspensão por acúmulo a cada novo bloco de cinco cartões amarelos, em vez de suspender apenas na primeira ocorrência.
- Impediu que jogadores expulsos sejam selecionados como substitutos e que o banco entre automaticamente em campo se todos os titulares forem expulsos.
- Corrigiu a regra simplificada da Série A para rebaixar os quatro últimos colocados (17º ao 20º), com teste de fronteira entre 16º e 17º.
- Fez a competição selecionada desempatar partidas do mesmo matchday sem permitir que o jogador ignore um compromisso cronologicamente anterior.
- Adicionou um teste integrado de temporada completa, cobrindo liga, progressão da copa, calendário e início da temporada seguinte.
- Extraiu o codec JSON do estado de carreira e isolou a política de recuperação do backup; testes cobrem round-trip de carreira/partida ativa e fallback de save.
- Moved career JSON serialization and SharedPreferences writes off the main thread, with a mutex that preserves snapshot order during rapid match updates.
- Corrected the red-card advantage direction and made offensive/defensive tactical approaches trade attacking output against opponent threat; formation and scoring now recognize common Portuguese and English position aliases.
- Centralized player-position classification across squad filters, automatic lineup selection, formation fit and match scoring; English and Portuguese abbreviations now share one vocabulary.
- Added post-match penalty-shootout feedback so a drawn cup tie clearly reports which club advanced.

# Current beta validation — 23 December 2026

**Branch:** `beta-reactive-match-engine`  
**Head:** `77f2b3d61bc5b5f3fccf27254b6ea95f7865a51a`  
**PR:** [#13](https://github.com/Phenri97/football-intelligence/pull/13) — open, not merged  
**CI:** [run 51245911195](https://github.com/Phenri97/football-intelligence/actions/runs/51245911195) — career simulation tests, debug APK build and artifact upload all passed.

## Matchday alert iteration

- Added compact, dismissible in-match alerts for goals, dismissals, injuries, substitutions, yellow cards, penalty decisions and major chances.
- Home/away event labels account for whether the managed club is playing at home or away.
- Alert surface offers a shortcut into the tactical pause; formation and tactical-approach changes produce immediate feedback.
- Restored matches initialize the last-seen event key from saved match history, avoiding replay of an old event alert after relaunch.
- APK artifact from the successful run: `football-intelligence-alpha-debug` (16,851,362 bytes).
- Manual device QA, small-screen visual QA and accessibility-size checks remain outstanding.

## Current known next steps

1. Validate match alert timing and readability on physical Android devices, including away fixtures and fast simulation.
2. Extend automated coverage around match-event presentation and tactical/substitution feedback where practical.
3. Continue simplifying the matchday command surface without hiding live match controls.
4. Keep PR #13 open until review; do not merge to `main` without explicit authorization.

# Official Copa do Brasil 2027 integration

**Status (beta branch): core career integration implemented; device/CI validation pending.** New careers now receive a distinct `brazil_cup_2027` competition in the same persisted career-fixture stream. The existing `cup` remains explicitly the simulated Copa da Divisão.

## Verified CBF format

Primary source: [CBF — Regulamento Específico da Copa do Brasil 2027 (REC)](https://stcbfsiteprdimgbrs.blob.core.windows.net/img-site/cdn/REC_Copa_do_Brasil_2027_2b7fe1f8f7.pdf), dated 10 December 2026.

- 128 clubs participate.
- Entry distribution: 40 clubs enter in phase 1, 60 in phase 2, eight in phase 3, and the 20 Série A clubs in phase 5.
- The six clubs qualified through the regional/national criteria plus two Série B clubs enter in phase 3.
- Phases 1–4 and the final (phase 9) are single matches. Phases 5–8 are two-legged ties.
- In single-match phases, a draw is decided by penalties.
- In two-legged phases, qualification is decided by points earned across the tie, then aggregate goal difference, then penalties.
- Yellow-card accumulation resets after phases 4 and 7, but an already-triggered third-yellow or red-card suspension remains active.
- Net gate receipts are split 60/40 between home and away clubs in phases 1–4; the home club retains the gate in phases 5–8; the final gate belongs to the CBF.

## Implemented career integration

- Added a distinct `brazil_cup_2027` competition; the existing `cup` remains the simulated Copa da Divisão.
- New career creation reads the 128-club entry catalog and starts the managed club at its declared entry phase. Non-qualified clubs do not receive an invented entry; their tournament is simulated to completion.
- Rival ties are simulated deterministically. The managed club's tie remains playable, and the next phase is generated only after all ties in the current phase are resolved.
- Persisted bracket state reuses `CareerFixture` fields (`tieId`, `leg`, `tieWinner`, scores and penalties), preserving compatibility with existing JSON saves.
- Phases 1–4 and 9 use single matches; phases 5–8 use two legs. The live engine carries first-leg aggregate goals into the second leg so extra time and penalties are considered only when the aggregate remains level.
- Interrupted matches persist the actual phase, period minute, extra-time state, substitutions and pending requests, penalty score/history, lineup, events, player minutes and aggregate score. This also fixes interrupted extra-time and penalty resumption generally.
- Added the competition selector, calendar display, knockout kickoff behavior, season-completion checks and season-history outcome selection.
- Applied CBF net-gate sharing by phase: 60/40 in phases 1–4, home club retains net gate in phases 5–8, and the final gate is not credited to either club. Away-team revenue uses the opponent home-ground estimate; match reports show gross gate, net share and stadium/travel costs.
- Added Copa do Brasil-only yellow-card and suspension counters. A third yellow or red card creates a competition-specific suspension; accumulated yellow cards reset after phases 4 and 7 while triggered suspensions remain. These counters are persisted separately from league discipline.
- Added regression tests for entry-phase placement, non-qualified clubs, single-match penalties, two-leg advancement, aggregate-aware extra time and save round-tripping.

## Remaining integration requirements

1. Implement CBF card accumulation resets after phases 4 and 7, preserving suspensions already triggered.
2. Validate all entry lists and competition rule details against the current CBF source before release; generated pairings and results remain simulations, not the official draw.
3. Expand full-season progression, transfer eligibility and cross-competition suspension regression tests.
4. Add save-version migration and instrumentation coverage for process recreation and interrupted second-leg matches.

## Important boundary

The official REC defines the competition format and participants, but not every draw pairing in the participant annex. Any generated pairings must be described as simulated, not official. The current entry list remains subject to confirmation of participation and licensing, as noted in the data source.

## Validation

The GitHub Actions workflow runs:
1. `:app:testDebugUnitTest`
2. `:app:assembleDebug`
3. Uploads the debug APK artifact.

Latest verified run before the Copa do Brasil career-integration commits: GitHub Actions run `51212307945`, commit `44172bd9a0cf8f1194280fb93ffe49d2fee68cb2` — unit tests passed, debug APK compiled and artifact `football-intelligence-alpha-debug` uploaded. The newer beta commits have not yet been validated by a matching CI run. Do not treat unit tests and APK compilation as proof of full device QA.

## Known scope and limitations

- Promotion/relegation rules are intentionally simplified career-mode rules, not a claim to reproduce every official competition regulation.
- Serie D grouping and generated club/player strengths remain explicitly simulated where verified competition data is unavailable.
- Stadium capacities are gameplay estimates, not verified real-world capacities.
- The current save format is JSON in SharedPreferences with a one-version backup fallback; a formal versioned migration framework and multi-slot save manager remain future work.
- The match engine is incremental and offline; formation fit is currently line-balance based, while detailed role familiarity, player attributes, tactical previews and match-balance tuning still need longer season playtests.
- The main Compose activity remains large and should be decomposed into screen-level composables and view models without changing behavior.
- The UI and core flows still need hands-on device testing for lifecycle, navigation, accessibility, small screens and performance.
- The season archive currently retains the last 30 season summaries; detailed player biographies and continental qualification paths remain future work.

## Next development priorities

1. Complete CBF card-reset and phase-specific gate-sharing rules for the 2027 Copa do Brasil.
2. Validate the integrated bracket, second-leg aggregate flow, save recovery and navigation through CI and hands-on Android QA.
3. Add instrumentation/UI tests for lifecycle restoration and the Android SharedPreferences adapter.
4. Refactor MainActivity into screen-level UI modules and isolate state orchestration from composables.
5. Expand the career archive with player biographies, club records and manager milestones.
6. Expand tactical fit into role familiarity, player-specific attributes and deeper post-match analytics.
7. Complete contract, loan and manager-contract edge cases.
8. Improve market AI with squad needs, budget constraints, competing bids and transfer windows.
9. Add accessibility and UI automation.
10. Produce a release candidate only after the above critical journeys pass on a real Android device.

## Release gate

The project is not considered finished until:
- A new career can be created and saved.
- The player can complete a full league and cup journey.
- Interrupted matches resume without losing state or applying consequences twice.
- Home and away results update standings correctly.
- Finances, wages, transfers, loans, injuries, suspensions and contracts stay consistent.
- A season can finish and the next season reflects promotion/relegation correctly.
- A career can be closed/reopened without losing its state.
- Critical tests and the Android build pass.
- Manual device QA finds no release-blocking navigation, lifecycle or gameplay defects.
## Match alert correctness and batching — latest beta iteration

- Corrected event labels to follow the managed club, not the venue: `GOAL_HOME`, `RED_HOME`, `PENALTY_HOME`, `YELLOW_HOME` and `CHANCE_HOME` refer to the user's club even when it plays away.
- Added a domain-level event headline formatter and ordered batch formatter so multiple important events appended in one simulation tick are all surfaced.
- Added regression tests for club-relative goal/dismissal labels, injury/substitution/card/penalty/chance categories, ignored low-priority events and ordered multi-event batches.
- The UI now tracks the count of processed events rather than only the last event key; a new match resets the counter, and restored matches begin at the saved event count.
- CI for the new code is pending; do not treat this iteration as validated until the matching head run completes.
## Penalty alert precision and CI recovery

- In-match penalties are labeled by the beneficiary team; penalty-shootout decisions remain a separate alert category.
- Android CI now interrupts a Gradle test or APK build command after 9 minutes and retries that task up to three times only for timeout exit code 124. Non-timeout failures are surfaced immediately.
- The build job has a 35-minute overall ceiling. This is bounded recovery for Gradle tasks, not an always-on watchdog for every GitHub infrastructure step or for assistant work between chat turns.
- Validation for this workflow and alert-label update is running on the current beta PR head.

## Seven-persona structural review — grouped beta package

- Added `docs/SEVEN_PERSONA_PRODUCT_AUDIT.md` with seven role-based reviews, critical findings, implemented changes, remaining audit backlog, and validation policy.
- Career-only operations (retirement, sale, renewal, recruitment, loan signing, transfer-bid decisions, youth administration, facility upgrades, and calendar advancement) are now blocked or deferred while a live match is active. Player-profile sale/retirement controls and incoming-bid popups are hidden until the match ends.
- The tactical board now uses the shared formation model; 4-2-3-1 is rendered as 4 defenders, 5 midfielders and 1 striker rather than dropping the final line. It renders explicit ordered slots, OVR/strength and energy, drag-and-drop and tap-to-swap, and click-to-replace from the squad list. Live replacements use the existing legal substitution engine.
- Home and post-match views now share a structured, compact match-report panel instead of displaying the raw report string in two unrelated layouts.
- Substitution menus show OVR and energy to improve selection context.
- Automated regression coverage was added for career-action isolation and formation slot counts. This package is intentionally batched; CI/build and manual Android UX validation remain pending until the package is complete.

## Additional match-state consistency pass

- Career-week progression, weekly training, manager-offer generation/rejection/renewal, board review, season rollover, and facility/youth operations now refuse to mutate career state while a match is active.
- The manager-career and weekly-system guards have regression tests alongside the transfer and squad-action guards.
- A substitution-window edge case was corrected: reaching the maximum number of windows no longer permits a fresh stoppage to open an extra window; multiple changes within the already-counted same stoppage remain legal.
- The live-match event card now shows a short recent-event feed rather than reprinting the previous full match report while play is paused.
