# Seven-persona product audit — Football Intelligence

## Review frame

This is a first structural review of the Android application, domain rules, live-match state, tactical flows, reports, and player administration. Changes are grouped on `beta-reactive-match-engine`; no merge to `main` is authorized by this work.

## Seven review personas

1. **Head coach** — checks formation semantics, role assignment, tactical swaps, substitutions, and match-phase constraints.
2. **Performance analyst** — checks that player strength and energy are visible at decision time and that match reports communicate the result and evidence in a readable hierarchy.
3. **Player/user** — checks whether actions are discoverable, understandable, reversible where appropriate, and never destructive by accident.
4. **Sporting director** — checks transfers, loans, renewals, retirement, youth promotion, and squad continuity.
5. **Referee / competition rules specialist** — checks that match actions respect active play, stoppages, half-time, extra time, and penalty shootouts.
6. **Mobile UX designer** — checks compactness, touch targets, repeated screens, information density, and navigation context.
7. **QA / reliability engineer** — checks invariants, persistence, illegal state transitions, regression tests, and build behavior.

## High-priority findings and changes

### 1. Career administration leaked into live matches — critical
- Retirement, sale, contract renewal, recruitment, incoming-bid resolution, youth administration, facility upgrades, and calendar advancement could be invoked while `activeMatch` existed.
- The player profile exposed sale and retirement actions even when opened from the live tactical board.
- **Change:** domain methods now reject or defer these career actions while a match is active. The player profile hides sale/retirement controls in a live match, and incoming-bid dialogs wait until the match is over.
- **Regression coverage:** tests assert that the state is unchanged when these operations are attempted during a live match.

### 2. Formation parsing misrepresented 4-2-3-1 — critical
- The tactical pitch previously read only the first three numbers, turning 4-2-3-1 into a 4-2-3 display and losing the lone striker.
- **Change:** pitch rows now use the shared `LineupOptimizer.shapeFor` model, which aggregates the split midfield (2+3) and keeps the striker line (1).
- **Regression coverage:** supported formations are asserted to produce exactly eleven slots.

### 3. Tactical board did not represent editable positions — high
- Players were sorted by rating and natural position at render time, so the board did not faithfully represent the selected lineup order and did not allow improvisation.
- **Change:** the pitch now renders explicit lineup slots, shows OVR/strength and fitness/energy together, supports long-press drag-and-drop swaps, tap-to-select and tap-to-swap, and click-to-replace from the squad list.
- During a live match, a bench replacement is routed through the substitution engine; it is not silently inserted into the active lineup. Open-play requests remain pending until a legal stoppage.
- **Persistence:** the lineup/active-lineup state is updated through the existing save model.

### 4. Reports were raw, duplicated text — high
- The home dashboard and post-match screen showed the same unstructured text block.
- **Change:** both now reuse a structured report panel with a clear result headline, formation/approach, compact statistics, and a readable event timeline. The home version is intentionally abbreviated.

### 5. Tactical actions and substitution information — medium
- Substitution selectors did not show the key comparison values at selection time.
- **Change:** outgoing and incoming player choices now expose position, OVR, and energy; the tactical board also surfaces these metrics. Main confirmation controls were shortened to reduce screen dominance.

## Remaining audit backlog

- Review every tab for actions that should be disabled or contextualized during an active match, including board, training, media, finances, inbox, calendar, and manager-career workflows.
- Validate all match phases and edge cases: injury after a queued substitution, a red card during a pending window, extra-time substitution limits, and shootout-only states.
- Improve the report model beyond text parsing: structured match report data should eventually be persisted separately from presentation strings, with player ratings, substitutions, cards, injuries, and tactical changes.
- Add a visible tactical-slot selection state and accessibility semantics for drag/drop; keep tap-to-swap as a complete alternative for users who cannot drag.
- Review small-screen behavior, font scaling, landscape/portrait layout, and screen-reader labels on a real Android device.
- Break the large `MainActivity` into screen-level composables and view models without changing behavior in one risky rewrite.
- Run the full unit-test and APK workflow after this grouped package is complete. No compilation or device QA is claimed until those checks are performed.

## Validation policy

Changes are deliberately batched to avoid wasting CI time on each individual file. The current code is not yet declared build-verified. A single grouped CI run should validate the domain tests, Android compilation, APK generation, and artifact upload after the audit package is assembled.

## Additional match-state consistency pass

- Career-week progression, weekly training, manager-offer generation/rejection/renewal, board review, season rollover, and facility/youth operations now refuse to mutate career state while a match is active.
- The manager-career and weekly-system guards have regression tests alongside the transfer and squad-action guards.
- A substitution-window edge case was corrected: reaching the maximum number of windows no longer permits a fresh stoppage to open an extra window; multiple changes within the already-counted same stoppage remain legal.
- The live-match event card now shows a short recent-event feed rather than reprinting the previous full match report while play is paused.


## Additive match-integrity foundation

- Added typed match-domain primitives in `MatchIntegrity.kt`: match phases, symmetric team sides, player participation states, competition-specific match rules, player-count evaluation, symmetric discipline transitions and shoot-out kicker ordering/equalisation helpers.
- Added `MatchIntegrityTest.kt` covering seven-player minimum, temporary off-field state, second-yellow dismissal for either team, duplicate participants and shoot-out order/equalisation.
- These primitives are not yet wired into `LiveMatchState`, the match UI or persistence. The current engine behavior is not considered fixed until the migration and integration tests are complete.
- Consolidated the ownership boundaries and staged integration gates in `docs/DOMAIN_ARCHITECTURE_AND_INTEGRATION_PLAN.md`.
