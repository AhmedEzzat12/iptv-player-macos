# Progress

A 4 dp pill bar showing how much has been watched.

- **On the page:** a `line` track with an `accent` fill.
- **Inside artwork** (on cards): a translucent light track with an `on-art` fill, inset by `space-3` from the card edges.
- **Hide it** below 2% and above 95% watched. Above 95% the card shows "Watched" in its meta instead.
- **You provide:** a value from 0 to 100. Expose it as `role="progressbar"` with `aria-valuenow`.
