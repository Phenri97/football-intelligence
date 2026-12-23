# Conflict Sessions & Cross-System Review — Football Intelligence

**Review date:** 23 December 2026  
**Branch reviewed:** beta-reactive-match-engine  
**Review type:** adversarial product/design/domain/code consistency review  
**Scope:** product vision, match contexts, football laws, simulation engines, data model, UI, career and competition integration.  
**Important:** source-based review; findings are not claimed fixed. No merge to main is authorised.

## 1. Executive result

The product vision is coherent: an accessible football manager with a persistent world, deep tactical control, a living market and an offline match engine. The main risk is not lack of features; it is multiple partial interpretations of the same football event across the batch simulator, live simulator, player model, interface and competition layer.

Most important confirmed conflicts:

1. Two match simulation paths have different semantics: MatchEngine.play (batch result) and ReactiveMatchEngine.advance (live minute-by-minute).
2. Live discipline is asymmetric: the managed team has player-specific red/yellow events; opponent red cards are anonymous and there is no equivalent opponent player roster in LiveMatchState.
3. Live injuries are logged but do not create a complete in-match availability/medical state in the inspected ReactiveMatchEngine.
4. The seven-player minimum and match abandonment/forfeit/replay flow are not represented in the inspected live state machine.
5. Shoot-out logic does not implement the full alternating, unique-kicker and equal-number procedure.
6. Substitution limits are hardcoded in the live engine rather than resolved from a competition-specific match rules profile.
7. Match phase names in code do not match the new normative state vocabulary.
8. Data provenance is stored in a user-facing Player.sourceLabel; the product direction now says provenance must not appear as persistent badges/flags in normal gameplay.

These are structural issues. Adding more notifications or screens before resolving them would deepen inconsistency.

## 2. Conflict-session method

Each session represents an adversarial review between relevant product roles. A conflict is resolved only when there is one explicit domain rule, one authoritative source of state, one UI interpretation and a regression test.

### Session A — Product director vs mobile UX designer

**Question:** Should every system be visible all the time, or should the game show only information relevant to the current football situation?

**Conflict:** Feature completeness can create screen clutter; excessive simplification can hide meaningful decisions.

**Resolution:**
- Keep every system available, but reveal controls contextually.
- Match header, score, clock, active player count and current incident remain immediately visible.
- Full tactical editor appears at a tactical pause; quick approach/pressing controls remain available during play.
- Incident panels are transient and event-driven, not permanent cards.
- Mandatory decisions cannot be dismissed; informational alerts can.
- Use compact player rows and a pitch that reflects actual players, not decorative lineup slots.

**Acceptance:** no feature is removed to make the screen simpler; lower-frequency detail moves into contextual disclosure.

**Status:** product decision established; device-level UX validation remains open.

### Session B — Head coach vs referee/rules specialist

**Question:** Can the manager make a tactical change or substitution at any moment?

**Conflict:** managerial agency versus lawful execution.

**Resolution:**
- Tactical instructions and formation/role adjustments can be requested during open play if the simulation supports immediate tactical application.
- A substitution requested during open play is queued.
- It is executed only at a legal stoppage and after revalidation.
- A dismissed player is removed immediately and cannot be replaced.
- A player who cannot continue because of injury leaves; a normal replacement consumes the relevant allowance unless a competition-adopted special protocol applies.
- The interface distinguishes requested, queued, ready, validated and executed states.

**Acceptance:** no UI action can bypass the authoritative rules validator.

**Status:** partially implemented for ordinary substitutions; dismissal/injury edge cases and full competition profiles remain open.

### Session C — Referee vs match engine engineer

**Question:** What happens when cards and injuries reduce a team below seven players?

**Conflict:** current event-oriented implementation versus actual player-count rules.

**Evidence from code:** LiveMatchState stores aggregate red-card counts and events. ReactiveMatchEngine.advance removes named RED_HOME players from calculated active starters, but no seven-player continuation/abandonment decision appears in the inspected code. The opponent red event has no offender identity. Injury creates an INJURY event but does not, in the inspected live-engine path, transition the player into an unable-to-continue participation state.

**Resolution:**
- Introduce one authoritative match roster/participation service.
- Count actual eligible players, not just red-card totals.
- Distinguish temporary off-field treatment from permanent removal.
- Stop the match at the legally appropriate point when a team cannot continue with seven.
- Preserve the abandoned match snapshot and request a competition decision.
- The competition engine determines forfeit, replay or other outcome; do not hardcode a universal W.O. score.

