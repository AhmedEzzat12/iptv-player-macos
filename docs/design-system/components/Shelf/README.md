# Shelf

A horizontal row of cards under a `title-3` heading. Shelves are the main building block of every browse screen.

- **Layout:** the heading starts at `safe-x`, then `space-6`, then a track of cards with a `space-5` gutter. Allow `space-8` between shelves so the focus lift never overlaps the next heading.
- **Peek:** the track is wider than the screen and the last card is cut off by the edge on purpose. Never centre a shelf.
- **Scrolling:** the focused card stays pinned at `safe-x` and the row scrolls underneath it. In Compose, use `LazyRow` with `contentPadding = PaddingValues(horizontal = 48.dp)` plus `Modifier.focusRestorer()`.
- **Mix:** use one card type per shelf.
- **You provide:** the heading and the items.
