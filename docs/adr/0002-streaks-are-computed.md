# Streaks are computed, never stored

Streaks are derived from goals and entries each time instead of being kept as a counter. Backfilling a day, importing data and adding pause days all change the past, and a stored counter would silently go wrong each time. The cost is reading a habit's history to show its streak, which is small: at most one entry per day.

## Consequences

- A streak counts due days for daily and weekday goals, and weeks for weekly goals. When a goal change switches between the two, a new streak starts, and the longest streak keeps its own unit.
- Weeks begin on the first day of the week of the system's region. Changing the region divides past weeks anew as well, so a streak in weeks can change.