**Acceptance:** scenarios with teams starting at 11, 10 or 9 players; dismissals and injuries; exactly seven; fewer than seven; temporary off-field exceptions.

**Status:** specification exists; implementation gap confirmed in inspected live engine.

### Session D — Performance analyst vs AI engineer

**Question:** Can the same match produce a different kind of event depending on whether it is quick-simulated or played live?

**Conflict:** two match engines currently model cards, injuries, goals and statistics differently.

**Evidence from code:**
- MatchEngine.play produces a completed result, random match statistics, event text and season-level injury/card changes.
- ReactiveMatchEngine.advance produces a live timeline, player-specific home events, aggregate red counts, live substitutions and match clock.
- The batch engine uses unseeded Random calls in the inspected implementation; the live engine uses a match seed.
- Batch injury/card effects are applied to player season data differently from the live path.

**Resolution:**
- Create shared domain rules and event semantics used by both modes.
- Quick simulation runs the same match model in accelerated mode, not a separate rules universe.
- Randomness is driven by a persisted match seed and deterministic event sequence.
- Both modes produce the same schema of match events, player participation, discipline, injuries and report data.
- Presentation can differ; football rules and outcome model cannot.

**Acceptance:** same seed, squads, tactics and rules profile produce equivalent authoritative outcomes whether animated minute-by-minute or fast-forwarded.

**Status:** conflict confirmed; architectural refactor required.

### Session E — Sporting director vs live-match controller

**Question:** Can career administration happen while the match is active?

**Conflict:** management actions versus match-state integrity.

**Resolution:** preserve the existing domain guard: transfers, renewals, training, youth, facilities, career advancement, board decisions and season rollover must be blocked or deferred during an active match. Viewing information may remain available, but no administrative mutation can alter the active match's registered squad or career clock.

**Acceptance:** every mutation path checks match state in the domain layer, not only by hiding a button.

**Status:** guards are documented as implemented; full tab-by-tab regression remains open.

### Session F — Data governance vs player experience

**Question:** Should players see badges saying whether each player or club is simulated, community sourced or official?

**Conflict:** data transparency versus immersive game presentation.

**Resolution (user product direction):**
- Do not show persistent provenance flags/badges in normal gameplay.
- Keep provenance, source, timestamp, license and confidence in internal metadata and dedicated data/source details.
- The player sees a coherent football world and ordinary football information.
- Do not falsify or invent factual claims. If the user opens a source detail, provide the explanation there.
- Ratings and values remain gameplay concepts; avoid presenting them as official real-world statistics.

**Acceptance:** no source badges in player rows, pitch, match header, transfer list or routine match report. Provenance remains auditable outside the main gameplay flow.

**Status:** product decision established; audit UI for Player.sourceLabel and all source labels.

### Session G — Competition designer vs transfer/season systems

**Question:** Can all competitions use the same substitutions, extra-time, shoot-out and abandonment rules?

**Conflict:** convenience of a global default versus competition-specific regulations.

**Resolution:**
- Each competition references a versioned match-rules profile.
- The profile includes squad list limits, substitution count, opportunities, half-time treatment, extra-time allowance, return substitutions, concussion protocol, tie resolution, shoot-out and abandonment/forfeit handling.
- Defaults are explicit fallback profiles for unconfigured competitions.
- A profile is snapshotted into the fixture at kickoff so later configuration changes cannot rewrite an active match.

**Acceptance:** a fixture's rules remain stable from kickoff to commit.

**Status:** required; current inspected ReactiveMatchEngine uses hardcoded five substitutions, three windows and a boolean extra-time allowance.

### Session H — QA engineer vs all product roles

**Question:** What does feature complete mean?

**Resolution:** a match event is complete only if it has:
1. valid football rule;
2. authoritative state transition;
3. visual reflection;
4. legal user options;
5. AI response where relevant;
6. persistent event and recovery;
7. statistics/report impact;
8. competition/career consequence.

A notification alone is never completion.

**Status:** acceptance contract established; implementation and tests outstanding.

---

## 3. Source-based implementation findings

### 3.1 Live match model

Inspected: app/src/main/java/com/footballintelligence/app/domain/ReactiveMatchEngine.kt.

