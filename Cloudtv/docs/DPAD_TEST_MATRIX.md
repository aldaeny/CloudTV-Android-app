# DPAD_TEST_MATRIX

Statuses: PASS / FAIL / BLOCKED / NOT TESTED / PARTIAL. This matrix has NOT been
executed on a TV emulator or device yet — every row below is NOT TESTED by
definition until an evidence link (logcat / screenshot) is attached.

## Screen: Categories (home)

| # | Scenario | Keys | Expected | Status | Evidence |
|---|---|---|---|---|---|
| 1 | Initial focus after launch | — | A focusable item highlighted (suggested: header play button) | NOT TESTED | — |
| 2 | Navigate header → search → pills → grid | DOWN ×N | Focus walks in RTL order, never trapped | NOT TESTED | — |
| 3 | Grid traversal | DPAD ×N | 2-column RTL walk; focus border visible, text never covered | NOT TESTED | — |
| 4 | OK opens a category | CENTER | Opens Live screen filtered | NOT TESTED | — |
| 5 | Bottom bar reachable | DOWN past grid end | Bar items focusable, active tab visible | NOT TESTED | — |
| 6 | Back from home | BACK | System back (no crash, sensible exit) | NOT TESTED | — |

## Screen: Live (channels + embedded player)

| # | Scenario | Keys | Expected | Status | Evidence |
|---|---|---|---|---|---|
| 7 | Grid focus → OK selects channel | CENTER | Player starts the channel, name updates | NOT TESTED | — |
| 8 | Fullscreen button focus + OK | — | Opens fullscreen player | NOT TESTED | — |
| 9 | Next-channel button | OK | Next channel in cyclic order (ch17→ch1) | NOT TESTED | — |
| 10 | Search field focus | OK | IME opens; typing filters grid | NOT TESTED | — |

## Screen: Fullscreen player

| # | Scenario | Keys | Expected | Status | Evidence |
|---|---|---|---|---|---|
| 11 | OK while controls hidden | CENTER | Controls appear (4s auto-hide afterwards) | NOT TESTED | — |
| 12 | Arrows while controls hidden | DPAD ×4 | Controls appear (no accidental channel switch) | NOT TESTED | — |
| 13 | Focus center play/pause | — | White circle focused (border visible on light background) | NOT TESTED | — |
| 14 | OK toggles play/pause | CENTER | Icon swaps, isPlaying flips | NOT TESTED | — |
| 15 | Prev/next while playing | focus + OK | Previous/next channel plays | NOT TESTED | — |
| 16 | Media keys | MEDIA_PLAY/PAUSE/NEXT/PREV | Same actions from remote media keys | NOT TESTED | — |
| 17 | Tools panel | DOWN from center | Lock/Info/Aspect/Tracks reachable, labels readable | NOT TESTED | — |
| 18 | Lock → unlock | OK on Lock, then find unlock | Controls lock; unlock affordance reachable; BACK also unlocks | NOT TESTED | — |
| 19 | Info dialog | OK on Info | Real values or "-", BACK/scrim closes | NOT TESTED | — |
| 20 | Aspect cycle | OK on Aspect | Fit→Fill→Zoom visible immediately | NOT TESTED | — |
| 21 | Tracks dialog | OK on Tracks | Only real tracks; auto option; BACK closes | NOT TESTED | — |
| 22 | BACK when controls visible | BACK | Exits to Live screen | NOT TESTED | — |
| 23 | BACK when hidden | BACK | Shows controls first (no abrupt exit) | NOT TESTED | — |

## Global

| # | Scenario | Keys | Expected | Status | Evidence |
|---|---|---|---|---|---|
| 24 | Tab switch across all 5 tabs | bottom bar + CENTER | Correct screen each time | NOT TESTED | — |
| 25 | Focus restoration | navigate away + BACK | Focus returns to a sensible item | NOT TESTED | — |
| 26 | Long D-pad walk (30 presses) | DPAD ×30 | No focus loss, no crash | NOT TESTED | — |
| 27 | Overscan check at 1080p | — | Nothing clipped at screen edges | NOT TESTED | — |
