# Beta scope and acceptance criteria

The Beta is a playable football-management career, not a clickable prototype. Existing alpha systems are retained and connected into one career loop.

## Screens and navigation
- Career setup: manager name and club selection.
- Home dashboard: season, club identity, form, budget, board/supporter status, next fixture and last report.
- Squad: player profiles, condition, morale, potential, contracts and wages.
- Lineup: manual/automatic starters, unavailable-player validation and tactical context.
- Tactics: formation, approach and pressing.
- Match center: pre-match context, a visible 90-minute clock, staged commentary, acceleration, halftime/full-time and post-match analysis.
- Competitions: competition selector, rules, league table, cup bracket and fixtures/results.
- Calendar: chronological fixtures and completed/pending status.
- Transfer market: listings, bids, negotiations, player sales and manager job market.
- Academy: youth generation and development.
- Club operations: finances, stadium, board, supporters and press.
- Inbox and news: messages from board, press, fans, rivals and integrity events.
- Manager career: job offers, reputation, contract and dismissal.

## Career competition rules
- Career competitions are local simulation data and remain separate from public imported results.
- League format: 8 clubs, double round-robin, 3/1/0 points; tie-breakers are points, wins, goal difference and goals scored.
- Cup format: 8 clubs, single-match quarter-finals, semi-finals and final; ties are resolved in the simulation without an away-goals rule.
- The UI must expose the active competition's format and rules beside its table/bracket.
- The competition table must be calculated from recorded career fixtures, not from the imported public-results table.

## Systems carried forward from the project plan
- Match engine, tactics, match report, condition, injuries, cards, suspensions and fatigue.
- Player profiles, development, youth academy and career progression.
- Individual contracts, wages, renewals, transfer fees, incoming bids and manager offers.
- Rivals, board confidence, supporter mood, press reputation and attention.
- Integrity events are fictional, abstract and non-instructional; investigations have uncertain outcomes and consequences.
- Public fixture/result import is optional; the career must remain playable offline without an API key or recurring service.
- Saves must preserve legacy alpha fields and default newly introduced fields safely.

## Release gates
- Android debug APK builds successfully in CI for the final Beta commit.
- A fresh install can create a career, choose a club, view its squad and calendar, play a timed match, and see the resulting table update.
- A saved career reloads with lineup, fixtures, results, contracts and competition selection intact.
- Legacy alpha saves load without being discarded.
- No UI may present generated clubs/players or simulated competition results as verified real-world data.
- Do not claim physical-device testing unless performed on a real device.

## Remaining planned systems that must not be dropped from Beta
These are still part of the agreed project scope and are not considered completed merely because the first career loop compiles:
- Player personalities, leadership, captaincy, promises, playing-time expectations and dressing-room relationships.
- Staff hiring and progression: assistant manager, coaches, scouts, fitness and medical staff, with wage costs and measurable effects.
- Transfer depth: free agents, loans, loan fees, options/obligations, agent demands, installments, sell-on clauses, competing bids and multi-round counteroffers.
- Club/AI ecosystem: squad needs, scouting preferences, wage policies, budgets, coherent transfer windows and credible rival decisions.
- World simulation: weather, pitch quality, referee profiles, travel fatigue, derby atmosphere and fixture congestion.
- Full season structure: domestic cup draws, promotion/relegation across divisions, continental qualification, season-end awards and club/manager records.
- Club finances and operations: sponsorship changes, financial trouble, board objectives, stadium development and long-term club legacy.
- Manager career: interviews, contract negotiation, objectives, reputation, dismissal and credible vacancies.
- Save slots, challenge starts, difficulty presets, accessibility options and robust save migration.

The first playable loop (club choice → squad/tactics → timed match → table/calendar → consequences) is the foundation. Beta sign-off requires connecting the remaining planned systems into that loop, or explicitly documenting a tested reason why an item is deferred; it must never disappear silently from the roadmap.
