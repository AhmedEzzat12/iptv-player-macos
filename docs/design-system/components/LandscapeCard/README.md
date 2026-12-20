# LandscapeCard

A 16:9 card for episodes, Continue watching, channels and trailers. Its caption is always visible.

- **Size:** 248 × 140 dp, `radius-md`. Three and a half fit across a shelf.
- **Progress:** an optional `Progress` bar sits inside the art, inset by `space-3`, in `on-art` over a translucent track.
- **Focus:** the same lift as PosterCard (1.08, `shadow-focus`, sheen), and the caption nudges down 8 dp to make room.
- **Caption:** title in `headline` (truncated to one line), meta in `caption` and `ink-muted`.
- **You provide:** the art, title, meta and progress (0–100).
