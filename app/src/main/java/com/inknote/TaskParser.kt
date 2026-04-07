package com.inknote

import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Brian Tracy task management system.
 *
 * Tasks are parsed from markdown notes using this format:
 *   - [ ] (A) Must-do task with serious consequences
 *   - [ ] (B) Should-do task with mild consequences
 *   - [ ] (C) Nice-to-do, no consequences
 *   - [ ] (D) Delegate: task to hand off
 *   - [ ] (E) Eliminate: stop doing this
 *   - [x] (A) Completed task
 *   - [ ] [!] This is today's FROG (hardest/most important)
 *
 * Tasks without a priority default to (C).
 */

data class TracyTask(
    val text: String,
    val priority: Char,       // A, B, C, D, E
    val done: Boolean,
    val isFrog: Boolean,      // marked as today's "eat that frog"
    val sourceFile: File,
    val lineIndex: Int        // line number in file for toggling
)

object TaskParser {

    private val TASK_RE = Regex("""^(\s*)-\s+\[([ xX])]\s*(.+)$""")
    private val PRIORITY_RE = Regex("""^\(([A-E])\)\s*(.+)$""")
    private val FROG_RE = Regex("""^\[!]\s*(.+)$""")

    /** Parse all tasks from all notes. */
    fun allTasks(): List<TracyTask> {
        val files = NoteStore.notesDir.listFiles { f -> f.extension == "md" } ?: emptyArray()
        return files.flatMap { f -> parseTasks(f) }
    }

    /** Parse tasks from a single file. */
    fun parseTasks(file: File): List<TracyTask> {
        val lines = file.readLines()
        return lines.mapIndexedNotNull { idx, line ->
            val match = TASK_RE.find(line) ?: return@mapIndexedNotNull null
            val done = match.groupValues[2].lowercase() == "x"
            var content = match.groupValues[3].trim()

            // Check for frog marker
            var isFrog = false
            val frogMatch = FROG_RE.find(content)
            if (frogMatch != null) {
                isFrog = true
                content = frogMatch.groupValues[1].trim()
            }

            // Check for priority
            var priority = 'C' // default
            val prioMatch = PRIORITY_RE.find(content)
            if (prioMatch != null) {
                priority = prioMatch.groupValues[1][0]
                content = prioMatch.groupValues[2].trim()
            }

            TracyTask(content, priority, done, isFrog, file, idx)
        }
    }

    /** Get tasks grouped by ABCDE priority. */
    fun tasksByPriority(): Map<Char, List<TracyTask>> {
        val all = allTasks().filter { !it.done }
        return "ABCDE".associate { p -> p to all.filter { it.priority == p } }
    }

    /** Get today's frog (the one marked [!], or the top A-priority undone task). */
    fun todaysFrog(): TracyTask? {
        val all = allTasks().filter { !it.done }
        return all.firstOrNull { it.isFrog } ?: all.firstOrNull { it.priority == 'A' }
    }

    /** Toggle a task's done state in its source file. */
    fun toggleTask(task: TracyTask) {
        val lines = task.sourceFile.readLines().toMutableList()
        if (task.lineIndex >= lines.size) return
        val line = lines[task.lineIndex]
        lines[task.lineIndex] = if (task.done) {
            line.replaceFirst("[x]", "[ ]").replaceFirst("[X]", "[ ]")
        } else {
            line.replaceFirst("[ ]", "[x]")
        }
        task.sourceFile.writeText(lines.joinToString("\n"))
    }

    /** Generate today's daily plan template. */
    fun dailyPlanTemplate(): String {
        val dayFmt = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault())
        val today = dayFmt.format(Date())

