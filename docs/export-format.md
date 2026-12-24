# clearhabits export format (JSON)

The JSON export is the full backup of clearhabits and the only file it reads back (ADR 0004). It is a public
contract. File name: `clearhabits-YYYY-MM-DD.json`, UTF-8.

## Conventions

- Days are ISO 8601 strings: `2026-12-22`, from 1970 to 2100. Times of day are `HH:mm`.
- Days are calendar days where the person was; only `createdAt` is a point in time.
- Fields marked optional may be missing or `null`. Readers must ignore unknown fields.

## Version policy

`formatVersion` is an integer, currently `1`. Adding optional fields keeps the version. Any change an older
reader would misread (renamed or removed field, changed meaning, a new `kind` or form of `goal`) increases it.
A reader rejects a file whose `formatVersion` is higher than it knows, and must check `app` and this before
reading anything else.

## Example

```json
{
  "app": "clearhabits",
  "formatVersion": 1,
  "settings": { "eveningNotice": false, "eveningTime": "20:00" },
  "habits": [
    {
      "name": "Run", "kind": "check_off", "color": "teal", "symbol": "run",
      "reminderTime": "08:00", "createdAt": "2026-12-10T09:00:00Z", "archivedOn": null,
      "goals": [ { "validFrom": "2026-12-10", "goal": "weekdays:1,3,5" } ],
      "entries": { "2026-12-16": 1.0 }
    }
  ]
}
```

## Top level

| Field | Type | Meaning |
|---|---|---|
| `app` | string | Always `clearhabits`, in every version. A file without it, or with another name, is not a backup of this app |
| `formatVersion` | int | `1` |
| `settings` | object | App settings, see below |
| `habits` | array | All habits, archived ones included, in the order the app shows them |

## `settings`

| Field | Type | Meaning |
|---|---|---|
| `eveningNotice` | bool | Evening notice switched on |
| `eveningTime` | time | When it comes |

## `habits[]`

| Field | Type | Meaning |
|---|---|---|
| `name` | string | Not blank |
| `kind` | string | `check_off` |
| `color` | string | `blue`, `teal`, `green`, `olive`, `orange`, `red`, `pink`, `violet`. A reader shows an unknown one as blue |
| `symbol` | string | A key such as `run` or `read`. A reader shows an unknown one as a check mark |
| `reminderTime` | time, optional | Missing: no reminder |
| `createdAt` | instant | UTC, `2026-12-10T09:00:00Z`. |
| `archivedOn` | day, optional | Last day of an archived habit; missing for a current one |
| `goals` | array | At least one `{ "validFrom": day, "goal": goal }`. A goal holds from `validFrom` until the next one; no two share a `validFrom` |
| `entries` | object, optional | Value per day, above 0; checked off = `1.0`. A day without an entry was not checked off |

A `goal` is `daily`, `weekdays:` with one to six ISO weekday numbers (Monday = 1), or `weekly:` with the number
of days per week, 1 to 6.

## Not exported

Streaks are computed (ADR 0002). Which reminders have been shown is state of the device.

## Import

Importing takes over the settings and replaces all habits in one transaction. A file that is not valid JSON, does
not name this `app`, has a higher `formatVersion` or contains an invalid value changes nothing. Files above 8 MB
are not read.

## CSV

The CSV export is for spreadsheets: one line per day, one column per habit, `1` = checked off, `0` = missed,
empty = not due or still open. It cannot be imported and is not part of this contract.
