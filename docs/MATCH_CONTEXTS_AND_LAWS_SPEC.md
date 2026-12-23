# Match Contexts, Football Laws and Situational UX — Football Intelligence

**Status:** normative product specification  
**Target branch:** beta-reactive-match-engine  
**Rules reference:** IFAB Laws of the Game 2026/27, with competition-specific regulations taking precedence where applicable.

This document complements the master product specification, match-engine rules, compact matchday UX and seven-persona audit. It is the authoritative reference for match situations and matchday presentation.

## 1. Product decisions

### 1.1 The interface reflects football, not generic status flags

The visual design must communicate the actual football situation:

- A booked player visibly carries a yellow-card marker on the pitch, lineup and player row.
- A dismissed player is removed from the active formation and shown in the incident timeline.
- An injured player is highlighted on the pitch and squad list, with a contextual medical decision.
- A pending substitution is visibly distinct from a completed substitution.
- A team playing with ten, nine or fewer players visibly has fewer active players on the tactical pitch.
- A goalkeeper change, tactical reshaping, penalty shoot-out or abandoned match changes the presentation and available actions.

Do not use persistent SIMULATED, COMMUNITY, OFFICIAL or similar badges across normal gameplay. Provenance can remain in internal metadata and technical/data-detail views for correctness, licensing and auditability, but must not clutter matchday presentation or turn the game into a data-quality dashboard. Present the football world naturally. If the user opens a data-source detail, explain the source there in plain language.

### 1.2 Events must change the authoritative game state

An event is not complete merely because a notification appeared. Every consequential event must update the authoritative match state, player availability, active lineup, tactical shape, statistics, timeline, substitution counters and save data as applicable.

### 1.3 Competition-aware rules

The engine must not hardcode one universal substitution or competition rule set. Each competition supplies a rules profile. IFAB Laws provide the baseline; competition regulations define permitted substitutes, windows, extra-time changes, concussion substitutions, tie resolution, abandonment and administrative outcomes.

### 1.4 User agency within legal constraints

The user may request a tactical change or substitution whenever the interface allows it. The engine decides when it can legally take effect. Illegal actions must be explained and must never silently mutate the lineup.

---

## 2. Match state machine

A match must have an explicit state and phase. Do not infer the phase from a displayed minute or loosely related boolean.

### 2.1 States

- SCHEDULED
- TEAM_SELECTION
- PRE_MATCH
- FIRST_HALF
- FIRST_HALF_ADDED_TIME
- HALF_TIME
- SECOND_HALF
- SECOND_HALF_ADDED_TIME
- EXTRA_TIME_BREAK
- EXTRA_TIME_FIRST_HALF
- EXTRA_TIME_FIRST_ADDED_TIME
- EXTRA_TIME_HALF_TIME
- EXTRA_TIME_SECOND_HALF
- EXTRA_TIME_SECOND_ADDED_TIME
- PENALTY_SHOOTOUT_SETUP
- PENALTY_SHOOTOUT
- FULL_TIME
- ABANDONED
- AWAITING_COMPETITION_DECISION
- FORFEITED
- POST_MATCH
- COMMITTED

Temporary conditions such as injury treatment, a pending substitution or a disciplinary incident are events/overlays. They must not destroy the underlying phase.

### 2.2 Transition diagram

    SCHEDULED -> TEAM_SELECTION -> PRE_MATCH -> FIRST_HALF
    FIRST_HALF -> FIRST_HALF_ADDED_TIME -> HALF_TIME
    FIRST_HALF -> HALF_TIME
    HALF_TIME -> SECOND_HALF -> SECOND_HALF_ADDED_TIME -> FULL_TIME
    SECOND_HALF -> FULL_TIME
    FULL_TIME -> EXTRA_TIME_BREAK -> EXTRA_TIME_FIRST_HALF
    EXTRA_TIME_FIRST_HALF -> EXTRA_TIME_HALF_TIME -> EXTRA_TIME_SECOND_HALF
    EXTRA_TIME_SECOND_HALF -> EXTRA_TIME_SECOND_ADDED_TIME -> POST_MATCH
    FULL_TIME -> PENALTY_SHOOTOUT_SETUP -> PENALTY_SHOOTOUT -> POST_MATCH
    POST_MATCH -> PENALTY_SHOOTOUT_SETUP when the tie requires penalties after extra time
    FULL_TIME -> POST_MATCH when no further resolution is required
    Any active period -> ABANDONED -> AWAITING_COMPETITION_DECISION
    AWAITING_COMPETITION_DECISION -> FORFEITED or replay fixture or other competition decision
    POST_MATCH -> COMMITTED

