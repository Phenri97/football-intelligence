# Domain Architecture & Integration Contract — Football Intelligence

**Status:** active implementation contract  
**Branch:** `beta-reactive-match-engine`  
**Last reviewed:** 23 December 2026

This document consolidates product, football-domain, UX, AI, data and QA decisions into one integration contract. It is not a replacement for the detailed match laws or competition regulations; it defines where those rules live and how systems exchange state.

## 1. Product invariant

The game has one persistent football world and one authoritative reality per match. The interface, AI, statistics, reports, calendar, competition tables and finances are projections or consumers of domain state. They must not invent independent versions of a result, lineup, player availability or competition rule.

A feature is not complete because its screen or notification exists. It is complete when its rule, state transition, UI, AI response, persistence and career/competition consequences agree.

## 2. Context boundaries

| Context | Owns | Must not own |
|---|---|---|
| Career | manager identity, career lifecycle, appointments, objectives | live match event resolution |
| World simulation | clubs, players, contracts, staff, autonomous rival actions | user-facing match clock |
| Club management | budget, payroll, facilities, stadium, youth | match referee decisions |
| Player lifecycle | fitness, morale, development, injuries, discipline, contracts | UI presentation strings |
| Calendar | civil dates, fixtures, training, windows, deadlines, recovery | invented match outcomes |
| Competition | participants, standings, fixtures, tie progression, competition decisions | minute-by-minute player events |
| Match | phase, clock, participants, score, events, tactical state | career transfer mutations |
| Match rules | versioned competition-specific match laws | composable/UI conditionals |
| Tactics | formation, roles, team instructions, tactical plans | direct substitution execution |
| Substitutions | eligibility, limits, windows, queued requests and execution | independent UI lineup edits |
| Match reporting | structured report projected from event ledger | generating a second simulation |
| Persistence | save/load, migration, recovery and idempotency | business rules |
| Presentation/navigation | contextual screens and actions | authoritative football calculations |

## 3. Authoritative ownership

### 3.1 Match state

The match domain owns:
- typed phase and legal transition;
- match clock and added-time policy;
- both teams' registered participants;
- each participant's on-field / temporarily-off-field / substituted / dismissed / unable-to-continue state;
- score, cards, injuries, substitutions and shoot-out history;
- tactical changes and pending incidents;
- deterministic seed and event cursor.

The existing persisted string phase must remain readable during migration. New typed phase values are introduced additively, then adapters convert old saves. Never reinterpret an old save by guessing a phase from the displayed minute.

### 3.2 Competition rules

A fixture snapshots a versioned `CompetitionMatchRules` profile at kickoff. The profile must eventually cover:
- substitution count and opportunities;
- extra-time allowance;
- concussion substitution policy;
- return substitutions where allowed;
- tie resolution, away goals and shoot-out;
- minimum player and abandonment handling;
- replay, forfeit and administrative decisions.

League table points/tie-breakers stay in competition standings rules. They are not mixed into match rules.

### 3.3 Player participation

The season player record remains the career identity and long-term statistics. Match participation is a separate match-scoped record. A player can be injured, suspended or registered in the season model while their match participation is independently tracked.

The first additive implementation is in `MatchIntegrity.kt`. It defines typed phases, team sides, participation, competition match rules, symmetric discipline, player-count evaluation and a shoot-out order helper. It does not yet replace the current `LiveMatchState`; integration remains a required next step.

## 4. Event contract

Every event should eventually use a typed record with:
- stable event ID;
- match ID and monotonic sequence;
- minute and phase;
- team side (managed/opponent) separate from venue side (home/away);
- event kind;
- primary and secondary player IDs;
- structured payload;
- state-transition reference;
- visibility class (informational/blocking);
- creation and resolution status.

Do not rely on English/Portuguese description strings for logic. Strings are rendered from structured event data.

### Informational events
Goals, ordinary chances, corners, commentary and opponent tactical notes may be dismissed from the visual alert without removing the event from history.

