# Match engine: current behavior snapshot

> **Document role:** this file records the current/legacy match-engine behavior and is not the normative source for future rules. The normative product and domain contracts are:
> - [Match contexts and football laws](MATCH_CONTEXTS_AND_LAWS_SPEC.md)
> - [Domain architecture and integration contract](DOMAIN_ARCHITECTURE_AND_INTEGRATION_PLAN.md)
> - [Conflict review and resolution register](CONFLICT_REVIEW_AND_RESOLUTION.md)
>
> Where this snapshot conflicts with those contracts, the normative contracts win. Values below describe the current implementation and must not be interpreted as universal rules for every competition.

# Match engine: rules and interaction

## Match clock and periods
- First half: 45 minutes plus 2 simulated minutes of stoppage time.
- Second half: 45 minutes plus 4 simulated minutes of stoppage time.
- Knockout cup matches tied after regulation continue with two 15-minute extra-time periods, each with one simulated added minute.
- A short tactical interval is available between extra-time periods.
- If still tied after extra time, the match enters a penalty shoot-out.

The match clock is stored as a phase plus a phase-local minute. This keeps the broadcast clock readable (45+1, 90+3, 105+1, 120+1) while preserving a monotonic simulation counter for event ordering and deterministic seeds.

## Tactical controls
- Formation, approach and pressing can be adjusted while play continues. The match engine reads the latest tactical state on each simulated minute.
- The tactical board remains available during tactical pauses and period breaks.
- Changes are saved with the career and the active match.

## Substitutions
- Five substitutions in regulation time, with up to three substitution windows.
- Multiple changes at the same stoppage consume one window.
- Half-time and extra-time intervals do not consume a window.
- A knockout match allows one additional substitution and one additional window in extra time.
- A request made during open play is queued and executed at the next simulated stoppage.
- A substituted player cannot return; dismissed players cannot be selected as outgoing.
- Only fit, registered squad players who have not already appeared can enter.

## Match situations
The event log can report goals, in-play penalties, corners, fouls, yellow cards, second-yellow dismissals, straight red cards, injuries, substitutions and penalty-shootout kicks.

## Shoot-out
- One kick per team is resolved per interaction.
- The first five rounds can end early when the score is mathematically unreachable.
- If tied after five, the shoot-out continues in paired sudden-death rounds.
- The shooter's order cycles through eligible players by rating order; sent-off players are excluded.
- The actual winner is persisted on the cup fixture and used to progress the bracket.

## Simulation boundaries
The match engine is a deterministic offline game simulation, not a referee simulator. Added time is a fixed game rule rather than an estimate derived from real stoppage events; penalty and set-piece incidents are probability-based. Other fixtures on the same competition matchday now advance in lockstep with the managed match, update the live score strip and provisional league table, and persist their results when they finish. Any remaining parallel fixtures are completed before the managed match is committed, so the career table and cup bracket use actual simulated results rather than display-only score projections.
