# XpenseSplitter flows and hierarchy

Product context: [context-xpensesplitter.md](context-xpensesplitter.md).

## Navigation

One back stack under a bottom bar with three tabs: Home, Groups, Activity. Profile is the avatar on Home. Back from Groups or Activity returns to Home; back from Home leaves the app.

```
Splash ─┬─ (no session) ─ Sign in ─┬─ Create account
        │                          └─ Reset password
        └─ (session) ──── Main ─┬─ Home tab ─┬─ Person sheet ─┬─ Settle up (per group)
                                │            │                └─ Remind on WhatsApp
                                │            └─ Recent ── Activity tab
                                ├─ Groups tab ─ Group ─┬─ Add expense / Edit expense
                                │         ├─ Expense details ── Edit
                                │         ├─ Settle up ── Record payment
                                │         ├─ Invite (share · QR)
                                │         └─ Group settings (rename · members · repeating · leave · delete)
                                ├─ Activity tab ─ Expense details / Group
                                ├─ New group ── Invite
                                ├─ Join group (code · scan) ── Preview ── Group
                                └─ Profile
```

- Launch with a stored session goes straight to Home; the splash screen stays only until Firebase has restored the user (a local read).
- Signing out clears the back stack to Sign in. Signing in replaces Sign in with Home, so back from Home leaves the app.
- Predictive back works on every pushed screen; a form with unsaved input asks "Discard this expense?" on back.

## Auth

**Sign in.** Email, password, "Sign in". Below: "Create an account", "Forgot password?". "Continue with Google" appears above the fields only when Google sign-in is configured.

**Create account.** Name, email, password (at least 6 characters, shown as a hint before the first error). Name is required because group members see it.

**Reset password.** Email prefilled from Sign in. After sending: "If an account exists for priya@example.com, a reset link is on its way. Check spam too." The same message shows whether or not the account exists.

| Condition | Message, inline under the field or form |
|---|---|
| Malformed email | "Enter an email like name@example.com." |
| Wrong email or password | "That email and password don't match. Try again or reset your password." |
| Email already registered | "There's already an account with this email. Sign in instead." with a "Sign in" action |
| Weak password | "Use at least 6 characters." |
| Offline | "You're offline. Connect to sign in." |
| Too many attempts | "Too many tries. Wait a few minutes or reset your password." |
| Google cancelled | Nothing shown. |

The submit button shows a progress indicator in place of its label and stays the same size; fields stay editable.

## Home

Hierarchy, top to bottom:

1. **Greeting** "Hi, Asha" and the avatar, which opens Profile.
2. **Overall position** on the black card. One sentence and one amount: "You're owed ₹1,240.50", "You owe ₹380", "You're all settled up". Context: "Across 3 groups". When money goes both ways, two pills under it: "Owed to you ₹900" and "You owe ₹760".
3. **People.** One row per person I owe or who owes me, netted across every group we share: avatar, name, "in Goa trip, Pune flat", "you're owed ₹600" / "you owe ₹300". People owed to me come first. The numbers are the sum of each group's suggested payments that involve me, so they match what Settle up asks for. Nobody square appears; with nobody left: "All square with everyone".
4. **Recent.** The five newest items from the Activity tab, then "See all activity".

Tapping a person opens a **person sheet**: "Asha owes you ₹140.25", then each group with its own balance and "Settle up", and, when they owe me, "Remind on WhatsApp".

**Remind on WhatsApp** opens WhatsApp (or WhatsApp Business) with the text ready; the person picks the chat and sends it. Without WhatsApp the system share sheet opens. The text: "Hi Asha! Just a gentle reminder from XpenseSplitter: ₹600 for Pune flat. My UPI ID: … Thanks!" With several groups it lists each; when money goes both ways it shows both sides ("₹140.25 overall: ₹1,000.25 for Goa trip, less ₹860 I owe you for Pune flat."). The UPI line appears only when I have one. The same button is on Settle up when the other person owes me.

**Groups tab.** The group list: name, member count, my balance in words, "Not synced" mark. "Join with a code" at the top; "New group" floating button.

**Activity tab.** Everything from all my groups, newest first, under date headers: expenses added, edited and deleted; payments recorded, waiting, confirmed and declined. Each row: what happened ("Bob added Wifi", "You paid Asha", "Bob says they paid you"), group and time ("Pune flat · 1h ago · Repeating"), the amount, and what it meant for me ("you owe ₹400"). Tapping an expense opens its details; anything else opens the group.

