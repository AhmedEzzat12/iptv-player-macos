# Button

A pill-shaped action that rests on translucent `material` and turns solid `focus-surface` when focused.

There is no "primary" colour variant, which follows the Apple TV pattern: the button that matters most is the one that gets **initial focus**, and focus is what makes it stand out. Put that button first (leftmost).

- **Sizes:** 48 dp tall with 28 dp side padding; the icon-only button is 48 × 48. Label in `headline` (18/24, 600).
- **Focus:** `scale-control` 1.05, `shadow-focus`, fill `focus-surface`, text `on-focus`.
- **Over artwork:** wrap the group in `.mq-on-art` so the resting fill stays dark in both themes.
- **Disabled:** `aria-disabled="true"` at `opacity-disabled`. It stays focusable so the D-pad path never skips.
- **Copy:** a verb, one to three words, sentence case ("Play", "Resume", "Add to list").
- **You provide:** the label, an optional 24 dp icon (Material Symbols Rounded) and an `aria-label` for icon-only buttons.