### Blocking incidents
A medical assessment, a required goalkeeper/lineup decision, unresolved substitution conflict or competition ruling remains pending until resolved. Restoring the app must restore the pending decision without replaying already-seen informational alerts.

## 5. Match flow and decision ownership

1. **Selection:** validate registered squad, availability, formation and competition profile.
2. **Pre-match:** snapshot tactics, participants, rules and random seed.
3. **Live play:** advance one simulation tick; emit events; apply state transitions.
4. **Stoppage:** revalidate queued substitutions and pending incidents.
5. **Interval:** allow permitted tactical and substitution changes without spending a regulation-time window when the rules say so.
6. **Extra time:** use the snapshotted competition profile.
7. **Shoot-out:** equalise eligible numbers, use each eligible player once before repeating, exclude dismissed players and apply goalkeeper exceptions from the relevant law.
8. **Abandonment:** preserve snapshot and transition to competition decision; do not invent a universal score.
9. **Post-match:** project report and player statistics from the event ledger.
10. **Commit:** idempotently apply fixture result, standings/bracket, finances, discipline, recovery and career consequences.

## 6. Simulation modes

Quick simulation and live simulation must share the same domain model, rules profile, seeded event generator and state reducer.

- Live mode advances one tick and renders each relevant event.
- Fast mode advances multiple ticks without rendering every intermediate state.
- Both modes must produce the same authoritative event schema and consequences for the same seed and inputs.
- A quick-sim UI may summarise events; it may not use a separate rules universe.

The current `MatchEngine.play` and `ReactiveMatchEngine.advance` remain separate legacy paths. Unification is not claimed complete.

## 7. Tactical and substitution contract

- Formation, roles and team instructions are tactical intent.
- A substitution is a request until validated and executed.
- Open-play request: queue it; do not mutate the active eleven.
- Legal stoppage: revalidate outgoing player, incoming player, participation, rules limits and window.
- Dismissal: remove the player immediately; never silently insert a replacement.
- Injury: distinguish assessment/treatment from unable-to-continue.
- After a red card, the user chooses a reshaping plan; a safe default may be offered but must be visible and reversible.
- If the active team falls below the minimum, stop normal play and request the competition-level decision.

## 8. Data and immersion

Source, license, timestamp and confidence remain in internal provenance metadata and dedicated data-detail views. Do not place persistent simulated/community/official badges in ordinary player rows, pitch, transfer lists or match reports. Do not represent game ratings or generated values as official real-world statistics.

The global database is a source for career creation, rosters, club identity and transfer discovery. Imported/community, official, estimated and simulated content must retain their provenance internally. The player experiences a coherent football world rather than a provenance dashboard.

Club visual identity is also domain data: the imported primary/secondary colors, crest and home kit are resolved once from the selected database club and consumed by the application theme, match presentation, club profile and tactical pitch. Missing image files use graceful fallbacks; the interface must not replace an available crest with an initial-letter badge. Legacy imported database JSON without color metadata is versioned and prompts a one-time ZIP refresh.

## 9. UX and navigation contract

- Primary navigation remains compact: Home, Squad, Tactics, Market, More.
- Match mode temporarily prioritises the score/clock, player count, pitch, recent events and contextual actions.
- A full tactical editor is progressive-disclosure; quick tactical changes remain available where the engine supports them.
- Informational alerts are dismissible; mandatory decisions are not.
- All actions have explicit enabled/disabled reasons and a clear return path.
- Android Back must preserve a live match and navigate contextually, never silently commit or abandon it.
- Avoid duplicate large cards and repeated explanatory copy; do not hide functionality to reduce density.

## 10. Career clock and scheduling

The career calendar uses civil dates and explicit scheduled events. Match clock is separate from career time. Contracts, loans, injuries, training, transfer windows and deadlines derive from the calendar service, not independent 30/360 counters. Migration must preserve existing save semantics and record the migration version.

## 11. Integration sequence

### Gate 0 — Baseline and compatibility
- Capture current branch head, test baseline and save schema.
- Keep old saves readable.
- Preserve existing competition, market and UI functionality.

