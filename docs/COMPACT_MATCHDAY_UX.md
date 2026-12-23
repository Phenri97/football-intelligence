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
- Added a horizontal matchday score strip to the live match screen. It displays every fixture in the current career round at once through a horizontally scrollable broadcast-style ticker.
- Added a provisional league table during the match, recalculated from completed career fixtures plus the current round's in-progress projected scores. The managed club is highlighted.
- The provisional scores are presentation-only projections. They are not written to the career save; only the actual managed match result is committed by the career engine. This avoids silently changing rival results or season history.
- Kept knockout competitions out of the provisional league table because a points table is not meaningful for cup ties.

## Interaction and visual principles
1. One primary action per screen; secondary actions remain visible but visually quieter.
2. Prefer compact rows and inline controls over stacks of large cards.
3. Use progressive disclosure for tactical controls: show the full tactical board only at a tactical pause.
4. Keep critical live data above long-form commentary and optional detail.
5. Distinguish actual completed results from provisional live projections.
6. Use consistent spacing, text hierarchy, and clear active-state contrast.
7. Keep bottom navigation for compact phone layouts; do not combine it with a navigation rail.

## Follow-up validation
- Verify the matchday ticker with a full league round, fewer fixtures, and cup fixtures.
- Verify provisional table ordering after goals, draws and completed earlier rounds.
- Check narrow widths, landscape, large font scale, touch target size and Android Back behavior on a physical device.