| State | Shown |
|---|---|
| Loading (first launch, no cache) | Skeleton rows; the card reads "Loading your groups". |
| Empty | "No groups yet" · "Make a group for a trip, a flat or a dinner, then share its code." · "New group" · "Join with a code" |
| No activity | Activity tab: "Nothing yet" · "Expenses and payments from all your groups show up here." |
| Offline | A quiet bar under the top bar: "Offline. Changes will sync when you're back." Data from the cache stays fully usable. |
| Error (listener denied/failed) | "Couldn't load your groups." · "Try again" |

## Group

Hierarchy:

1. **My balance in this group**, as on Home, with the one person I'd pay or be paid by: "You owe Rahul ₹300" or "Asha and Rahul owe you ₹600". Primary action beside it: "Settle up" (shown when anyone in the group has a non-zero balance).
2. **Add expense**: an extended floating button, "Add expense", always reachable by the thumb.
3. **Tabs**: Expenses · Balances. Expenses is default.
   - **Expenses**, grouped under date headers ("Today", "Yesterday", "Mon 21 Dec", "21 Dec 2025" for other years). Row: category mark, title, "Asha paid ₹900", my effect on the right ("you owe ₹300" / "you lent ₹600" / "not involved"). Settlements appear in the same list as "Rahul paid Asha ₹300".
   - **Balances**: every member and every past member with a non-zero balance, largest first; then "Suggested payments" from the settlement plan.
4. **Overflow menu**: Invite people · Group settings.

Group settings: name (editable), repeating expenses (each with what, how much, how often, next date, and "Stop"), members list with "Remove" for the creator (shown only for zero-balance members, otherwise "Settle up first"), invite code, "Leave group" (non-creators), "Delete group" (creator).

| State | Shown |
|---|---|
| Just created, only me | "It's just you so far" · "Invite people" (primary) · "Add an expense anyway" |
| No expenses, several members | "No expenses yet" · "Add the first one: it takes an amount and a title." |
| Removed from the group / group deleted while open | Return to Home with a snackbar: "You're no longer in Goa trip." |
| Offline | Same bar as Home. Pending rows show "Not synced" under the amount. |

Leaving or removing someone requires a zero balance. With a non-zero balance the action is shown disabled with the reason: "You owe ₹300 here. Settle up before leaving."

Deleting a group: dialog "Delete Goa trip?" · "This removes the group, its 42 expenses and payments for everyone. It can't be undone." · "Delete group" / "Cancel". Requires a connection; offline it says "Deleting needs a connection so everyone's copy is removed." While deleting, the dialog shows progress and cannot be dismissed. A failure says "Deleting stopped partway. Try again to finish." and retries from where it stopped.

## Add and edit expense

One screen, amount first.

1. **Amount**: large numeric field, focused with the number keyboard open on arrival. ₹ prefix. Accepts paise.
2. **What was it for**: title, single line. Category chips sit under it, defaulting to General; picking one is optional.
3. **Paid by / Split** summary line: "Paid by you · Split equally among 4". Tapping either opens the split sheet. These defaults mean the simple case is amount, title, Save.
4. Date (defaults to today), note (optional, collapsed).
5. **Save** in the top bar and as the keyboard's Done action.
6. **Repeat** (new expenses only): "Doesn't repeat" · "Every week" · "Every month", with a line saying when the next one comes: "Added again on the 24th of each month. Next: Sun 24 Jan 2027."

**Repeating expenses.** Saving with a repeat adds the expense now and sets up the repeat in the same write. When the next date arrives, the first member's app to open with a connection adds the copy, with the same payer and split, dated on its day; every member's app can do it, and two apps can't add the same copy. After a gap, every missed copy is added (up to 12 at a time). A monthly repeat on the 31st lands on the last day of shorter months. Copies are ordinary expenses tagged "Repeating", so they can be edited or deleted one by one. "Stop" in Group settings ends future copies and keeps the ones already added. If someone in the split leaves the group, the repeat pauses ("Paused: someone in it has left the group") until it is stopped and set up again.

The split sheet (one step away):
- **Paid by**: "You" by default; choosing "Several people" shows an amount per person and "₹120 left to assign".
- **Split**: segmented control Equally · Amounts. Expenses saved earlier as percent or shares open as Amounts with the same rupees. Each member row has a checkbox (Equally) or a field. A live line at the bottom: "₹120.00 left to assign" / "₹40.00 too much" / "Adds up". Save stays enabled; tapping it with a mismatch scrolls to that line and states it.
- Leftover paise in an equal split go to people in name order; the person sees the exact shares before saving.

