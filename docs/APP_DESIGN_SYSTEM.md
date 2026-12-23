# App Design System — Football Intelligence

Status: first applied design-system pass, branch `beta-reactive-match-engine`.

## Product experience

Football Intelligence is a football-management career game. The interface should make the player feel in control of a club, not like they are operating a collection of unrelated admin screens.

Primary user questions:
1. What needs my attention now?
2. What decision can I make?
3. What changes if I make it?
4. What happened after the match or calendar advance?
5. Where can I go next without losing context?

## Research foundations

- Nielsen Norman Group, 10 usability heuristics: system status, real-world language, user control, consistency, error prevention, recognition, efficiency, minimalism, recovery and help.
- Apple Human Interface Guidelines: purpose, agency, responsibility, familiarity, flexibility, simplicity, craft and delight.
- Material Design 3: hierarchy, clear navigation, feedback, readable type, accessible contrast and predictable components.
- Google Play / Player Research: remove barriers to fun, make systems learnable, communicate progression and support different player needs.
- Unity UI/UX guidance: prioritize information by gameplay importance, use recognizable affordances, provide immediate feedback, reduce clutter, prototype and playtest.

## Applied visual tokens

- Deep green-black background for long sessions and club identity.
- Elevated forest-green surfaces for grouping related information.
- Bright green reserved for primary actions and positive states.
- Warm gold reserved for money, highlights and attention-worthy context.
- Secondary text uses a brighter muted green-grey for improved readability.
- Consistent corner radii: 8 / 12 / 16 / 20 / 26 dp.
- Shared typography scale with body text at 12–16 sp and clearer line heights.
- Cards use consistent 16 dp padding and 10 dp internal rhythm.

## Interaction rules

- One dominant action per important screen; secondary actions remain visible but quieter.
- Touch targets should aim for at least 48 dp wherever practical.
- Never communicate status by color alone; pair it with text or an icon.
- Important actions must confirm the result and explain meaningful consequences.
- Keep navigation destinations predictable and preserve career context.
- Prefer recognition over recall: show current formation, budget, fitness, contract status and next fixture where they affect decisions.
- Use progressive disclosure for advanced analysis; do not bury frequent actions.
- Errors must explain what happened and how to recover.
- Save state and interrupted-match recovery must remain visible and trustworthy.

## Game-specific experience rules

- Dashboard: next fixture, league position, budget and actionable alerts before secondary statistics.
- Squad: readable player identity, role, OVR, fitness and contract; comparison should be easy.
- Tactics: formation and role balance visible on the pitch; player selection must provide clear feedback.
- Market: distinguish asking price, wage impact, transfer budget and negotiation state.
- Match: score, minute, key events and available tactical actions take priority over secondary statistics.
- Post-match: explain decisive events and consequences, not only show a score.
- Simulation and community data must be clearly labelled as simulated or estimated.

## Method

1. Audit core journeys and identify friction.
2. Define shared tokens and component rules.
3. Apply changes to the highest-frequency screens first.
4. Run unit tests and Android build after each coherent batch.
5. Validate on small and large devices, with accessibility font scaling and screen readers.
6. Observe playtests: task completion, hesitation, mis-taps, comprehension and whether match outcomes are understandable.
7. Iterate based on observed friction, not visual preference alone.

## First implementation scope

- Centralized colors, typography and shapes in `FiDesign`.
- Applied the design theme globally.
- Increased hierarchy and readability in shared cards, section headings, dashboard metrics and quick actions.
- Improved tactical marker touch area and labels.
- Increased bottom navigation label readability.

## Remaining design QA

- Decompose `MainActivity` into screen-level composables without changing game behavior.
- Audit every screen for touch target size, contrast, typography, empty/loading/error states and content descriptions.
- Add UI tests for primary navigation and high-value journeys.
- Test font scaling and narrow-screen layouts on real Android hardware.
- Replace remaining one-off colors and tiny metadata labels with shared tokens where appropriate.
- Validate all changes with hands-on playtests before calling the design finished.