Every transition validates competition format, phase, player count, unresolved incidents and persistence state.

---

## 3. Matchday screen and visual hierarchy

The live screen must behave like a football broadcast and tactical dugout, not a stack of generic cards.

### 3.1 Persistent match header

Always show:
- Home and away club identities.
- Score.
- Match clock and phase.
- Competition and leg/round context.
- Current player count when either team is reduced.
- A compact state indication: live, interval, extra time, penalties or abandoned.

### 3.2 Pitch and lineup

The tactical pitch renders the actual active players and their current positions.

For a red card:
- Remove the dismissed player from the active eleven.
- Show the team with one fewer player.
- Reflow remaining players into a legal/usable shape after the coach's choice or a safe default.
- Never place a substitute in the dismissed player's slot.
- Show the dismissal in the timeline and player profile.

For injury:
- Highlight the injured player.
- Show only the injury information the engine actually knows.
- Present a decision panel.
- If the player cannot continue, remove them after the legal procedure; if no substitute is available, the team plays short.

For a yellow card:
- Show a card marker beside the player.
- Make the risk visible on the pitch and player list.
- Offer tactical adjustments and optional substitution, but do not force a substitution.

### 3.3 Contextual incident panel

Show an incident panel only when an event requires attention. It must not permanently occupy the screen.

Each incident includes:
- Clear event headline.
- Player and team.
- Match minute.
- Consequence.
- Legal options.
- Recommended action, if useful.
- Clear confirm/continue action.

Informational events may be dismissed. Mandatory decisions remain visible until resolved.

### 3.4 Tactical controls

- During open play, allow tactical instructions and formation/approach changes that the model can apply immediately.
- Substitution requests during open play remain queued until a legal stoppage.
- At a stoppage, show pending changes and allow confirm, cancel or modification.
- At half-time and extra-time intervals, allow changes according to competition rules.
- During a penalty shoot-out, show only shoot-out controls; hide ordinary formation and substitution controls.

---

## 4. Yellow cards, second yellow and red cards

### 4.1 Yellow card

When a player receives a yellow card:

1. Register the disciplinary event with player, team, minute, phase and reason.
2. Update the player's disciplinary state.
3. Show a clear on-screen card incident.
4. Mark the player on the pitch, lineup and match statistics.
5. Update the timeline.
6. Offer tactical options: reduce tackling intensity, change marking, reduce pressing aggression for that player, reposition or substitute if legal.
7. Preserve the caution in the match report and disciplinary record.

A yellow card is not an automatic substitution. The user decides whether to keep or replace the player.

### 4.2 Second yellow

When an already-booked player receives another caution:

1. Register the second caution.
2. Register the dismissal as a separate linked event.
3. Remove the player from active participation.
4. Mark the player unavailable for the remainder of the match.
5. Do not allow a replacement for the dismissed player.
6. Reduce the team's active player count.
7. Open the tactical reorganisation panel.
8. Update statistics, timeline, player state, discipline and save.

The display must clearly say the player was sent off for a second yellow, not a direct red.

### 4.3 Direct red

A direct red follows the same removal and reorganisation flow but records a different dismissal reason.

The dismissed player cannot return, cannot be substituted, cannot take part in a later penalty shoot-out and remains in the match report and disciplinary history. A named substitute who is sent off also cannot be replaced.

