# ListRow

A full-width row for settings and menus, with an optional value, chevron or switch.

- **Size:** at least 56 dp tall, `space-6` side padding, `radius-md`. Rows are separated by `space-1`, with no dividers.
- **Focus:** the row fills with `focus-surface`, text turns `on-focus`, it scales by 1.02 (rows are wide, so the lift is subtle) and gets `shadow-focus`.
- **Trailing:** a value in `callout` and `ink-muted` with a chevron (opens a sub-page), or a switch (OK toggles it in place). An "on" switch uses `accent`.
- **Width:** 480 dp. Put lists in the left half of the screen, with a preview or description on the right.
- **You provide:** the label, plus an optional value or switch state.