### Gate 1 — Match integrity foundation
- Integrate `MatchIntegrity.kt` into live state through a compatibility adapter.
- Add opponent participant roster and symmetric cards.
- Make injury transitions update participation.
- Enforce minimum player count and competition decision state.
- Validate pending substitutions after every incident.
- Add persistence and recovery tests.

### Gate 2 — Rules and shoot-out
- Snapshot competition rules per fixture.
- Move substitution limits out of hardcoded engine constants.
- Complete alternating shoot-out and equalised eligible-player logic.
- Add law-specific goalkeeper and dismissal cases.

### Gate 3 — Shared simulation
- Extract seeded match event generator and reducer.
- Make quick simulation fast-forward the shared model.
- Remove duplicated event/statistics mutation.
- Add same-seed parity tests.

### Gate 4 — Reports and world integration
- Persist structured match report from event ledger.
- Project player ratings, cards, injuries, minutes, tactics and timeline.
- Apply competition and finance effects once, idempotently.
- Connect rival/world simulation and calendar consequences.

### Gate 5 — UX, modularity and QA
- Connect every incident to UI and legal decisions.
- Extract screen/view-model responsibilities incrementally.
- Validate small screens, large fonts, landscape, accessibility and Android Back.
- Run full unit tests, Android build, APK artifact and device QA.

## 12. Non-negotiable regression gates

- No player belongs to two teams in one match.
- No dismissed or substituted player can re-enter unless the snapshotted rules explicitly allow it.
- A team below the minimum cannot continue normal play.
- Both teams use symmetric discipline and injury semantics.
- A queued substitution cannot bypass a red card, injury, player eligibility or rules limit.
- No new substitution window is created after the limit.
- Shoot-out kick order does not repeat a player before all eligible players have kicked.
- Same seed and same inputs are reproducible.
- Restored match preserves phase, event cursor, incidents, lineup, player count and pending requests.
- Final fixture, table, bracket, report and finances commit exactly once.
- Career calendar cannot advance during a live match.
- Existing saves remain readable.

## 13. Current implementation status (honest baseline)

Implemented in this pass:
- Additive typed match integrity primitives in `MatchIntegrity.kt`.
- Unit tests for minimum player count, temporary off-field count, symmetric second-yellow dismissal, duplicate participant rejection, shoot-out kicker order and equalisation.

Not yet integrated:
- Existing `LiveMatchState` does not yet own the typed participant roster.
- Existing `ReactiveMatchEngine` still uses legacy string phases and asymmetric event generation.
- Existing `MatchEngine.play` remains a separate batch simulation.
- Competition fixtures do not yet snapshot the new rules profile.
- The new helpers do not yet change the current match UI or save schema.

No full build, CI pass, APK artifact or device QA is claimed in this document.

## Implementation checkpoint — global database and live match integrity

- The career selector now merges the imported v26 club universe with the Brazilian career catalogue and supports name/country search. Imported clubs outside Brazil start a local double round-robin using up to 20 clubs from the same country, prioritized by the source reputation field. The source does not map each club reliably to a national division, so this competition is explicitly labelled simulated rather than claiming official division membership. The Brazilian competition path remains on its Brazilian competition model.
- Global career setup imports the selected club's roster and stadium capacity, builds same-country rivals, persists the global league membership, and preserves that league across season rollover. Rival clubs hydrate their player squads from the local database after save restoration, rather than serializing the full global player universe into every save.
- LiveMatchState now snapshots CompetitionMatchRules; substitution counts/windows and minimum-player checks use that snapshot with legacy-safe defaults.
- LiveMatchIntegrityAdapter evaluates both teams from the actual live lineup, cards, substitutions and injury events. The live engine now records opponent player identities, opponent cautions/second cautions, dismissals and injuries symmetrically. An injured managed player is excluded from play but remains a replaceable slot until a legal substitution.
- When either team falls below the configured minimum, the match enters ABANDONED, stops, and does not write the partial score to the league table. It is reported as awaiting the competition's administrative decision; the fixture remains unplayed. This deliberately avoids inventing a universal forfeit/replay rule.
- New live integrity fields and competition rule snapshots are serialized with defaults, preserving older saves.
- Tests added for imported global league schedules, global career fixture setup, both-team integrity counts, injured-player replacement, competition-specific substitution limits and save round-tripping.
- The exact reviewed v26 ZIP is still not bundled under app/src/main/assets/: the connector can commit text blobs but cannot transfer the 31.5 MB local binary directly in this workflow. Manual ZIP import and persistent local storage remain functional. Do not claim automatic first-launch installation until that asset is actually packaged.
- The live and batch simulation engines still have separate event generators. Full shared-generator/reducer unification remains an explicit architectural gate, not silently considered complete.