### 4.4 Tactical reorganisation after dismissal

The dismissal panel shows:
- Current score and minute.
- Players remaining.
- Positions and roles occupied.
- Bench availability.
- Existing tactical plan.
- Quick formation suggestions based on the remaining players.

The user can select a new formation, move players, choose which line to weaken, change pressing and defensive line, or confirm a suggested emergency shape.

Emergency shapes are context-aware, not fixed replacements. With ten players, options may include 4-4-1, 4-3-2, 3-4-2 or 4-2-3 depending on who was dismissed and the available squad. With nine, a compact arrangement may be suggested based on the actual remaining players. The system must never invent an eleventh player or insist on one mandatory formation.

### 4.5 Player-count limit and abandonment

Under IFAB Law 3 for 2026/27, a match may not start or continue if either team has fewer than seven players, subject to specified temporary-off-field exceptions. If a team is responsible for the match not continuing because it has fewer than seven, it will in principle forfeit, subject to competition regulations. A team starting with fewer than eleven reaches this threshold sooner.

Examples:
- Starting with 11: five dismissals leave 6; the match cannot continue.
- Starting with 10: four dismissals leave 6; the match cannot continue.
- Starting with 9: three dismissals leave 6; the match cannot continue.
- Injuries or players leaving the field can also reduce the count; the threshold is based on the number actually able to participate, not red cards alone.

After every dismissal, injury exit, voluntary departure or other removal, recalculate active eligible players. If fewer than seven remain:
1. Stop the match at the legally appropriate moment.
2. Mark the match abandoned.
3. Preserve score, time, events and statistics up to abandonment.
4. Move the fixture to AWAITING_COMPETITION_DECISION.
5. Apply the competition's rules for forfeiture, replay or another outcome.
6. Update the competition only after the applicable decision is established.

Do not hardcode a universal walkover score. The Laws establish the player-count threshold and principle of forfeiture; competition regulations determine the administrative outcome and score treatment.

During a penalty shoot-out, Law 10 has a specific exception: the referee must not abandon the match solely because a team is reduced below seven during the shoot-out. Apply shoot-out-specific equalisation and eligibility rules instead.

---

## 5. Injuries and medical incidents

### 5.1 Injury event

When an injury occurs:
- Pause the simulation at the appropriate incident/stoppage point.
- Highlight the player on the pitch.
- Show an injury notification and assessment.
- Distinguish able to continue, doubtful and unable to continue.
- Do not fabricate a diagnosis.
- Record the event and match minute.

### 5.2 Injury decision flow

    INJURY DETECTED
        -> highlight player and show incident
        -> assess ability to continue
        -> if able: update condition and resume
        -> if unable: check legal replacement options
            -> eligible substitute and rules permit: offer replacement and tactical reorganisation
            -> no valid substitute: player leaves and team plays short
        -> recalculate active player count
        -> if fewer than seven: abandon and request competition decision
        -> otherwise update lineup, stats and match engine

### 5.3 Substitution eligibility

A normal injury substitution consumes the relevant allowance and opportunity under the competition rules. Injury does not automatically grant an extra substitution.

If the competition adopted the additional permanent concussion substitution protocol:
- suspected concussion may use the special additional substitution;
- it does not count against normal substitutions/opportunities as defined by the protocol;
- the player with suspected concussion takes no further part;
- the opposing team receives the corresponding additional substitution option.

This protocol is a competition setting, not a universal assumption.

### 5.4 Injury with no substitutions left

If the player cannot continue and no valid substitute is available:
- remove the player;
- keep the team playing with one fewer player;
- allow tactical reorganisation;
- check the seven-player minimum;
- if the team falls below seven, apply the abandonment procedure.

### 5.5 Goalkeeper injury

If the goalkeeper cannot continue:
- offer an eligible goalkeeper from the bench if substitution rules permit;
- otherwise allow an eligible outfield player to take the goalkeeper position during a stoppage, after informing the referee in the simulation;
- update role and tactical shape;
- do not allow the match to resume without a goalkeeper.

