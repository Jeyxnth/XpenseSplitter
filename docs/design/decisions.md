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