## Implementation checkpoint — club identity and shared parallel events

- The v26 importer now reads the club `colors` array, persists primary/secondary colors and writes an identity metadata version. Existing imported JSON without that version is detected and prompts the user to refresh the ZIP once.
- The active club's dominant color now drives the Material theme's primary color and tinted dark surfaces; the secondary club color is used as the secondary accent.
- Imported crest PNGs now render in the career selector, dashboard/header, club profile, live match, round scoreboard and rival/job club rows. Initials remain only as a fallback when the pack has no crest.
- The tactical pitch uses the imported home-kit PNG for each player marker when available; the previous marker remains the fallback.
- Added `SeededMatchEventGenerator`, a fixture-seeded event source that returns typed events with stable fixture-scoped IDs and deterministic participant selection.
- `ParallelFixtureEngine` now sends its goal outcomes through `SeededMatchEventGenerator` and `MatchEventReducer`. The ledger and typed event history are persisted with the career save, fixing the previous omission of `parallelMatches` from save serialization.
- Live and batch engines are still legacy generators and remain the next integration gates. No full cross-mode parity is claimed.
- The v26 ZIP is still not bundled in the APK. A legacy install must re-import the same ZIP to refresh the new visual metadata.
- CI #544 failed on source corruption introduced by an automated token replacement in MainActivity; the affected Kotlin `toString()` calls were restored. Visual identity, parallel and live typed-event changes are awaiting a new complete CI run.


## Implementation checkpoint — country/division competitions and v27 data refresh (23/12/2026)

### Club selection and competition creation
- Career club selection now defaults to Brazil and provides compact country/division filters. Results are grouped alphabetically by localized country name and then division; club rows show roster completeness, imported player count and CBF RNC position when available.
- The database browser uses the same country/division grouping and exposes squad status, coach presence, club reputation and RNC metadata.
- Imported club records now resolve their level against the matching country league file. The resulting DatabaseTeam snapshot persists league name, division name/number, expected club count, single/double-round format, promotion/relegation places, group count and playoff count.
- Brazilian clubs use the 2027 A/B/C/D catalog rather than treating the community pack's internal level as a Brazilian national division. The v27 import also stores national_division and CBF RNC fields in the club TOML records.
- International and unclassified Brazilian careers are built only from the same country and same division/level. If the source has fewer than two clubs in that division, career creation is blocked with a clear message rather than mixing divisions or inventing participants.
- Imported league generation supports up to 48 clubs and honors the source's single- or double-round setting. The selected competition name, format, configured status and promotion/relegation places persist through save/restore and season rollover.
- Divisions with group/playoff structures are detected and explicitly labeled as simplified. Their group stage/playoffs are not yet reproduced; global promotion/relegation metadata is stored and displayed but automatic movement between divisions remains pending.
- The live match ledger fallback now initializes active players from the eligible roster when a legacy save has no explicit starting lineup. This addresses the deterministic seeded-goal regression in the earlier CI run; the new CI result is still required before validation.

