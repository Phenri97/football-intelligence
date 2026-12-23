# Offline Football AI

## Decision

Football Intelligence uses a deterministic, hybrid game-AI architecture rather than embedding a general-purpose language model in the gameplay loop.

The core gameplay needs structured decisions, low latency, predictable balance, save compatibility and full offline availability. A text LLM would add storage/RAM/battery cost without improving minute-by-minute tactical decisions.

## Agents

- **OpponentCoachAI**: evaluates score, match clock, relative squad quality, knockout pressure and red cards on every simulated minute. It changes the opponent's approach and pressing, and those choices alter chances, shots and possession. Tactical changes are recorded in the match timeline.
- **RivalClubAI**: advances rival club finances, squad strength, recruitment and youth development on career weeks. Decisions use the club's current state as a deterministic seed, so the same save state produces the same decision.
- **FootballManagerAI**: remains the user's offline assistant for tactical recommendations and transfer-target evaluation.
- **MediaSupporterEngine / IntegrityEventEngine**: continue to create institutional pressure and narrative decisions around results and club conduct.

## Why not an on-device LLM or neural network now?

The game's current data is structured and the decisions are bounded. A utility/rule-based agent is cheaper, faster, explainable and easier to balance and test. A neural model would need representative match/season data, offline model packaging, device benchmarking and a deterministic fallback. LiteRT is a good future runtime if telemetry or generated simulations justify a trained policy model; it is not a substitute for the game rules or authoritative match engine.

## Offline guarantees

- No HTTP calls, API keys, server dependency or model download in the decision loop.
- Pure Kotlin decision logic runs locally.
- Match decisions are saved with `LiveMatchState` and remain compatible through default values on new fields.
- AI modifies probabilities and tactical context; the match engine remains authoritative for score, clock, substitutions and competition rules.

## Next calibration work

Run batches of seeded seasons across weak, medium and strong clubs; measure points, goal difference, tactical diversity, financial survival and promotion/relegation rates. Tune weights from those distributions before adding any learned model.
