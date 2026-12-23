# Shared Match Event Core — implementation checkpoint

**Branch:** `beta-reactive-match-engine`  
**Checkpoint:** 23 December 2026  
**Scope:** first additive slice of P0 shared simulation architecture.

## What was added

- `MatchSimulationInput`: immutable fixture snapshot with stable fixture/club IDs, seed, participant IDs, venue sides and a competition-rule snapshot.
- `MatchParticipant`: match-scoped identity. Display names are explicitly non-authoritative.
- `MatchEvent`: typed event envelope with stable event ID, monotonic sequence, minute, period, side, actor and related participant.
- `MatchLedgerState`: replay projection for score, cautions, dismissals, injuries, substitutions, event chronology and abandonment.
- `MatchEventReducer`: pure reducer with sequence/minute validation, participant/side validation, idempotent duplicate handling and replay support.
- `SeededMatchEventGenerator`: deterministic, mode-independent event selection from a fixture seed, tick, active participants and probability profile. Event IDs and sequence are fixture-scoped.
- The ledger initializes active participants from the immutable starter snapshot; dismissals and injuries remove players from active participation, and substitutions atomically replace the outgoing participant with an eligible incoming participant.
- Discipline hardening: a second-yellow event requires exactly one prior caution; two ordinary yellow events also dismiss the player. Participant events require an explicit side, and penalty outcomes require a kicker.
- Substitution rules are enforced in the ledger: total changes, distinct substitution windows, half-time windows, configured extra-time allowance and return-substitution eligibility.
- Unit tests cover replay, score/discipline projection, duplicate idempotency, sequence and minute rejection, side mismatch, penalty validation, injury replacement, substitution limits/windows, extra-time allowance, return-substitution rules and deterministic event generation.
- Batch, live and parallel simulations now generate goals, yellow cards, direct dismissals and injuries through the same seeded typed generator and reducer. Batch player discipline, suspension and injury effects are projected from the ledger; live commentary is an adapter over those typed events; parallel fixtures persist the same typed discipline/injury history.
- Live penalties, corners, fouls and some stoppage commentary still have legacy generation paths. Batch shot/possession/foul metrics and parallel shoot-outs also retain mode-specific calculations.
- Parallel rival fixtures persist their typed event history and ledger projection through the career save. Live matches persist their typed event history, ledger and commentary cursor.

## Important boundary

This is an **incremental shared event core, not yet the fully unified match engine**. All three modes share deterministic generation and reduction for goals, cautions, dismissals and injuries. Substitution events are reduced in live mode and parallel/batch player effects are projected where supported. Penalty/corner/foul generation, full match statistics, shoot-outs and final career effects are not yet fully unified. No full cross-mode event parity claim is made.

## Next integration slices

1. Move penalties, corners and fouls into the shared generator/reducer, retaining referee, tactical and venue inputs plus stoppage UX.
2. Unify remaining match statistics, player fatigue, shoot-outs and career/report effects as projections of typed events.
3. Add cross-mode same-seed parity, save/restore/replay and idempotent finalization tests.
4. Migrate remaining legacy string events additively; do not discard existing history.

## Acceptance constraints

- One fixture participant ID cannot represent two players or two sides.
- Event sequence and minute are monotonic; replay of an already applied event is a no-op.
- Venue side is not equivalent to managed/opponent identity.
- Dismissed/substituted participants cannot act again in the same fixture; injured participants can only be removed through a legal replacement flow.
- Competition substitution totals and windows are enforced from the fixture's rule snapshot.
- The event ledger becomes the source for score, discipline, injury, participation and match report projections.
- UI strings remain presentation only and never determine domain state.

## Validation — 23 December 2026

- Android Alpha Build CI #663 passed tests and debug APK for head `c3454ede0d84c8e5172f288d2c4701d0e912f504`; this includes live typed generation of cards, direct dismissals and injuries.
- Android Alpha Build CI #666 passed tests and debug APK for head `c9707623504ce849d71ee631b3513d6191d21694`; this includes batch discipline/injury projection and seeded regression coverage.
- CI #657 also passed for the preceding club grouping and Brasfoot v27 integration.
- Physical-device QA remains open.


- Android Alpha Build CI #513 passed for head `11ef226165d0c4396dbb03d8fa8f186b5e4dbcc5`.
- Android Alpha Build CI #526 passed tests and debug APK build for head `8500ba1e5564e31dbbb8cbd7573b7691aa987de9`.
- CI #544 exposed a Kotlin source corruption in the club-theme refactor. All 15 affected `toString()` calls were restored.
- The visual-identity changes, shared goal generation in batch/live/parallel modes, live typed-event bridge and save migrations are newer than #544. They await the next complete CI run.
- Physical-device QA remains open.