---

## 6. Substitutions: rules and interaction

The match rules profile defines:
- number of named substitutes;
- normal substitutions allowed;
- substitution opportunities/windows;
- half-time treatment;
- extra-time allowance;
- additional concussion substitutions;
- return substitutions, if legitimately permitted.

For competitions using the common five-substitution model:
- up to five players may be substituted;
- no more than three in-play substitution opportunities;
- half-time substitutions are treated separately;
- multiple substitutions at one stoppage consume one opportunity;
- extra-time allowances follow the competition rules.

Do not assume this model for every competition.

### 6.1 Request versus execution

A substitution request is not an executed substitution.

States:
- DRAFT
- QUEUED
- READY_AT_STOPPAGE
- VALIDATED
- EXECUTED
- CANCELLED
- REJECTED

Revalidate immediately before execution:
- player still eligible;
- incoming player not already used;
- outgoing player still on the field;
- no dismissal;
- team has not exceeded limits;
- legal stoppage exists;
- correct phase.

### 6.2 After a red card

A red-carded player cannot be replaced. The coach may make other legal substitutions, but they do not restore the dismissed player's place. The team remains numerically reduced.

### 6.3 After injury

If a player is injured but can continue, the coach may keep them in the match. If unable to continue, a legal substitute can enter under the normal or special competition protocol. If no substitution is available, the team plays short.

### 6.4 Substitution display

Always show:
- substitutions used / allowed;
- opportunities used / allowed;
- pending substitutions;
- extra-time allowance;
- special concussion allowance if adopted.

Explain the distinction between players substituted and opportunities consumed.

---

## 7. Other match situations

Every event must have a defined state update, user-facing presentation and legal action set.

| Situation | On-screen response | Decision / consequence |
|---|---|---|
| Goal for user's team | Goal alert, score update, scorer and assist | Continue, tactical response |
| Goal against | Goal alert and score update | Change approach, shape or pressing |
| Penalty awarded | Clear incident and taker/keeper context | Confirm taker |
| Penalty scored/missed/saved | Update score, stats and timeline | Correct restart |
| Yellow card | Card beside player | Reduce aggression, reposition, substitute |
| Second yellow | Dismissal alert | Remove player, reorganise |
| Direct red | Dismissal alert | Remove player, reorganise |
| Injury | Highlight player and assessment | Continue, substitute, play short |
| Suspected concussion | Medical alert | Apply protocol only if competition adopted it |
| Goalkeeper injury | Goalkeeper-specific incident | Replace keeper or assign eligible outfielder |
| Tactical mismatch | Contextual coach insight | Change shape, role or instructions |
| Opponent tactical change | Show opponent adjustment | Counter-adjust |
| Fatigue | Energy and risk visible | Rotate, reduce intensity |
| Time wasting | Referee/time context | Adjust tempo and pressing |
| Added time | Stoppage-time clock | Manage remaining minutes |
| Half-time | Dedicated interval screen | Tactics, substitutions, recovery |
| Extra time | Phase and energy context | Extra-time plan and eligible changes |
| Penalty shoot-out | Dedicated shoot-out UI | Select eligible kickers and goalkeeper |
| Weather/pitch issue, if modeled | Contextual condition | Adjust style and risk |
| Crowd/derby pressure | Match atmosphere response | Contextual morale and presentation |
| Match abandonment | Abandoned state and reason | Await competition decision |
| Forfeit / W.O. | Administrative result screen | Apply competition-specific outcome |
| Replay ordered | Fixture rescheduled | Return to calendar |

No event may be a decorative notification while the underlying state remains unchanged.

---

## 8. Penalty shoot-out

A shoot-out is a distinct phase after the match has ended, not ordinary live play.

### 8.1 Eligibility