### Base v27 (manual import)
- Created Base_Global_Brasfoot_2027_v27_atualizada_2026-12-23.zip, manifest version 2027.27, data cut 22/12/2026.
- Audit: 1,559 clubs, 1,559 squad CSVs, 43,605 player rows after two additions, and 446 blank-name rows retained for the existing fallback behavior.
- Added national division and CBF RNC metadata to 64 Brazilian club records; the local RNC extract contains 88 positions/points records (top 84 plus four additional clubs matching this pack). The RNC points remain a club-performance indicator; they do not replace player ratings or the game's estimated strength.
- Applied five identity-matched confirmed transfers: Eduardo (37), Carlos Eduardo (30) and Neto Moura (30) to Novorizontino; André Luis (32) to Vila Nova; Lucas Rian (26) to Náutico.
- Added Enzo Bizzotto (23, MF) to Náutico and Emerson Vagalume (27, MF) to Guarani with neutral provisional attributes because the sources did not publish the game's potential/traits.
- Sávio was already present at Santa Cruz in v26 and was not duplicated. Fernandinho (age discrepancy), Thiaguinho (origin mismatch), Marco Antônio (age discrepancy) and Lucas Barbosa (deal not yet officially announced at cut-off) remain in the pending movement ledger.
- Import schema version is now 3. Existing installations with older imported JSON must re-import the v27 ZIP to receive national division, RNC, roster and identity metadata.
- The v27 ZIP is not bundled in the APK; it is a manual import and persists locally. Do not claim automatic first-launch installation.

### Source references
- CBF RNC 2027 announcement: https://www.cbf.com.br/futebol-brasileiro/noticias/noticias/a/cbf-divulga-o-ranking-nacional-de-clubes-e-federacoes-de-2027-confira-a-posicao-do-seu-clube
- CBF RNC 2027 PDF: https://stcbfsiteprdimgbrs.blob.core.windows.net/img-site/cdn/RNC_2027_Masculino_Ranking_Nacional_dos_Clubes_4f2949c72a.pdf
- CBF Brasileirão 2027 technical council and registration rules (18/12/2026): https://www.cbf.com.br/futebol-brasileiro/noticias/campeonato-brasileiro-serie-a/a/conselho-tecnico-cbf-apresenta-novidades-do-brasileirao-de-2027
- Novorizontino — Carlos Eduardo (14/12/2026): https://ge.globo.com/google/amp/sp/tem-esporte/futebol/times/novorizontino/noticia/2026/12/14/novorizontino-contrata-o-atacante-carlos-eduardo-ex-mirassol-e-palmeiras.ghtml
- Novorizontino — Neto Moura (22/12/2026): https://ge.globo.com/sp/tem-esporte/futebol/times/novorizontino/noticia/2026/12/22/novorizontino-oficializa-a-contratacao-do-volante-neto-moura.ghtml
- Novorizontino — Eduardo (22/12/2026): https://ge.globo.com/sp/tem-esporte/futebol/times/novorizontino/noticia/2026/12/22/novorizontino-anuncia-a-contratacao-de-eduardo-ex-mirassol.ghtml
- Vila Nova — André Luís (17/12/2026): https://ge.globo.com/google/amp/go/futebol/times/vila-nova/noticia/2026/12/17/vila-nova-acerta-a-contratacao-do-centroavante-andre-luis.ghtml
- Náutico — Enzo Bizzotto and Lucas Rian (21/12/2026): https://www.diariodepernambuco.com.br/esportes-dp/nautico/2026/12/11732182-nautico-oficializa-as-contratacoes-do-volante-enzo-bizzotto-e-do-atacante-lucas-rian.html
- Guarani — Thiaguinho and Emerson Vagalume (15/12/2026): https://ge.globo.com/sp/campinas-e-regiao/futebol/times/guarani/noticia/2026/12/15/ex-corinthians-puxa-primeiros-anuncios-de-contratacoes-do-guarani-para-2027.ghtml
- Santa Cruz — Sávio and Fernandinho (18/12/2026): https://ge.globo.com/pe/futebol/times/santa-cruz/noticia/2026/12/18/santa-cruz-oficializa-contratacoes-do-lateral-savio-e-do-volante-fernandinho-para-2027.ghtml
