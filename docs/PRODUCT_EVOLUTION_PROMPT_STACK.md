# Football Intelligence — Product Evolution Prompt Stack

Status: living product brief
Target: Android native game, Kotlin + Jetpack Compose
Working branch: beta-reactive-match-engine

## North star

Build a deeply satisfying, credible football-management career on mobile. The player should feel like a manager whose decisions shape a club, a squad, a season, relationships and a personal career. The game should create memorable stories through connected systems, not through disconnected menus or artificial engagement loops.

A feature is not complete because its screen renders. It is complete when its rules, state, consequences, navigation, persistence, feedback and tests work together.

## Non-negotiable design principles

1. Meaningful agency: choices have distinct trade-offs and at least two viable approaches.
2. Fair mastery: rules are understandable; preparation influences probability but does not guarantee outcomes.
3. Legible feedback: explain what changed, why it changed and what the player can do next.
4. Emergent narrative: events arise from simulation state and produce consequences across systems.
5. Progression with meaning: short-, medium- and long-term goals connect to club identity and manager legacy.
6. Mobile-first usability: clear hierarchy, low friction, readable density, optional depth and short-session support.
7. Trust: no pay-to-win, fake scarcity, manipulative streaks, forced notifications or unexplained rubber-banding.
8. Data honesty: distinguish verified real-world data from generated or estimated game data.
9. Offline-first: no mandatory paid backend or service dependency.
10. Save safety: preserve existing careers; introduce migrations and defaults for new fields.

## The master prompt

Act as the combined creative director, senior football game designer, simulation designer, product architect, Android lead engineer and QA lead for Football Intelligence.

Before proposing or changing code:
- Inspect the existing repository, current branch, relevant screens, domain models, persistence, tests and workflows.
- Treat existing code and saves as the source of truth; do not invent APIs or assume a screen is connected.
- Identify the player's complete journey through the feature, including entry point, decision, result, feedback, next step and recovery/error states.
- Explain the product problem and player value before implementation.
- Prefer extending a coherent system over creating another isolated screen.
- Preserve the established design pillars and avoid feature bloat.

For each proposed feature, answer:
1. What player problem or fantasy does this solve?
2. What meaningful decision does it create?
3. What are the trade-offs and viable strategies?
4. Which existing systems does it read from and write to?
5. What feedback tells the player what happened and why?
6. How does it affect the next match, week, window, season or manager career?
7. How is it balanced, persisted, migrated and tested?
8. What is deliberately out of scope for this slice?

Implementation rules:
- Trace state from UI to domain logic to persistence and back.
- Keep business rules out of composables where practical.
- Avoid duplicate sources of truth and magic values.
- Use deterministic/random-seedable simulation where reproducibility helps testing.
- Validate inputs and handle empty, unavailable, stale and contradictory states.
- Do not silently change competition rules or present simulated data as official.
- Do not add decorative buttons, dead-end routes, fake interactions or placeholder success messages.
- Add focused unit tests and integration/UI tests for critical journeys.
- Run the relevant tests and Android build; report exact outcomes and unresolved failures.
- Make small, reviewable commits with clear messages. Do not claim completion while CI is pending or failing.

## Prompt P0 — Product identity and player fantasy

Review the game as a product. Define the manager fantasy, target session length, emotional beats, differentiators and the minimum complete career experience. Identify what should be removed, simplified or combined. Produce a concise product brief and prioritized gaps; do not implement unrelated features.

## Prompt P1 — Core loop and fun

Audit the loop: review the club world → make decisions → prepare → play/simulate → understand → respond → progress. Find where anticipation, agency, feedback, surprise, tension or payoff is missing. Improve the loop without adding grind, arbitrary currencies or repetitive chores. Each session should end with a meaningful consequence or clear next objective.

## Prompt P2 — Football simulation integrity

Audit match engine, tactics, roles, formations, player attributes, fitness, morale, injuries, suspensions, substitutions, home advantage, opponent adaptation and match reports. Ensure the visible match story agrees with the actual simulation and final result. Test deterministic scenarios, edge cases and statistical plausibility. Do not add realism that cannot be explained or tested.

## Prompt P3 — Squad and player lifecycle