Confirmed observations:
- LiveMatchEvent is a compact event record with minute, string kind, description and optional player names.
- LiveMatchState uses string phases and stores aggregate home/away red-card counts, event list, active lineup, pending substitutions, substitution counts, player minutes and match statistics.
- requestSubstitution and takePenaltyRound identify sent-off players from RED_HOME events only.
- RED_AWAY is created without a named opposing offender.
- YELLOW_HOME exists; a corresponding player-specific YELLOW_AWAY path was not present in the inspected event generation.
- A second-yellow dismissal is detected only in the managed team's yellow-card branch.
- The managed active lineup is filtered against RED_HOME events during advance; the player roster itself has no explicit in-match participation state in the inspected model.
- Injury is appended as an event; no in-match medical assessment or INJURED_UNABLE_TO_CONTINUE state is applied in this engine path.
- There is no fewer-than-seven guard or ABANDONED/AWAITING_COMPETITION_DECISION transition in the inspected advance path.
- The current engine applies the five-substitution/three-window model and a boolean extra-time allowance directly.
- The penalty routine resolves one kick for each side in one interaction and chooses shooters by rating order with modulo cycling. This does not enforce the Law 10 requirement that every eligible player takes a first kick before any player takes a second, and it does not implement the complete equalisation procedure.
- Shoot-out disciplinary events and goalkeeper-specific replacement rules are not represented in the inspected path.

### 3.2 Batch match model

Inspected: app/src/main/java/com/footballintelligence/app/domain/MatchEngine.kt.

Confirmed observations:
- The batch engine separately generates cards, red cards, injuries, substitution notes, statistics and a textual report.
- It applies season-level card/injury changes as part of a completed simulation, rather than producing the same event/participation lifecycle as the live engine.
- The inspected random calls are not driven by an explicit persisted match seed.
- It can generate event text about substitutions without executing the same interactive substitution state machine.

**Conflict:** fast simulation and live simulation are not yet two presentation modes over one authoritative match model.

### 3.3 Player and competition models

Inspected: app/src/main/java/com/footballintelligence/app/domain/AlphaGameState.kt.

Confirmed observations:
- Player stores season card totals, suspension matches, injury days and a sourceLabel defaulting to labels such as generated/simulated or community database.
- The player model does not expose a dedicated match participation/disciplinary state.
- CompetitionRules describes table points, tie-breakers, promotion/relegation and a summary string. It does not provide the complete match rules profile required by the new specification.
- Career date progression still uses a 30-day month / 360-day year approximation in advanceCalendarWeeks.

**Conflict:** the domain model is not yet expressive enough for all match and calendar rules specified in the product vision.

### 3.4 Existing UX and audit docs

- The compact UX spec supports a compact event alert, tactical-pause shortcut and a full tactical board at tactical pauses.
- The new match-context spec requires mandatory incidents to remain unresolved until a valid decision is made.
- These are compatible if alerts are classified as informational versus blocking incidents. The current single string alert is not enough to model that distinction robustly.
- The seven-persona audit explicitly lists injury after pending substitution, red card during pending window, extra-time substitution limits, shoot-out-only states and structured report persistence as remaining validation work.

---

## 4. Conflict register

Priority meanings:
- **P0:** can produce an invalid match, career or competition result.
- **P1:** materially breaks gameplay, immersion or tactical/AI consistency.
- **P2:** polish, clarity or future depth.

