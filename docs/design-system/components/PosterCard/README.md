# PosterCard

A 2:3 key-art card for browsing films and series. Its title appears only when the card is focused.

- **Size:** 132 × 198 dp, `radius-md`, `shadow-rest`. Six fit across a shelf.
- **Focus:** the art scales to `scale-focus` 1.08 with `shadow-focus` and a soft white sheen. The caption (`headline` title plus `caption` meta) fades in 8 dp below the card.
- **Art:** real key art should already include the title treatment. The `mq-card__art-title` text is only a fallback for missing art. While art loads, the card shows `surface-200`.
- **You provide:** the art URL, title, a one-line meta ("Film · 2024") and an accessible label.
