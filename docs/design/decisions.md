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

## 2026-12-24 · Profiles use painted avatars, not photos
- Decided by: the designer
- Why: no paid Firebase Storage plan and nothing personal to store; a colour and motif fit the signboard look.
- Rejected: small photos in Firestore (more data per member, moderation questions); Firebase Storage (needs the Blaze plan).
- Rests on: the designer's answer on 2026-12-24.

## 2026-12-24 · The app keeps following the phone's text size
- Decided by: the designer
- Why: "keep it at 100" referred to the screenshots; people who set larger text still get it.
- Rejected: locking the app at 100%, which shuts out people who need large text.
- Rests on: the designer's answer on 2026-12-24.

## 2026-12-24 · Lorry-art frame, Rozha One wordmark, plaque buttons, block-print ground
- Decided by: the designer
- Why: requested in review of the first screenshots; extends the signboard direction toward Punjabi lorry art.
- Rejected: Yatra One, Bungee Shade and Modak for the wordmark.
- Rests on: the designer's review on 2026-12-24.

## 2026-12-24 · Avatars are a coloured initial; one black title bar; no pink trim
- Decided by: the designer
- Why: patterned avatars and pink trim read as busy; the offset shade on plaque lettering looked like a rendering glitch; the bar needed a colour of its own that is not Material's default.
- Rejected: patterned avatars (flower, sun, star, paisley, moon); partner-coloured top bars per board; offset drop shade on plaque text.
- Rests on: designer feedback on the revision-2 screenshots.

## 2026-12-24 · Payments count only once the receiver confirms; expense edits and deletes are logged
- Decided by: the designer
- Why: people can enter wrong amounts or claim a payment they didn't make. Bank SMS can't be read (Play policy, privacy, spoofable) and UPI apps give no proof for person-to-person payments, so the check is social and enforced by the server.
- Rejected: reading SMS; trusting the UPI app's response; a UPI reference number field (left out for now).
- Rests on: firestore.rules (settlements status, activity log with before/after snapshots checked against the real document).

## 2026-12-24 · Expenses whose payers or shares don't add up to the amount are left out when read
- Decided by: Claude (default)
- Why: firestore.rules cannot sum a map, so a faulty client could store such an expense; counting it would leave balances not adding up to zero for everyone in the group.
- Rejected: counting it anyway; showing it with a warning (left for later if it ever happens).
- Rests on: Validation.isConsistentExpense, LedgerPropertyTest.

## 2026-12-24 · Leaving and removing need a zero balance; the creator deletes instead of leaving
- Decided by: Claude (default)
- Why: a person who leaves with money owed would leave the others' totals unsettled with nobody to settle with. The rules already stop the creator leaving, because only the creator can delete the group.
- Rejected: leaving with a balance and a warning; handing the group to another member.
- Rests on: firestore.rules (group update), GroupSettingsMapperTest.

## 2026-12-24 · A group whose delete didn't finish is hidden from members and shown to its creator to finish
- Decided by: Claude (default)
- Why: a half-deleted group is missing some of its expenses, so its numbers would mislead members; the creator needs it to finish the delete.
- Rejected: hiding it from everyone (the creator couldn't finish); showing it to everyone.
- Rests on: FirestoreGroupRepository.deleteGroup, HomeViewModel.

## 2026-12-24 · The launcher icon is a peacock rupee coin with dotted trim, on marigold, with no shadow
- Decided by: the designer (removed the shadow)
- Why: it carries the rupee from the amount font and the board's paint and trim, so the icon reads as the same object as the app's boards and stays legible at 32px.
- Rejected: a coin split by a diagonal gap (read as a struck-through rupee, "no money"); a coin split down the middle (the gap merged with the rupee's stem); a black offset shadow under the coin (removed by the designer); the stock Android icon.
- Rests on: tools/make_launcher_icon.py, DESIGN.md (Colour, Lorry-art trim).

## 2026-12-24 · Plaque buttons press into their shadow instead of scaling
- Decided by: Claude (default)
- Why: the plaque already has a hard offset shadow, so moving into it reads as a physical press in the lorry-art world; a 0.97 scale fights the fixed shadow.
- Rejected: the 0.97 spring scale from the first DESIGN.md draft.
- Rests on: Lorry.kt PlaqueButton.

## 2026-12-24 · Expenses split two ways only: equally or by amounts
- Decided by: the designer
- Why: percent and shares were hard to understand; equal covers most bills and amounts covers the rest.
- Rejected: keeping percent and shares in the form.
- Rests on: ExpenseForm.kt. Expenses already saved as PERCENT or SHARES still load and count, and open as amounts when edited; firestore.rules still accepts those types, so no rules deploy is needed.

## 2026-12-24 · The app drops the lorry-art look for a modern pocket-ledger look
- Decided by: the designer ("ignore the lorry perspective, the app feels too basic")
- Why: the painted boards, trims and plaques read as decoration on a plain list; a flat black home card with lime for "yours", Bricolage Grotesque display type and white list cards on a warm grey ground make the amounts the loudest thing on screen.
- Rejected: refining the lorry art (the designer asked to move away from it).
- Rests on: DESIGN.md, Theme.kt, Surfaces.kt.

## 2026-12-24 · Home has three tabs: Home, Groups, Activity
- Decided by: Claude (default)
- Why: People and Recent made Home long enough that the group list needed its own place, and the activity feed covers every group, so it belongs beside them rather than inside one group.
- Rejected: one long Home (groups pushed below the fold); a navigation drawer (two taps, hidden).
- Rests on: HomeScreen.kt MainScreen.

## 2026-12-24 · People balances are the sum of each group's suggested payments
- Decided by: Claude (default)
- Why: the number on a person must match what Settle up asks for in each group; netting raw balances across groups would show amounts no single group can settle.
- Rejected: netting everyone's balances across groups into one plan (payments that cross groups can't be recorded).
- Rests on: Overview.kt PeopleBalances, OverviewTest.

## 2026-12-24 · Reminders go through WhatsApp's share screen, never sent by the app
- Decided by: Claude (default)
- Why: the person picks the chat and presses send, so nothing goes out on their behalf; no phone numbers are stored. The text is friendly and includes the sender's UPI ID so the friend can pay at once.
- Rejected: a wa.me link to a phone number (the app has no numbers); push notifications (needs a server).
- Rests on: Remind.kt, Overview.kt Reminders.

## 2026-12-24 · Repeating expenses are added by members' apps, not a server
- Decided by: Claude (default)
- Why: the app has no server code; any member's app adds due copies in a transaction with ids fixed by date, so two phones can't add the same copy, and the rules only let the next date move forward.
- Rejected: Cloud Functions on a schedule (needs the Blaze plan and a deploy); adding copies only on the creator's phone (nothing is added if they stop opening the app).
- Rests on: Recurrence.kt, FirestoreExpenseRepository.addDueCopies, RecurringRunner, firestore.rules (recurring), rules tests.

## 2026-12-24 · The launcher icon is a lime rupee coin on near-black
- Decided by: Claude (default)
- Why: it matches the home card's colours and the display font, and stays legible at 32px.
- Rejected: the peacock and marigold coin with dotted trim (lorry-art look, replaced).
- Rests on: tools/make_launcher_icon.py.