| ID | Conflict / gap | Priority | Resolution |
|---|---|---:|---|
| CF-001 | Batch and live engines have different match semantics | P0 | Shared MatchSimulation domain; fast-forward is accelerated live simulation |
| CF-002 | No authoritative participation states for every player | P0 | MatchRoster/PlayerParticipation model |
| CF-003 | No fewer-than-seven abandonment transition in inspected live engine | P0 | Player-count validator + abandonment + competition ruling |
| CF-004 | Opponent cards/dismissals lack player identity and symmetric state | P0 | Opponent roster and symmetric team event model |
| CF-005 | Shoot-out repeats kickers and resolves both sides in one interaction | P0 | Alternating kicks, unique eligible kicker order, equalisation |
| CF-006 | Substitution rules hardcoded instead of competition-profile driven | P0 | Versioned CompetitionMatchRules snapshot |
| CF-007 | Live injury is event-only in inspected engine | P0 | Medical incident and participation transition |
| CF-008 | Second-yellow logic is one-sided | P0 | Symmetric disciplinary service and linked events |
| CF-009 | String phases diverge from normative state vocabulary | P1 | Typed MatchPhase and explicit transition validator |
| CF-010 | Informational alert and mandatory decision share one alert model | P1 | MatchIncident with severity/blocking/resolution state |
| CF-011 | Player.sourceLabel encourages provenance badges in gameplay | P1 | Keep source metadata internal; remove persistent UI labels |
| CF-012 | CompetitionRules lacks match-specific rules | P1 | Separate league/competition rules from match rules profile |
| CF-013 | Batch simulation uses non-persisted randomness | P1 | Seeded deterministic simulation |
| CF-014 | Reports are partly text-oriented | P1 | Structured MatchReport derived from event ledger |
| CF-015 | Fixed stoppage-time values differ from real event-based stoppage | P2 | Keep as explicit game abstraction or model added-time causes; do not imply referee realism |
| CF-016 | Emergency formations are examples, not validated slot templates | P2 | Dynamic shape solver for N active players |
| CF-017 | Career clock uses 30/360 approximation | P1 | Civil date engine and event scheduler |
| CF-018 | Large MainActivity centralises unrelated contexts | P1 | Incremental screen/view-model extraction after domain boundaries |

---

## 5. Design decisions to prevent future contradictions

### 5.1 One source of truth per concept

- Match phase: MatchStateMachine.
- Player participation: MatchRoster.
- Discipline: DisciplinaryEngine.
- Injuries: MedicalIncidentEngine.
- Substitutions: SubstitutionManager.
- Competition-specific match rules: CompetitionMatchRules.
- Shoot-out: PenaltyShootoutEngine.
- Fixture outcome: CompetitionResolutionEngine.
- Match events: MatchEventLedger.
- Report: MatchReportProjector.
- Calendar: GameCalendarEngine.

UI composables must not recalculate player counts, substitution eligibility or match outcomes.

### 5.2 Shared match simulation

Both fast and live match modes call the same domain transition logic. Live mode advances one tick at a time; fast mode advances many ticks without rendering each one. Both use the same seed, event types, player state transitions, competition rules and final report.

### 5.3 Symmetric teams

Every relevant event identifies team, player, match side, phase, minute and consequence.

Home/away is venue. User/opponent is controller. Never conflate them. The engine must correctly handle the user's club playing away.

### 5.4 Incidents are not all alerts

Use two classes:
- **Informational:** goal, ordinary chance, tactical note. Can be dismissed without changing the event.
- **Blocking decision:** injury assessment, dismissal reorganisation, goalkeeper replacement, competition decision. Must remain pending until resolved or explicitly deferred where rules permit.

### 5.5 No provenance badges in normal gameplay

The source is metadata, not a gameplay status. It must not appear as a badge on every player or club. Preserve source details in a database/about-data view and internal records.

---

## 6. Prioritised implementation sequence

### P0-A — Stabilise authoritative match state
1. Define typed match phase and transition rules.
2. Add per-player participation state.
3. Add symmetric home/away player rosters.
4. Implement yellow, second-yellow and direct-red events symmetrically.
5. Implement injury assessment and unable-to-continue state.
6. Implement active player count and seven-player rule.
7. Implement abandoned match and competition decision.
8. Implement substitution revalidation against current roster and rules.
9. Correct penalty shoot-out procedure.

### P0-B — Unify simulation modes
1. Extract shared event generation and match transition rules.
2. Seed all random decisions and persist seed/cursor.
3. Make fast simulation use the same engine.
4. Derive stats and report from the same event ledger.
5. Add parity tests for fast and live modes.

### P1 — Connect competition, UX and career
1. Add versioned competition match rules.
2. Replace hardcoded substitution defaults with rule profiles.
3. Classify incidents as informational/blocking.
4. Reflect cards, injuries, dismissals, player count and tactical shape on pitch/lineup.
5. Persist structured match reports.
6. Connect abandonment/forfeit/replay to fixtures, tables and brackets.
7. Remove source badges from normal gameplay while retaining internal provenance.
8. Add calendar civil-date/event scheduler.

### P2 — Polish and expansion
1. Dynamic emergency formations for 10, 9 and fewer players.
2. Better contextual match atmosphere.
3. Accessibility and device QA.
4. Incremental MainActivity modularisation.
5. Seeded season-batch balance calibration.

