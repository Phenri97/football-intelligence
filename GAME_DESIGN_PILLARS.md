# Game Design Pillars — Football Intelligence

This document guides future versions. The goal is not to maximize session length through manipulation; it is to make each career session satisfying, understandable, surprising in fair ways, and worth returning to.

## Product promise
A football-management career where the player feels like a real manager: every decision has a legible football, financial, human, and reputational consequence. The club world continues to feel alive between matches. The player should be able to tell stories about their saves.

## Evidence-informed design principles
1. **Agency and meaningful choices** — offer decisions with distinct trade-offs, not cosmetic choices. The manager can choose tactical identity, squad-building strategy, youth investment, finances, staff, media posture, and career moves. Choices should create different viable paths.
2. **Competence and fair mastery** — teach systems progressively, make rules legible, reward learning and good decisions, and provide difficulty options. Avoid hidden modifiers that make outcomes feel arbitrary.
3. **Clear feedback** — after every meaningful action, explain what changed and why: match analysis, player development, finances, board confidence, supporter mood, reputation and consequences. Use concise, contextual messages.
4. **Challenge, uncertainty and curiosity** — create plausible uncertainty through opponent tactics, form, injuries, transfers, weather, refereeing and external pressure. The outcome should not be predetermined; preparation should improve odds without guaranteeing results.
5. **Emergent narrative** — connect systems so that stories arise naturally: academy graduate becomes captain, star player requests a move, derby defeat triggers pressure, a smart loan saves the season, a board dispute changes the manager's future.
6. **Progression with meaning** — show short, medium and long-term goals: next match, transfer window, season objectives, club legacy and manager career. Progress must be visible in sporting and financial terms, not just arbitrary levels.
7. **Immersion and game feel** — improve stadium atmosphere, crowd reactions, commentary text, match presentation, sound cues, club identity, press conferences and visual hierarchy. Sound and effects must be optional and respect Android audio focus.
8. **Variety without feature bloat** — create distinct club contexts, rivalries, competition formats, board expectations, finances and tactical styles. New systems must reinforce the management loop rather than become disconnected menus.
9. **Accessibility and low-friction mobile play** — readable text, short sessions, fast simulation, autosave, clear navigation, useful summaries, optional detail depth and no unnecessary taps.
10. **Trust and fair play** — no pay-to-win, fake scarcity, manipulative streaks or pressure notifications. Randomness must be explainable at a useful level; no hidden rubber-banding that invalidates player skill.

## Core gameplay loop
1. Review inbox, squad condition, objectives, finances and upcoming opponent.
2. Make a small number of meaningful decisions: tactics, lineup, training, transfers, staff or media response.
3. Play or simulate a match with legible events and consequences.
4. Receive a compelling post-match report: key moments, tactical causes, player ratings, supporter/press/board reactions and financial impact.
5. Respond to the world: renewals, bids, injuries, disputes, offers, investigations and rival activity.
6. See the consequences evolve across the season and manager career.

## Planned implementation by version

### 1.1 — Make every match satisfying
- Build a richer match presentation: pre-match context, key moments, commentary feed, crowd and atmosphere cues, halftime and fulltime screens.
- Add a clear post-match analysis with shots, chances/xG, possession, duels, set pieces, tactical impact and decisive events.
- Replace generic beeps with optional event-specific sound cues and a basic stadium ambience pack; include mute and volume settings.
- Improve lineup feedback: role suitability, tactical fit, fitness, morale, injuries and suspensions.

### 1.2 — Career stories and meaningful decisions
- Add connected objectives for board, supporters, press and manager; each with clear expectations and consequences.
- Add press conferences and inbox choices that affect reputation, morale, board confidence and pressure.
- Add player personalities, promises, playing-time concerns, leadership, dressing-room dynamics and captaincy.
- Add staff roles and quality (assistant, scouts, coaches, medical, fitness) with understandable effects.
- Add manager history, achievements, rivalries, club legacy and career timeline.

### 1.3 — Living transfer market and club ecosystem
- Complete player contracts: wages, bonuses, contract length, agents, signing fees, release clauses and renewal demands.
- Add free agents, loans, loan fees, options/obligations, installments, sell-on clauses, competing bids and negotiation rounds.
- Give AI clubs budgets, squad needs, wage policies, scouting preferences and coherent transfer windows.
- Add manager job market with credible vacancies, interviews, objectives, contract negotiations and dismissal/reputation effects.
- Keep transfers fair and explain why bids are accepted or rejected.

### 1.4 — World simulation and season drama
- Add calendar pressure, travel fatigue, weather, pitch condition, referee profiles, derby atmosphere and fixture congestion.
- Add cup draws, promotion/relegation, continental qualification and season-end awards where competition data is verified.
- Add dynamic news and rival narratives driven by simulation events, not canned repetition.
- Add board takeovers, financial trouble, sponsorship changes and integrity investigations as rare, carefully balanced events.

### 1.5 — Depth, replayability and customization
- Add scenario starts, custom club/manager setup, multiple save slots and challenge modes.
- Add historical records, club records, player biographies, academy alumni and manager legacy.
- Add optional difficulty presets and granular simulation detail.
- Add local achievements and career milestones without requiring online services.

## Quality gates for each feature
- Does it create a meaningful decision or memorable moment?
- Can the player understand its rules and consequences?
- Does it connect to at least one existing system?
- Does it work offline and avoid recurring service costs?
- Is it balanced, testable and compatible with old saves?
- Does it improve mobile usability rather than add menu friction?
- Can a playtest demonstrate that players notice and enjoy the feature?

## Playtesting and measurement
Use small, voluntary playtests and measure:
- Whether players can explain the core loop and consequences.
- Whether match outcomes feel fair and understandable.
- Which decisions players discuss after a session.
- Where players get confused, bored or overwhelmed.
- Whether they want to start another season because of their own story, not because of a timer or forced reward.

Do not optimize for raw playtime alone. Prioritize enjoyment, perceived agency, clarity, fairness, and voluntary desire to continue.
