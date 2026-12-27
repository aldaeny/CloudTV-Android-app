# Hero carousel posters

Owner-supplied full-bleed posters for the Home carousel. Files are loaded at runtime and
sorted by name, so `hero_1` is the default page:

- `hero_1.jpeg` — the players poster (Vinicius, Bellingham and the Champions League stars) — default
- `hero_2.png` — the boxers poster
- `hero_3.jpeg` — the three UEFA trophies
- `hero_4.jpeg` — the Real Madrid squad poster

They rotate every 10 seconds with a quiet crossfade and fill the whole screen
(`ContentScale.Crop`, one full-viewport page, no letterboxing). The former CMS stadium
banner is no longer part of the Home carousel. Nothing is drawn when the folder is
missing or empty.