- Players sent off during the match cannot take part.
- Only eligible players at the end of the match may participate, subject to the goalkeeper exception.
- If one team has more eligible players, it must reduce its number to match the opponent and identify excluded players.
- A player other than the goalkeeper who becomes unable to continue cannot be replaced; the opposing team reduces its number accordingly.
- A goalkeeper unable to continue may be replaced according to Law 10 and competition rules.
- A goalkeeper sent off must be replaced by an eligible player.
- A red card during the shoot-out requires the opposing team to remove one player to equalise numbers.
- Warnings and cautions from the match are not carried forward into the shoot-out; shoot-out disciplinary cautions are handled in the shoot-out context.

### 8.2 UI

Show eligible players, excluded players, current kick number, shoot-out score, next kicker, goalkeeper, result of each kick and sudden-death state.

Do not expose ordinary tactical formation changes or ordinary substitutions during the shoot-out.

### 8.3 Completion

The engine must stop when the result is mathematically decided, continue paired sudden-death kicks when required, persist every kick exactly once, persist the winner and update the cup bracket or tie.

---

## 9. Walkover, abandonment and administrative outcomes

### 9.1 Distinguish concepts

- **Abandoned:** the referee ends the match before normal completion.
- **Forfeited:** the competition awards the match against the responsible team under its regulations.
- **Walkover (W.O.):** competition-level administrative award, commonly when a team fails to appear or cannot fulfil the fixture; precise treatment depends on competition rules.
- **Replay:** the competition orders the match to be played again.
- **Suspended/postponed:** play is interrupted and scheduled to resume or be replayed according to competition rules.

Do not use W.O. as a generic synonym for every interrupted match.

### 9.2 Causes

Potential causes include fewer than seven players, failure to appear, refusal to continue, serious external interruption, ineligible player or administrative breach, and competition-specific disciplinary decision.

### 9.3 Outcome processing

The competition engine, not the match renderer, determines awarded score, points, goal difference, advancement, replay, fines/sanctions if modeled, and fixture status.

Never assume a universal W.O. score. Read it from the active competition's rules or an explicit competition decision.

### 9.4 Abandonment flow

    MATCH INCIDENT
        -> check if match may continue
        -> if each team has at least seven eligible players: continue if referee/rules allow
        -> otherwise: abandon match
            -> persist score, time, events and stats
            -> await competition decision
            -> apply forfeit, replay or other ruling
            -> update table/bracket, records and calendar exactly once

The seven-player threshold applies to the match itself. During the penalty shoot-out, apply the special Law 10 procedure instead of abandoning solely because the count drops below seven.

---

## 10. Context matrix: what can be done and when

| Action | Pre-match | Open play | Stoppage | Half-time | Extra-time interval | Shoot-out | Post-match |
|---|---:|---:|---:|---:|---:|---:|---:|
| Change formation | Yes | Yes | Yes | Yes | Yes | No | No |
| Change team approach | Yes | Yes | Yes | Yes | Yes | No | No |
| Change player role | Yes | Yes | Yes | Yes | Yes | No | No |
| Request substitution | Yes | Queue | Execute if legal | Yes | Yes | No* | No |
| Execute normal substitution | Yes | No | Yes | Yes | Per rules | No* | No |
| Review injury | Yes | Incident | Yes | Yes | Yes | Limited | Yes |
| Remove sent-off player | N/A | Immediately | N/A | N/A | N/A | Shoot-out rules | Already recorded |
| Reorganise after dismissal | N/A | Yes | Yes | Yes | Yes | Eligibility only | No |
| Change penalty takers | Configure | No | No | Configure | Configure | Yes | No |
| Change goalkeeper | Yes | At stoppage | Yes | Yes | Yes | Law 10 rules | No |
| Buy/sell/renew players | Yes, outside match | No | No | No | No | No | Yes |
| Advance career calendar | Outside match | No | No | No | No | No | After commit |
| Training and club upgrades | Outside match | No | No | No | No | No | Yes |
| View stats and timeline | Yes | Yes | Yes | Yes | Yes | Yes | Yes |

