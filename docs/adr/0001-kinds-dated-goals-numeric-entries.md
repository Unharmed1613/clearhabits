# Habits have a kind, goals are dated, entries hold a number

Version 1.0 only checks habits off, but amounts, abstinence and pause days are agreed for later and must not force a rebuild of existing data. So a habit stores its kind, each goal is a row of its own with a "valid from" day, and an entry is one row per habit and local calendar day with a numeric value (checked = 1).

## Considered Options

- **Goal as columns on the habit, entry as a bare date.** Simpler for 1.0, but changing a goal would re-judge the past, and amounts would need a migration of every entry.
- **One table per kind.** Every list, streak and export would have to join all of them.

## Consequences

- Later features add columns with defaults or new tables: a target amount on the goal, a table for pause days, a table for day notes.
- An abstinence habit stores only relapses, so a missing entry means success there and failure everywhere else. Code must ask the kind before judging a day.
