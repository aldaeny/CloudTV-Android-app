# Hero carousel posters

Drop owner-supplied full-bleed posters here as `hero_1.png`, `hero_2.png`, …
(also accepted: `.jpg`, `.jpeg`, `.webp`). They are loaded at runtime — no rebuild
of any screen logic is needed beyond shipping the file — and join the CLOUDTV CMS
hero slide in the Home carousel, rotating every 10 seconds with a quiet crossfade.

Posters are displayed with ContentScale.Crop at 400dp height, full width. Nothing
is drawn when the folder is missing or empty.
