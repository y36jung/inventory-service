# Progress

One entry per closed ticket. Scores are out of 10, against the standard of an engineer who owns the ticket. A 5 means getting there with a lot of prompting, and an 8 means being able to lead it.

## Ticket 0: Replace the inventory spreadsheet

Closed 2026-12-29. No earlier ticket to compare with.

| Area | Score | Evidence |
|---|---|---|
| Diagnosis | 7 | Understood the "who and why" problem straight away. First read the scanner team's request as clearer wording, when they needed errors an app can read. Explained the slow history page correctly, including why the other lookups were fast. |
| Design thinking | 8 | Treated receiving and correcting differently, with a clear reason. Reached the ideas behind optimistic locking and request keys before knowing the names. Proposed the history index and its trade-off. |
| Planning | 5 | The first proposal had no tables, endpoints, technology choices, rejected alternative or build steps. Most gaps came up through questions, and Claude drafted several sections. |
| Code review | 7 | Asked what else could reach a `catch` block, had an unnecessary error handler removed, and noticed that corrections used a lock the design hadn't mentioned. |
| Ownership | 7.5 | Three correct answers in the ownership check. Two left out part of how it works. |
| Responding to feedback | 8 | Later answers were clearly better than early ones, especially on simultaneous edits and indexes. |

**Numbers**

- Proposal: two "changes needed" verdicts, then settled question by question.
- First review: 8 questions and 6 missing sections.
- Undecided decisions that came up during the build: 2 (upper or lower case SKUs, and speeding up history). Claude also made several smaller choices, such as maximum lengths and page size, and reported them after each step.

**Caught himself**

- History must be impossible to edit, enforced by the database
- Starting stock counts as a movement
- An outdated correction must be rejected, including after a delivery
- `stock_id` wasn't needed
- A retried receipt needs a unique key from the sender (after being shown the retry problem)

**Caught for him**

- A foreign key doesn't stop duplicate rows, and neither does a composite unique rule
- A table's owner can undo its own restrictions
- The scanner had no way to get from a SKU to a product
- A receipt sent twice would count twice

**Result:** 500 requests per second on every action, with p95 at or under 2 ms on a laptop. The history index cut p95 from 1,795 ms to 1.4 ms.

**Work on next:** before sending a proposal, write down assumptions, tables, endpoints and failure cases. For every change that saves data, ask what happens if it fails halfway, what happens if two people do it at once, and what enforces the rule.
