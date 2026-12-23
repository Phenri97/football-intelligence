# Official Copa do Brasil 2027 integration

**Status:** participant catalog is present and its phase counts are covered by tests; the current career engine still runs a separate simulated Copa da Divisão. The official Copa do Brasil bracket is not yet connected to career fixtures.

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

**Implementation note:** a pure tie-resolution rules engine is now available and tested for single-match and two-leg phases. It is not yet connected to persisted career fixtures or the UI.

**Persistence note:** career fixtures now retain tie ID, leg number and tie winner, with defaults that keep older saves readable. The official bracket generator and match flow are still pending.


The CBF RNC 2027 PDF is also used for phase-5 seeding: the 32 entrants are ranked, the top 16 are placed in one block and drawn against the remaining 16. The pairing itself is still generated deterministically by the game until an official draw is available.

**Neutral-final support:** fixtures now persist a neutral-venue flag. The match engine and matchday finance can therefore avoid incorrectly granting home advantage or home gate revenue in the final.

## Integration requirements

1. Keep the existing same-division cup explicitly labelled as a simulated career cup; do not silently rename it Copa do Brasil.
2. Add a distinct official copa_brasil competition with persisted tie identity, leg number, aggregate/points resolution and winner.
3. Generate the 2027 entrants from CopaDoBrasil2027.entries; preserve entry phases and club-name provenance.
4. Simulate non-user ties deterministically, while leaving the managed club's fixtures playable.
5. Use deterministic draws. Apply known CBF constraints where the source specifies them; label pairings as simulated until the official draw is published.
6. Implement two-legged phases 5–8, single-match phases 1–4 and 9, penalties, suspension carry-over and card resets.
7. Apply phase-specific gate sharing and matchday finance without charging the same calendar week twice.
8. Add save migration and regression tests for entry phases, 127 ties, 157 matches, advancement, penalties, cards, finance and season completion.
9. Integrate the official competition into calendar, dashboard, post-match report, competition screen and season history.

## Important boundary

The official REC defines the competition format and participants, but not every draw pairing in the participant annex. Any generated pairings must be described as simulated, not official. The current entry list remains subject to confirmation of participation and licensing, as noted in the data source.