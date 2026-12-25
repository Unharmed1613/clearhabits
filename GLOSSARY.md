# clearhabits

A plain habit app: people set up habits, check them off day by day and see how it is going. Terms marked "planned" are agreed but not part of the app yet.

## Language

### Habits and goals

**Habit**:
Something a person wants to do, or stop doing, regularly.
_Avoid_: Task, routine, activity

**Kind**:
How a **Habit** is recorded: check-off, or (planned) amount or **Abstinence**.
_Avoid_: Type, category

**Goal**:
How often a **Habit** should be done from a given day on: daily, on certain weekdays, or a number of days per week. A **Habit** has one **Goal** at a time but may have had others before.
_Avoid_: Target, schedule, frequency

**Weekly goal**:
A **Goal** that asks for a number of days per week without saying which days.

**Due day**:
A day on which the **Goal** asks for the **Habit**. A **Weekly goal** has no fixed due days.
_Avoid_: Scheduled day, active day

**Archived**:
Ended, but kept with its history. The **Streak** stands still, nothing reminds, and only looking at it, restoring and deleting are possible. After restoring, the days in between count as missed.
_Avoid_: Paused, inactive, hidden

**Order**:
The sequence people give their **Habits**. It holds everywhere: in the lists, in the widget and in the **Export**. New **Habits** come last.
_Avoid_: Sorting, ranking

### Recording

**Entry**:
What was recorded for one **Habit** on one calendar day.
_Avoid_: Log, completion, record

**Extra**:
An **Entry** on a day that is not a **Due day**. It is part of the history but not of the **Streak**.

**Fulfilled**:
A day or week in which the **Goal** was fully met. A partial amount is not fulfilled.
_Avoid_: Done, successful

### Streaks

**Streak**:
The number of **Fulfilled** periods in a row. Periods are **Due days**, or weeks for a **Weekly goal**.
_Avoid_: Chain, run

**Longest streak**:
The highest **Streak** a **Habit** has ever reached, kept visible after the **Streak** ends. Days and weeks are kept apart, as they do not compare.
_Avoid_: Record, best

**Neutral**:
A period that neither adds to a **Streak** nor ends it, such as the unfulfilled first week of a **Weekly goal**.
_Avoid_: Skipped

**Pause day** (planned):
A day marked as holiday or illness. An unfulfilled period containing one is **Neutral**.
_Avoid_: Rest day, freeze, skip

**Abstinence** (planned):
The **Kind** of a **Habit** a person wants to stop. Every day without a **Relapse** is **Fulfilled**.
_Avoid_: Bad habit, negative habit

**Relapse** (planned):
An **Entry** on an **Abstinence** habit. It ends the **Streak**.
_Avoid_: Failure, slip

### Keeping data

**Export**:
A JSON file with everything, which can be read back and then replaces all **Habits**. The CSV file is only for looking at.
_Avoid_: Sync

**Google backup**:
The backup Android makes of the app by itself. It is on unless switched off in the settings.

**Cloud backup**:
An **Export** the app puts into the person's own account at a cloud service by itself, one per day.
_Avoid_: Sync

### Reminding

**Open**:
Still to be done today: due and not checked off, or short of a **Weekly goal** and not checked off today. The **Reminder**, the **Evening notice** and the widget all mean this. The today screen also keeps a **Weekly goal** among the open ones after today's check, until the week is **Fulfilled**.
_Avoid_: Pending, missing

**Reminder**:
A notification for one **Habit** at its own time of day.

**Evening notice**:
One notification in the evening saying how many **Habits** are still open that day.
_Avoid_: Summary, daily reminder
