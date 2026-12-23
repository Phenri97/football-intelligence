# Compact Matchday & Information UX

## Product objective
Make the phone screen feel like a football control room: show the most decision-relevant information first, reduce oversized containers, and keep the user's next action visible without hiding the rest of the product.

## Reference patterns
- Football Manager Mobile Match Day separates overview, player ratings, match statistics, latest scores and live league table; its official manual describes latest scores and a live table as match-time views. https://community.sports-interactive.com/sigames-manual/football-manager-mobile-2026/match-day-r5263/
- Football Manager Mobile 2024 combines match preparation, contextual event overlays and quick tactical/substitution changes. https://community.sports-interactive.com/sigames-manual/football-manager-mobile-2024/matchday-r5239/
- Material Design adaptive navigation recommends a compact bottom navigation bar on narrow screens and moving to a rail only when the window has enough width. https://m3.material.io/components/navigation-bar/guidelines
- Sportradar's live table pattern demonstrates compact standings with live match updates and alternate compact views. https://apidocs.sportradar.com/resources/widgets/docs/widgets/season/live-table

## Applied in this iteration
- Reduced global card padding and internal vertical spacing to expose more content per viewport.
- Reduced quick-action tile height and typography while preserving a 56dp minimum interactive surface.
- Reduced the live-match minute display so score, context and matchday information can share the first screen.
- Added a compact matchday scoreboard with every fixture in the current round, live score, match clock and final status. Rows fit the phone width without horizontal scrolling.
- Added a provisional league table during the match, recalculated from completed results plus live parallel fixture scores. The managed club is highlighted and remains visible even when outside the top six.
- Rival fixtures now run on a persisted parallel simulation clock. Their results are written to the career fixture list when they finish; any remaining parallel fixtures are completed before the managed match result is committed.
- Kept knockout competitions out of the provisional league table because a points table is not meaningful for cup ties.

## Interaction and visual principles
1. One primary action per screen; secondary actions remain visible but visually quieter.
2. Prefer compact rows and inline controls over stacks of large cards.
3. Use progressive disclosure for tactical controls: show the full tactical board only at a tactical pause.
4. Keep critical live data above long-form commentary and optional detail.
5. Distinguish completed results from live match clocks and provisional standings.
6. Use consistent spacing, text hierarchy, and clear active-state contrast.
7. Keep bottom navigation for compact phone layouts; do not combine it with a navigation rail.

## Follow-up validation
- Verify the compact matchday scoreboard with a full league round, fewer fixtures, and cup fixtures.
- Verify provisional table ordering after goals, draws, parallel results and completed earlier rounds.
- Check narrow widths, landscape, large font scale, touch target size and Android Back behavior on a physical device.

## Visual density and multifunction controls — beta iteration

- Global content gutters reduced to 8 dp and list rhythm to 5 dp on the primary shell.
- Shared information panels use 8–9 dp internal padding and tighter 6 dp spacing.
- Player rows and season metrics are denser while preserving the key rating, role, fitness and status signals.
- Quick actions now use a shared icon-led component with compact and descriptive modes; the home screen exposes four high-frequency destinations in one four-column action strip instead of two stacked rows.
- Menu destinations use recognizable domain icons, reducing repeated explanatory copy and improving scan speed.
- The compact action strip is a set of direct navigation actions, not a horizontal carousel; all four actions remain visible on the phone width.
- This pass is a structural density improvement, not a claim of completed visual QA. Small-screen, large-font, landscape and screen-reader checks remain required.
## Match event alerts — beta iteration

- Added a compact, dismissible in-match alert for goals, dismissals, injuries, substitutions, yellow cards, penalty shootouts and major chances.
- The alert distinguishes home and away events using the managed club's home/away status, so a goal or dismissal is not attributed to the wrong side when playing away.
- The alert offers a one-tap shortcut to the tactical pause while the match remains active; normal match flow and the existing event log remain available.
- Formation and tactical-approach changes surface immediate feedback in the same compact alert surface.
- Restored matches initialize the last-seen event key from saved history to avoid replaying an old alert after app relaunch.
- Automated CI covers compilation and career simulation tests; hands-on visual QA on narrow Android screens and accessibility sizes remains outstanding.
## Match alert precision and CI stall recovery

- In-match penalty events now say `PÊNALTI PARA SEU TIME` or `PÊNALTI PARA O ADVERSÁRIO`; only `PENALTY_SHOOTOUT` is labeled as a shootout decision.
- The Android CI job now has a 35-minute ceiling. Gradle test and APK-build tasks are interrupted after 9 minutes without completion and retried up to three times; ordinary test/build failures still fail immediately.
- This recovery applies to the Gradle test/build commands, not to all GitHub Actions infrastructure steps or the assistant's ongoing development session. GitHub scheduled watchdog workflows run only from the repository's default branch, so a fully automatic cross-run watchdog cannot be activated on this unmerged beta branch without changing the default branch.

## Seven-persona application review — tactical and report iteration

- Career administration is separated from live-match context at both UI and domain layers.
- Tactical pitch slots follow the selected formation, including the split midfield in 4-2-3-1. OVR and energy are visible on the pitch. Dragging or tapping two starters swaps their slots; selecting a slot and choosing a squad player replaces that position. During a live match, replacements are routed through legal substitution requests.
- Match report presentation is shared between dashboard and post-match views, with result, tactical setup, compact statistics, and an event timeline.
- The full persona review and remaining audit work are tracked in `docs/SEVEN_PERSONA_PRODUCT_AUDIT.md`.

- During a live match, career-week progression, training, contract/transfer actions, youth operations, facility upgrades, manager-career decisions, and season rollover are disabled or rejected at the domain layer.
- The match event panel no longer repeats the previous full report while paused; it presents recent events. Substitution windows now reject a new stoppage after the legal window limit while allowing multiple substitutions inside the same already-counted stoppage.


## Consolidated domain ownership

The matchday UI is a projection of the authoritative match domain. It must not independently decide player eligibility, player count, substitution limits, shoot-out order or competition outcome.

Normative references:
- `MATCH_CONTEXTS_AND_LAWS_SPEC.md` — phases, incidents and situational behavior.
- `DOMAIN_ARCHITECTURE_AND_INTEGRATION_PLAN.md` — ownership, event contract, migration and acceptance gates.
- `CONFLICT_REVIEW_AND_RESOLUTION.md` — unresolved conflicts and implementation status.

The compact layout must preserve access to all features. Progressive disclosure changes when details are shown, not which game systems exist.