\* Only the specific goalkeeper replacement exceptions permitted by Law 10 apply during a shoot-out; ordinary substitutions do not.

---

## 11. Player-count and disciplinary engine

Create one authoritative match roster service. It calculates:
- players named;
- active players on field;
- temporarily off-field players;
- injured and unable to continue;
- substituted players;
- dismissed players;
- eligible shoot-out players;
- available substitutes.

Suggested mutually exclusive participation states:
- STARTING
- ON_FIELD
- TEMPORARILY_OFF_FIELD
- BENCH_UNUSED
- SUBSTITUTED
- INJURED_UNABLE_TO_CONTINUE
- SENT_OFF
- EXCLUDED_FROM_SHOOTOUT
- ELIGIBLE_FOR_SHOOTOUT

The service exposes:
- activePlayerCount(team)
- eligibleSubstitutes(team, phase)
- remainingSubstitutions(team, phase)
- remainingSubstitutionOpportunities(team, phase)
- canContinueMatch(team)
- eligibleShootoutPlayers(team)

Do not duplicate these calculations in UI composables.

---

## 12. Event and persistence model

Every match incident must have a stable event ID and idempotent application record.

Minimum event fields:
- event ID;
- match ID;
- sequence number;
- phase;
- displayed minute;
- monotonic simulation tick;
- event type;
- team ID;
- player ID(s);
- reason/category;
- previous state reference;
- resulting state reference;
- event payload;
- applied flag/version.

Required event types:
- GOAL
- ASSIST
- YELLOW_CARD
- SECOND_YELLOW
- DIRECT_RED
- INJURY
- INJURY_ASSESSMENT
- SUBSTITUTION_REQUESTED
- SUBSTITUTION_QUEUED
- SUBSTITUTION_EXECUTED
- TACTICAL_CHANGE
- FORMATION_CHANGE
- PENALTY_AWARDED
- PENALTY_RESOLVED
- SHOOTOUT_KICK
- PLAYER_COUNT_THRESHOLD_REACHED
- MATCH_ABANDONED
- MATCH_FORFEITED
- MATCH_REPLAY_ORDERED
- MATCH_COMMITTED

On restore, replay only unapplied events or restore the authoritative snapshot plus event cursor. Never reapply a dismissal, substitution, goal or financial consequence twice.

---

## 13. AI behaviour in match situations

The opponent AI responds to the actual match state:

- A red card causes the affected team to reorganise and changes risk/pressing.
- An opponent dismissal creates an opportunity to exploit space, not an automatic goal.
- A yellow card changes risk calculations for tackling and pressing.
- Injury causes a substitution or a short-handed formation if no replacement is possible.
- A team with fewer players may protect central areas, reduce pressing or preserve a lead.
- A team chasing a result may accept more risk but must respect actual player count and available roles.
- AI must not generate a replacement for a dismissed player.
- AI must not violate substitution limits.
- AI tactical decisions are recorded in the same event timeline as user decisions.

---

## 14. Required regression tests

### Cards and dismissals
- Yellow card appears in all match views.
- Second yellow creates one dismissal and two linked caution records.
- Direct red creates a dismissal without a second-yellow record.
- Sent-off player is removed and cannot return.
- Sent-off player cannot be substituted or enter shoot-out.
- User and AI teams reorganise correctly.
- Pending substitution involving a sent-off player is invalidated safely.

### Injuries
- Injury alert appears and player is highlighted.
- Player able to continue remains eligible.
- Player unable to continue is removed correctly.
- No substitute available means team plays short.
- Goalkeeper injury triggers goalkeeper-specific path.
- Suspected concussion uses additional protocol only when competition enables it.
- Injury and dismissal together do not corrupt player count.

### Player-count threshold
- 11 starters: match stops when count falls to 6.
- 10 starters: match stops when count falls to 6.
- 9 starters: match stops when count falls to 6.
- Injury exits count toward the threshold.
- Temporary off-field exceptions are not incorrectly counted as permanent removals.
- Abandonment preserves score and timeline.
- Competition decision applies the right result.
- No universal W.O. score is invented.

