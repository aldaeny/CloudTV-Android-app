# Visual QA — Cloudtv rebuild vs the four reference screenshots

Filled from the real emulator screenshots produced by the qa-cloudtv workflow
(artifact: cloudtv-rebuild-screenshots). No mockups and no AI-generated images are
used as evidence; live stream content differences (what the video shows) are
excluded from layout comparison by design.

## Status: PENDING CI RUN

Planned comparison table (one row per captured screen):

| Element | Reference | Implemented | Difference | Action |
|---|---|---|---|---|
| Background gradient | measured from image 4 | from screenshots | — | — |
| Category card | image 4 | from screenshots | — | — |
| Channel card | image 3 | from screenshots | — | — |
| Embedded player | image 3 | from screenshots | — | — |
| Fullscreen controls | image 1 | from screenshots | — | — |
| Clean playback | image 2 | from screenshots | — | — |
| Bottom bar | image 4 | from screenshots | — | — |
| Typography weight/size | visual match | from screenshots | — | — |

Known intended deltas (documented up front, not discovered by the QA pass):

- Real channel count (17) replaces the reference's placeholder count.
- Category artwork and channel logos are placeholders (missing assets).
- Third shortcut pill is Settings, not a program guide (no EPG data exists).
- Reference typeface unavailable; system sans-serif tuned to match weights.

TV (Android TV) screenshot verification is NOT performed by this run: the CI
emulator is a phone profile. D-pad behaviour is implemented and compiled but
TV-layout screenshots must come from a TV emulator/device before any claim.