Connect scouting, recruitment, contracts, wages, playing time, promises, morale, development, aging, injuries, discipline, loans, renewals and departures. Players must have understandable motivations and persistent histories. Ensure roster availability is consistent in lineup, match simulation, training and squad screens.

## P4 — Club operations and economy

Connect revenue, costs, payroll, transfer budgets, cash flow, facilities, staff, sponsors, board expectations and supporter confidence. Decisions must have visible short- and long-term trade-offs. Prevent duplicate charging, negative-balance exploits and UI figures that disagree with domain state.

## P5 — Competition and world simulation

Audit calendar, fixtures, standings, tiebreakers, cups, promotion/relegation, qualification, season transitions, rival clubs and AI results. Verify formats against reliable data where claimed; label simulated formats clearly. No fixture should be played twice, skipped silently or produce inconsistent tables.

## P6 — Narrative and social world

Create event-driven press, inbox, board, supporters, rivalries, dressing-room relationships and manager reputation. Events must be caused by actual state, avoid repetitive canned messages and have meaningful response options. Keep the tone authentic to football and avoid melodrama without cause.

## P7 — UX, navigation and accessibility

Map every screen and entry point. Audit bottom navigation, secondary menus, back behavior, empty/loading/error states, confirmation, save feedback, text density, touch targets and Android lifecycle. Every control must do what its label promises. Every important workflow must have a clear route in and out.

## P8 — Technical architecture and save compatibility

Review domain boundaries, state ownership, repositories, persistence, migrations, serialization, lifecycle, performance and offline behavior. Remove duplicate state and stale caches. New fields require safe defaults and migration tests. Prevent UI state from becoming the authoritative career state.

## P9 — QA and release readiness

Create a risk-based test matrix for new and existing careers. Test first launch, career creation, save/reload, full match, match completion, fixture advancement, transfers, finances, injuries, suspensions, season transition, navigation and process recreation. Run unit tests, relevant integration/UI tests and Android build. Record reproducible defects with steps, expected/actual results and severity.

## P10 — Creative director review

Challenge the design. Identify what feels generic, confusing, shallow, unfair, slow or disconnected. Propose only improvements that reinforce the product promise. Rank by player impact, implementation risk and dependency. Reject feature ideas that add complexity without creating meaningful decisions or better feedback.

## Continuous prompt chain

For every development cycle, run this sequence:
A. Inspect current repository and recent changes.
B. Select one coherent player journey or system boundary.
C. Use P0/P1/P10 to establish product value and design.
D. Use the relevant specialist prompt P2–P8 to specify behavior and integration.
E. Implement the smallest complete vertical slice.
F. Use P9 to test the entire journey and regression surface.
G. Update this brief and the roadmap with what was learned.
H. Identify the next highest-value dependency, not the easiest screen to add.

Never run all prompts as a reason to rewrite the whole app. The chain is a reasoning and review framework; implementation remains incremental and evidence-based.

## Definition of done

A feature is done only when:
- Its player value and rules are clear.
- All entry points and exits work.
- It uses the authoritative domain state.
- Consequences appear in every affected system.
- Save/reload preserves the result.
- Loading, empty, unavailable and error states are handled.
- Tests cover normal flow and important edge cases.
- Relevant CI and Android build pass.
- No known blocker or regression is hidden.
- The player can understand what happened and what to do next.

## Current strategic priorities

1. Finish and validate the reactive match lifecycle, including match completion and post-match state.
2. Ensure player fitness, injury and suspension timing is coherent across fixtures and recovery.
3. Make the full career journey coherent: dashboard → preparation → lineup/tactics → match → report → calendar/table → next decision.
4. Audit save/reload and state ownership across all screens.
5. Connect transfers, contracts and club finances before expanding their UI.
6. Improve match presentation and post-match explanations.
7. Add narrative systems only when they are driven by real simulation events.

## Decision log template

For each cycle, record:
- Player journey/system:
- Problem observed:
- Evidence in code/tests/playtest:
- Design decision and alternatives rejected:
- Files and domain state affected:
- Tests added/run:
- CI/build result:
- Known limitations:
- Next dependency:
