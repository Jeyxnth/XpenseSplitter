## 2026-12-24 · Any current member can rename a group
- Decided by: Claude (default)
- Why: trip groups are informal; renaming is harmless and reversible.
- Rejected: creator-only rename, which blocks groups whose creator is unavailable.
- Rests on: context-xpensesplitter.md, Users

## 2026-12-24 · The group creator cannot leave; they can delete the group
- Decided by: Claude (default)
- Why: the creator is the only person allowed to delete the group and its data; letting them leave would leave the group undeletable.
- Rejected: creator transfer, which adds a flow this app's size doesn't need.
- Rests on: firestore.rules, groups update rule

## 2026-12-24 · Expense deletion waits for the undo window before writing
- Decided by: Claude (default)
- Why: re-creating a deleted expense would fail the rules when the group creator deleted someone else's expense, so undo must happen before the write.
- Rejected: delete then re-create on undo.
- Rests on: firestore.rules, expenses create rule

## 2026-12-24 · Leftover paise go to participants in name order
- Decided by: Claude (default)
- Why: a fixed order everyone can see on screen; UIDs are random to people.
- Rejected: UID order; payer first.
- Rests on: SplitCalculator

## 2026-12-24 · No bottom navigation
- Decided by: Claude (default)
- Why: there is one top-level destination; tabs would be empty.
- Rejected: Home · Activity · Profile tabs; an activity feed is out of scope.
- Rests on: brief, Features
