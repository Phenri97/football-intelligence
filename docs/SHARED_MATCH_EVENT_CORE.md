# Shared Match Event Core — implementation checkpoint

**Branch:** `beta-reactive-match-engine`  
**Checkpoint:** 23 December 2026  
**Scope:** first additive slice of P0 shared simulation architecture.

## What was added

- `MatchSimulationInput`: immutable fixture snapshot with stable fixture/club IDs, seed, participant IDs, venue sides and a competition-rule snapshot.
- `MatchParticipant`: match-scoped identity. Display names are explicitly non-authoritative.
- `MatchEvent`: typed event envelope with stable event ID, monotonic sequence, minute, period, side, actor and related participant.
- `MatchLedgerState`: replay projection for score, cautions, dismissals, injuries, substitutions and abandonment.
- `MatchEventReducer`: pure reducer with sequence validation, participant/side validation, idempotent duplicate handling and replay support.
- The ledger initializes the active eleven from the immutable participant snapshot; dismissals and injuries remove players from active participation, and substitutions atomically replace the outgoing participant with an eligible incoming participant. Return substitutions are controlled by the snapshotted competition rules.
- Unit tests cover replay, score/discipline projection, duplicate idempotency, out-of-order rejection, side mismatch and substitution lifecycle.
- Reducer and test hardening after the first draft also verifies active-lineup projection and prevents dismissed/injured/substituted participants from acting again.

## Important boundary

This is a **domain foundation, not yet the shared match engine**. Existing `MatchEngine.play`, `ReactiveMatchEngine.advance` and parallel fixture simulation are not yet routed through this ledger. Existing live save schema and UI still use their compatibility models. No parity claim is made.

## Next integration slices

1. Add a seeded, fixture-scoped event source that produces typed events from the same immutable input.
2. Adapt the live minute loop to consume and reduce a bounded event batch while preserving current stoppage/phase UX.
3. Adapt fast simulation to consume the same source and reducer, then project career/player/report effects once.
4. Route parallel fixtures through the same source/reducer and persist seed + ledger cursor.
5. Add same-seed live/fast/parallel parity, restore/replay, and idempotent finalization tests.
6. Migrate legacy string events and saves additively; do not discard existing history.

## Acceptance constraints

- One fixture participant ID cannot represent two players or two sides.
- Event sequence is strictly monotonic; replay of an already applied event is a no-op.
- Venue side is not equivalent to managed/opponent identity.
- Dismissed/substituted participants cannot act again in the same fixture.
- The event ledger becomes the source for score, discipline, injury, participation and match report projections.
- UI strings remain presentation only and never determine domain state.

## Validation

The preceding head `11ef226165d0c4396dbb03d8fa8f186b5e4dbcc5` passed Android CI run #513, including career simulation tests and debug APK build. The typed core and tests were added after #513. Run #516 for the initial core draft was cancelled when additional commits arrived; a fresh CI run for the hardened participant lifecycle is required before treating it as validated. Physical-device QA remains open.
