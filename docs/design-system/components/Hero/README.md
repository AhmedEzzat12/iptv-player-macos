# Hero

The full-bleed billboard at the top of Home: key art, a scrim, and the title, metadata and actions in the lower left.

- **Size:** full width, about 80% of the screen height (432 dp). Art bleeds past the safe area, but the text block stays inside `safe-x`.
- **Scrim:** a `scrim` gradient from the left and from the bottom keeps the `on-art` text readable on any key art. It looks the same in both themes.
- **Content order:** overline (`overline`), then title (a title-art image if you have one, otherwise `hero` 44/48), then the meta row and badges, a two-line synopsis, and actions (Play first, which also gets initial focus).
- **Rotation:** up to 5 items. Auto-advance every 8 s only while the hero is *not* focused, and never under Reduce Motion. The dots in the lower right show position.
- **You provide:** the art, title or title art, meta, synopsis and actions.