Do not begin P2 polish while P0 match integrity remains unresolved.

---

## 7. Required conflict regression scenarios

1. User team receives a yellow, then the same player receives a second yellow.
2. Opponent receives a yellow, then second yellow.
3. Direct red to user and opponent players.
4. Pending substitution targets a player who is then dismissed.
5. Injury occurs while a substitution is queued.
6. Injury leaves team at seven; match continues if all other rules allow.
7. Injury or dismissal reduces team to six; match cannot resume after the ball goes out.
8. A team begins with ten and falls to six.
9. A player temporarily leaves for treatment under the applicable protocol; do not count as permanent removal.
10. Goalkeeper injury with an eligible goalkeeper substitute.
11. Goalkeeper injury with no substitution allowance.
12. Shoot-out with 11 versus 10 eligible players; equalise before first kick.
13. Shoot-out: all eligible players take one kick before anyone repeats.
14. Shoot-out red card: opponent removes one eligible player.
15. Shoot-out goalkeeper injury: apply only the permitted goalkeeper exception.
16. W.O. from failure to appear uses competition rules, not a universal score.
17. Abandoned match ordered to replay; old fixture and new fixture remain distinct.
18. Restore app after a dismissal but before tactical reorganisation; blocking incident remains pending.
19. Fast simulation and live simulation with same seed produce equivalent authoritative outcomes.
20. User club plays away; cards, goals, injuries and event ownership remain correct.
21. Match ends tied in a league game; no extra time or penalties unless competition rules require them.
22. Cup tie uses its actual resolution profile; aggregate and away-goal rules are not inferred from a generic knockout boolean.

---

## 8. Acceptance gate

A conflict is closed only when:
- the domain rule is explicit;
- the code has one authoritative implementation;
- the UI reflects the resulting state;
- the save can restore it;
- the competition consequences are correct;
- automated tests cover the edge case;
- the full Android build passes.

The review does not claim that the listed implementation gaps have been fixed. It establishes the order and acceptance criteria for doing so.

**Final product principle:** every screen, event, AI decision and competition result must describe the same match reality. If two parts of the game disagree about who is on the field, who is eligible, what phase is active or what result counts, the feature is not complete.


## 9. Official football-law references used in this review

- IFAB, Law 3 — The Players (2026/27): https://www.theifab.com/laws/latest/the-players/
- IFAB, Law 7 — The Duration of the Match (2026/27): https://www.theifab.com/laws/latest/the-duration-of-the-match/
- IFAB, Law 10 — Determining the Outcome of a Match (2026/27): https://www.theifab.com/laws/latest/determining-the-outcome-of-a-match/
- IFAB, Law changes 2026/27: https://www.theifab.com/law-changes/latest/

The seven-player rule includes exceptions for temporary dismissals and the specified one-minute periods off the field under the time-limited substitution and off-field treatment/assessment protocols. If a team is responsible for a match not continuing/being abandoned because it has fewer than seven, it will in principle forfeit, subject to competition regulations. An abandoned match is replayed unless competition rules or organisers determine otherwise.

For penalty shoot-outs, eligible players must take one kick before any player takes a second; teams must equalise numbers before the kicks; and a player sent off during the match is ineligible. A red card during the shoot-out requires the opposing team to reduce its number. Match cautions do not carry forward into the shoot-out. The goalkeeper replacement exception and other specific procedures must be implemented from Law 10 rather than inferred from ordinary substitution rules.


## 9. Consolidation implementation checkpoint

The first additive domain foundation has now been committed:
- `app/src/main/java/com/footballintelligence/app/domain/MatchIntegrity.kt`
- `app/src/test/java/com/footballintelligence/app/domain/MatchIntegrityTest.kt`

It introduces typed match phases, symmetric team-side identity, player participation states, a competition match-rules profile, a minimum-player evaluator, symmetric yellow/second-yellow/direct-red reducers, and shoot-out kicker-order/equalisation helpers.

This is a foundation, not a completed engine migration. The current `LiveMatchState` and `ReactiveMatchEngine` have not yet been switched to these types; the batch and live simulation paths remain separate. The implementation contract and staged migration are documented in `docs/DOMAIN_ARCHITECTURE_AND_INTEGRATION_PLAN.md`.

The new tests have been added but have not yet been executed in CI or a local Android build. The review remains open until integration and the full regression/build gates pass.