        return """# Daily Plan: $today

## Eat That Frog
> Do your hardest, most important task FIRST before anything else.

- [ ] [!] (A) _Your frog here_

## ABCDE Priorities

### A — Must Do (serious consequences if not done)
- [ ] (A)
- [ ] (A)
- [ ] (A)

### B — Should Do (mild consequences)
- [ ] (B)
- [ ] (B)

### C — Nice to Do (no consequences)
- [ ] (C)
- [ ] (C)

### D — Delegate
- [ ] (D)

### E — Eliminate
- [ ] (E)

## Time Blocks
| Time | Block | Task |
|------|-------|------|
| 06:00-08:00 | Deep Work | Frog / A-tasks |
| 08:00-10:00 | Focus | A-tasks |
| 10:00-12:00 | Productive | B-tasks |
| 13:00-15:00 | Meetings | Calls / Collab |
| 15:00-17:00 | Admin | C-tasks / Email |

## Evening Review
- What did I accomplish today?
- What is my frog for tomorrow?
- Top 3 priorities for tomorrow:
  1.
  2.
  3.

#daily #plan
"""
    }

    /** Generate weekly review template. */
    fun weeklyReviewTemplate(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val cal = Calendar.getInstance()
        val endDate = fmt.format(cal.time)
        cal.add(Calendar.DAY_OF_YEAR, -6)
        val startDate = fmt.format(cal.time)

        return """# Weekly Review: $startDate to $endDate

## Wins This Week
-
-
-

## Incomplete / Carried Over
-
-

## 80/20 Analysis
> Which 20% of activities produced 80% of results this week?

**High-value activities:**
-

**Low-value time sinks to reduce:**
-

## Goal Progress
| Goal | Status | Next Action |
|------|--------|-------------|
| | | |
| | | |

## Lessons Learned
-

## Next Week's Top 3 Priorities
1.
2.
3.

## Next Week's Frog (Monday)
- [ ] [!] (A)

#weekly #review
"""
    }

    /** Generate daily journal template. */
    fun dailyJournalTemplate(): String {
        val dayFmt = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault())
        val today = dayFmt.format(Date())

        return """# Journal: $today

## Morning — Set the Tone
**How do I feel right now?**


**What am I grateful for today?**
1.
2.
3.

**What would make today great?**
-
-

**Daily affirmation:**
> I am

## Focus
**My #1 priority today (the frog):**


**If I could only accomplish ONE thing today, it would be:**


## Evening — Reflect

**3 wins today (big or small):**
1.
2.
3.

**What did I learn today?**


**What challenged me? How did I handle it?**


**What could I have done better?**


**Rate the day (1-10):** /10

**Why that score?**


## Ideas / Thoughts / Observations


## Tomorrow
**What's on my mind for tomorrow?**


**Tomorrow's frog:**
- [ ] [!] (A)

#journal #daily
"""
    }

    /** Generate shopping list template. */
    fun shoppingListTemplate(): String {
        val dayFmt = SimpleDateFormat("EEEE, MMMM d", Locale.getDefault())
        val today = dayFmt.format(Date())

        return """# Shopping List — $today

## Produce
- [ ]
- [ ]
- [ ]

## Meat / Protein
- [ ]
- [ ]

## Dairy / Eggs
- [ ]
- [ ]

## Pantry / Dry Goods
- [ ]
- [ ]

## Frozen
- [ ]

## Bread / Bakery
- [ ]

## Beverages
- [ ]

## Snacks
- [ ]

## Household / Cleaning
- [ ]

## Other
- [ ]

#shopping #list
"""
    }

    /** Generate goals template. */
    fun goalsTemplate(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val today = fmt.format(Date())

        return """# Goals — Updated $today

## 90-Day Goals
> Write clear, specific, measurable goals with deadlines.
> "A goal without a deadline is just a dream." — Brian Tracy

### Goal 1: _Title_
- **Deadline:**
- **Why:**
- **Key Results:**
  - [ ] (A)
  - [ ] (A)
  - [ ] (B)

### Goal 2: _Title_
- **Deadline:**
- **Why:**
- **Key Results:**
  - [ ] (A)
  - [ ] (A)
  - [ ] (B)

## Annual Goals
1.
2.
3.

## Someday / Maybe
-
-

#goals
"""
    }

    /** Meeting notes template. */
    fun meetingTemplate(): String {
        val dayFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        val now = dayFmt.format(Date())

        return """# Meeting: _Title_
**Date:** $now
**Attendees:**

## Agenda
1.
2.
3.

## Notes


## Decisions Made
-
-

## Action Items
- [ ] (A) _who_ —
- [ ] (B) _who_ —
- [ ] (B) _who_ —

## Follow Up
**Next meeting:**

#meeting
"""
    }

    /** Book / reading notes template. */
    fun bookNotesTemplate(): String {
        return """# Book: _Title_
**Author:**
**Started:**
**Finished:**
**Rating:** /10

## Why I Read This


## Key Ideas
1.
2.
3.

## Best Quotes
>
>
>

## How This Applies to My Life


## Action Items
- [ ] (B)
- [ ] (C)

## Summary (3 sentences)


#book #reading
"""
    }

    /** Habit tracker template. */
    fun habitTrackerTemplate(): String {
        val fmt = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
        val month = fmt.format(Date())

        return """# Habits — $month

## Daily Habits
| Habit | M | T | W | T | F | S | S |
|-------|---|---|---|---|---|---|---|
| Exercise | | | | | | | |
| Read 30min | | | | | | | |
| Meditate | | | | | | | |
| Journal | | | | | | | |
| No phone 1st hr | | | | | | | |
| Sleep by 10pm | | | | | | | |
| | | | | | | | |

> Mark with x for done, - for skip

## Streaks
- Exercise:
- Reading:
- Meditation:

## Monthly Reflection
**Best habit this month:**

**Hardest habit:**

**Adjust for next month:**

#habits #tracker
"""
    }

    /** Decision log template. */
    fun decisionTemplate(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val today = fmt.format(Date())

        return """# Decision: _Title_
**Date:** $today
**Deadline to decide:**
**Reversible?** Yes / No

## Context
_What situation prompted this decision?_


## Options

### Option A: _Name_
**Pros:**
-
-

**Cons:**
-
-

### Option B: _Name_
**Pros:**
-
-

**Cons:**
-
-

## 10/10/10 Analysis
- How will I feel about this in **10 minutes?**
- How will I feel in **10 months?**
- How will I feel in **10 years?**

## Decision


## Why


#decision
"""
    }

    /** Workout log template. */
    fun workoutTemplate(): String {
        val dayFmt = SimpleDateFormat("EEEE, MMMM d", Locale.getDefault())
        val today = dayFmt.format(Date())

        return """# Workout — $today

**Type:** Strength / Cardio / Flexibility / Mixed
**Duration:**
**Energy level (1-5):** /5

## Warmup
-

## Exercises
| Exercise | Sets | Reps | Weight | Notes |
|----------|------|------|--------|-------|
| | | | | |
| | | | | |
| | | | | |
| | | | | |
| | | | | |
| | | | | |

## Cardio
- **Type:**
- **Duration:**
- **Distance:**
- **Heart rate:**

## Cooldown / Stretch
-

## Notes
**How did it feel?**

**PRs or milestones?**

**Next session focus:**

#workout #fitness
"""
    }

    /** Project planning template. */
    fun projectTemplate(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val today = fmt.format(Date())

        return """# Project: _Title_
**Created:** $today
**Deadline:**
**Status:** Planning / In Progress / Done

## Objective
_What does success look like?_


## Why This Matters


## Scope
**In scope:**
-
-

**Out of scope:**
-

## Milestones
- [ ] (A) Milestone 1 —
- [ ] (A) Milestone 2 —
- [ ] (B) Milestone 3 —

## Tasks
### Phase 1
- [ ] (A)
- [ ] (B)
- [ ] (B)

### Phase 2
- [ ] (A)
- [ ] (B)

## Resources / Links
-

## Risks
-

## Notes


#project
"""
    }

    /** Recipe template. */
    fun recipeTemplate(): String {
        return """# Recipe: _Name_
**Servings:**
**Prep time:**
**Cook time:**
**Source:**

## Ingredients
-
-
-
-
-

## Instructions
1.
2.
3.
4.
5.

## Notes / Variations


**Rating:** /10
**Would make again?** Yes / No

#recipe #cooking
"""
    }

    /** Budget / expense tracker template. */
    fun budgetTemplate(): String {
        val fmt = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
        val month = fmt.format(Date())

        return """# Budget — $month

## Income
| Source | Expected | Actual |
|--------|----------|--------|
| | | |
| | | |
| **Total** | | |

## Fixed Expenses
| Item | Amount |
|------|--------|
| Rent / Mortgage | |
| Utilities | |
| Insurance | |
| Subscriptions | |
| **Total** | |

## Variable Expenses
| Category | Budget | Spent | Left |
|----------|--------|-------|------|
| Groceries | | | |
| Dining out | | | |
| Transport | | | |
| Entertainment | | | |
| Shopping | | | |
| Health | | | |
| **Total** | | | |

## Savings Goals
| Goal | Target | Progress |
|------|--------|----------|
| | | |
| | | |

## Notes


#budget #finance
"""
    }

    /** Travel packing list template. */
    fun packingTemplate(): String {
        return """# Packing List: _Trip Name_
**Destination:**
**Dates:**
**Weather:**

## Documents
- [ ] Passport / ID
- [ ] Boarding passes
- [ ] Hotel confirmation
- [ ] Insurance docs

## Electronics
- [ ] Phone + charger
- [ ] Laptop + charger
- [ ] Headphones
- [ ] Power bank
- [ ] Adapter / converter

## Clothing
- [ ] Underwear (x days)
- [ ] Socks (x pairs)
- [ ] Shirts
- [ ] Pants / shorts
- [ ] Jacket
- [ ] Sleepwear
- [ ] Shoes

## Toiletries
- [ ] Toothbrush / paste
- [ ] Deodorant
- [ ] Shampoo
- [ ] Medications
- [ ] Sunscreen

## Other
- [ ] Water bottle
- [ ] Snacks
- [ ] Book / Kindle
- [ ]

#travel #packing
"""
    }

    /** Brain dump / brainstorm template. */
    fun brainDumpTemplate(): String {
        val dayFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        val now = dayFmt.format(Date())

        return """# Brain Dump — $now

> Get everything out of your head. Don't filter, don't organize. Just write.

## What's on my mind?


## Ideas


## Worries / Stress


## Things I'm putting off


## Someday / Maybe


---

## Process (do this after dumping)
- [ ] Move actionable items to Daily Plan
- [ ] Star ideas worth exploring
- [ ] Let go of the rest

#braindump
"""
    }
}
