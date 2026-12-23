# An import replaces everything

The JSON export is a full backup, and reading one puts it in the place of all habits after a question that says so. Nothing is merged: habits have no identity across devices, two may share a name, and one may have been renamed since, so any match would be a guess that mixes two histories without a way back.

## Considered Options

- **Merge by name.** Joins habits that only happen to share a name and doubles those that were renamed.
- **Add as new habits.** Reading the same backup twice would double everything.
- **Import CSV as well.** It holds neither goals, colours nor reminders, and spreadsheets rewrite dates when saving. It is there to look at only.

## Consequences

- The file is checked completely before the question is asked, and habits are replaced in one transaction. A damaged file changes nothing.
- The format is a public contract, described in `docs/export-format.md`.