### Substitutions
- Five-player/three-window profile works.
- Multiple changes at one stoppage consume one opportunity.
- Half-time changes follow rules.
- Extra-time changes follow competition profile.
- Normal injury substitution consumes allowance.
- Concussion substitution follows optional protocol.
- No substitution restores a red-carded player.
- Queued requests are revalidated at execution.

### Shoot-out
- Match cautions do not carry forward as shoot-out cautions.
- Match dismissals exclude players.
- Unequal eligible-player counts are equalised.
- Shoot-out red card removes one opposing eligible player.
- Shoot-out does not abandon solely because fewer than seven remain.
- Injured non-goalkeeper is not replaced.
- Goalkeeper exception is implemented.
- Every kick persists once.
- Sudden death terminates correctly.

### Abandonment and W.O.
- Failure to appear follows competition regulations.
- Fewer-than-seven abandonment enters competition decision.
- Replay creates a new fixture without duplicating the old result.
- Forfeit updates table/bracket only once.
- W.O. score comes from competition rules or explicit decision.
- Suspended/postponed fixtures do not become forfeits automatically.

### UI and recovery
- Incident overlays do not hide score or tactical controls.
- Player count is visible.
- Cards and injuries appear on pitch, lineup, stats and report.
- Back pauses and preserves the match.
- Activity/process recreation restores same phase, event cursor and player count.
- Dismissing an informational alert does not erase the event.
- Mandatory decisions remain available after restoration.

---

## 15. Official rule references

Use IFAB Laws of the Game 2026/27 as the current baseline:

- Law 3 — The Players: https://www.theifab.com/laws/latest/the-players/
- Law 7 — The Duration of the Match and abandoned matches: https://www.theifab.com/laws/latest/the-duration-of-the-match/
- Law 10 — Determining the Outcome of a Match and penalty shoot-outs: https://www.theifab.com/laws/latest/determining-the-outcome-of-a-match/
- Additional permanent concussion substitutions protocol: https://www.theifab.com/laws/latest/additional-permanent-concussion-substitutions-protocol/
- Law changes 2026/27: https://www.theifab.com/law-changes/latest/

Important 2026/27 points reflected here:
- A match may not start or continue with fewer than seven players, subject to specified temporary-off-field exceptions.
- Where a team is responsible for a match not continuing because it has fewer than seven, it will in principle forfeit, subject to competition regulations.
- An abandoned match is replayed unless competition rules or organisers determine otherwise.
- Penalty shoot-outs have a specific exception to the seven-player abandonment rule.
- Match cautions are not carried forward into the shoot-out; match dismissals still exclude the player.
- The concussion substitution protocol is optional at competition level.

---

## 16. Acceptance definition

A match context is complete only when all six dimensions are implemented and tested:

1. **Football rule:** action is valid for the current competition and phase.
2. **Visual state:** pitch, player rows, score, clock and incident panel reflect the event.
3. **Decision:** user receives only options actually available.
4. **Simulation:** event changes authoritative engine state and AI behaviour.
5. **Persistence:** save/restore retains event and consequences without duplication.
6. **Competition:** statistics, disciplinary records, table/bracket and administrative outcome are updated correctly.

A red card is not complete when a red-card icon appears. It is complete when the player is removed, the team plays short, the coach can reorganise legally, the opponent AI reacts, player count is correct, the event persists and the competition result remains valid.

An injury is not complete when an injury message appears. It is complete when availability, substitution eligibility, player count, tactics and match continuation are handled correctly.

A walkover is not complete when a W.O. label appears. It is complete when the fixture is administratively resolved under its competition rules and every dependent table, bracket, record and calendar entry is consistent.

**Governing principle: the screen must show the football situation that actually exists in the engine, and the engine must enforce the football rules represented by the screen.**