Validation (inline, on Save):
- Amount empty or 0: "Enter an amount."
- Over ₹100 crore: "That's more than this app can split."
- Title empty: "Add a short title, like Dinner or Cab."
- Nobody in the split: "Pick at least one person to split with."

Saving never waits for the network: the screen closes, the expense is in the list at once, marked "Not synced" until the server confirms. If the server later rejects it (for example the person was removed from the group), a snackbar says "Couldn't save Dinner. You may no longer be in this group."

Edit opens the same screen filled in. Only the person who added it or the group creator sees Edit and Delete. If a past member is part of the expense they stay in the split, labelled "(left)".

## Expense details

Title, amount, date, category, note. "Paid by" list with amounts. "Split" list with each person's share, my row first and labelled "You". "Added by Asha · 21 Dec". Edit and Delete for those allowed.

Delete returns to the group and shows a snackbar "Deleted Dinner" with "Undo" for about 6 seconds. The row is hidden at once and the delete is sent when the snackbar ends.

## Settle up

1. **Suggested payments involving me**, then the rest of the group's suggestions. Each: "You pay Rahul ₹300".
2. Tapping a suggestion opens **Record a payment**: from, to, amount (prefilled, editable for partial payments, never above the suggestion without a note "This is more than you owe Rahul").
3. If the payee has a UPI ID: "Pay with Google Pay" opens a `upi://pay` link in Google Pay with the payee address, name, amount and the group as the note. "Use another UPI app" offers every other UPI app on the phone. Without Google Pay the button is "Pay with UPI" and opens the app picker. "Copy UPI ID" and "Show QR" sit below, because some UPI apps refuse these links. With no UPI app at all: "There's no UPI app on this phone…"
   If the payee has no UPI ID and Google Pay is installed: "Open Google Pay" opens it, to pay by phone number or QR. Otherwise: "Kabir hasn't added a UPI ID yet. Pay them another way, then record it below."
4. After returning from the UPI app, the screen asks "Did the payment go through?" · "Yes, record ₹300" / "Not yet". Nothing is recorded without that tap.
5. "Record payment" also exists without UPI, for cash.
6. **History**: recorded payments, newest first, each deletable by whoever recorded it or by the group creator, with undo.

## Invites

- **Invite screen** (after creating a group and from the group menu): the code in large type "ABCD-2345", a QR code of the code, "Share invite" (system share sheet), "Copy code".
- Share text: "Join Goa trip on XpenseSplitter. Open the app, tap Join with a code and enter ABCD-2345."
- **Join screen**: code field (8 characters, accepts lower case, spaces and dashes, rejects 0/O/1/I/L with "Codes don't use 0, O, 1, I or L. Check the code again."), "Scan a QR code". After 8 valid characters it looks the code up.
- **Preview**: "Join Goa trip?" · "Your name, Priya, will be shown to the group." · "Join group" / "Cancel".

| Condition | Message |
|---|---|
| Offline | "Joining needs a connection. Your code is kept here." |
| Unknown code | "No group has this code. Check it with whoever sent it." |
| Already a member | Opens the group with "You're already in Goa trip." |
| Scanner unavailable or cancelled | Return to the code field; unavailable says "Scanning isn't available on this phone. Type the code instead." |

## Profile

Name (required), email (read only), UPI ID (optional) with the helper "Members of your groups will see this so they can pay you." Theme: System · Light · Dark. "Sign out".

A name change saves locally and updates my entry in every current group; old expenses show the new name because they store my UID.

## Offline, everywhere

- Reads come from the cache first; there is never a spinner when cached data exists.
- Writes (add, edit, delete, settle, rename, profile) apply locally and never block the screen.
- A small "Not synced" label sits on each pending item; the offline bar appears only while the device has no validated connection.
- Join and group deletion need a connection and say so before the person starts.

## Edge cases that change a decision

- **Payer outside the split**: allowed; the payer is owed the full amount.
- **Someone left**: their name stays on old expenses with "(left)"; they appear in Balances only while non-zero; they can't be picked for new expenses.
- **Two people with the same name**: rows add the email's first letters only in pickers where both appear ("Rahul (ra…)"); identity is the UID.
- **One-member group**: balance is always settled; Settle up is hidden; the group prompts to invite.
- **Large font (200%)**: amounts wrap below names instead of truncating; the balance sentence wraps; top-bar actions move to the overflow menu.
- **Rejected background write**: one snackbar per failure with what failed, never a silent revert.
