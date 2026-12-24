# XpenseSplitter design system

## Idea

A pocket ledger for people who share money with friends. It opens on one answer, where you stand, set in large type on a black card. Below that are the people behind the number and what changed lately. Everything else is one tap away in the bottom navigation.

The surfaces are quiet: warm off-white or near-black ground, white or charcoal cards with generous radii, and one lime highlight reserved for your money. The personality comes from type. Amounts and headings are set in Bricolage Grotesque, a grotesk with ink-trap details, at heavy weights and tight tracking. Running text is in Figtree, which reads easily at small sizes. Each group has a soft tint picked from its id, so "Goa trip is the pink one" without anyone choosing.

Three rules apply on every screen:

- **The figure answers the question.** Wherever an amount answers "how much", it is the largest thing in its area. Amounts in rows and lists use tabular figures so they line up.
- **Lime means yours.** The highlight marks what belongs to you: your balance card, the selected tab, your share. Nothing decorative uses it.
- **Totals land exactly.** A split that has to add up shows its running remainder ("₹120 left to assign") until it reads "Adds up".

Never used: purple, gradients, glass, emoji as icons, cards inside cards, red for money owed.

## Colour

Owing is shown in warm amber, never in the error colour.

### Light

| Role | Value | Used for |
|---|---|---|
| background | #F4F3EF | screen ground |
| surface / surfaceContainerLowest | #FFFFFF | cards, fields, sheets |
| surfaceContainerLow / Container / High / Highest | #FAF9F6 / #EFEEE9 / #E8E7E1 / #E1E0DA | skeletons, pressed rows, offline bar |
| onSurface | #141414 | text |
| onSurfaceVariant | #62625D | secondary text, icons |
| outlineVariant | #E3E2DC | dividers, card hairlines |
| primary / onPrimary | #141414 / #FFFFFF | main buttons, links |
| secondaryContainer / onSecondaryContainer | #E4F7A0 / #1E2A00 | selected chips, segments, nav indicator |
| hero card | #151515, ink #FFFFFF, highlight #D7F36B | Home balance |
| owed | #157F4A | "you're owed", "get back" |
| owing | #A84B12 | "you owe" |

### Dark

| Role | Value |
|---|---|
| background | #0E0E0F |
| surface | #18181A |
| surfaceContainerLow / Container / High / Highest | #141416 / #1C1C1F / #242427 / #2E2E32 |
| onSurface / onSurfaceVariant | #F2F2EE / #A8A8A2 |
| outlineVariant | #2E2E32 |
| primary / onPrimary | #D7F36B / #141414 |
| secondaryContainer / onSecondaryContainer | #3A4A12 / #E4F7A0 |
| hero card | #D7F36B, ink #111111 |
| owed / owing | #7BDCA2 / #FFAB76 |

### Group and avatar tints

Six tints, each a card colour with its text ink. Groups get one by id. People pick one for their avatar in Profile.

| Name | Light card / ink | Dark card / ink |
|---|---|---|
| Marigold | #FBEAC0 / #4A3300 | #3A2C0A / #FFE19A |
| Peacock | #D8ECEA / #0B3B38 | #12302E / #B8EAE4 |
| Rani | #F6DDE7 / #5A1030 | #3A1424 / #FFC2D9 |
| Leaf | #DDEEDB / #163D19 | #17301A / #BFE8BC |
| Sky | #DCE9F7 / #0F2E4F | #142638 / #C4DEFF |
| Brick | #F7E0D6 / #4F1C0D | #3A1D13 / #FFC9B3 |

Every ink on its card passes 7:1. Owed and owing pass 4.5:1 on white and on the dark surface.

## Type

| Style | Font | Size / line | Weight | Tracking |
|---|---|---|---|---|
| Hero figure | Bricolage Grotesque | 52 / 56 | ExtraBold | −1.5 |
| Hero figure at 150% text | Bricolage Grotesque | 40 / 44 | ExtraBold | −1 |
| Screen title (headlineSmall) | Bricolage Grotesque | 26 / 32 | Bold | −0.5 |
| Card title (boardTitle) | Bricolage Grotesque | 24 / 28 | Bold | −0.5 |
| Section title (titleLarge) | Bricolage Grotesque | 20 / 26 | Bold | −0.3 |
| Amount entry | Bricolage Grotesque, tabular | 44 / 52 | SemiBold | −1 |
| Row title (titleMedium) | Figtree | 16 / 22 | SemiBold | 0 |
| Body (bodyLarge / bodyMedium) | Figtree | 16 / 24, 14 / 20 | Regular | 0 |
| Amount in a row | Figtree, tabular | 16 / 24 | SemiBold | 0 |
| Labels | Figtree | 14 / 20, 12 / 16 | SemiBold, Medium | 0.1 |

Both fonts are bundled under the SIL Open Font License, and both have the ₹ glyph.

## Space

4dp grid. Screen margins are 20dp. Cards have 20dp inner padding, sections are 28dp apart, and rows inside a card are 64dp minimum with 16dp side padding. Touch targets are at least 48dp.

## Shape

| Element | Radius |
|---|---|
| Hero and group cards | 28dp |
| List cards, sheets | 24dp |
| Fields | 16dp |
| Buttons, chips, segments, nav indicator | full pill |
| Avatars | circle |
| Group tiles | 14dp |

## Elevation

Flat: no shadows on cards. Cards separate from the ground by colour alone. The bottom bar sits on surface with a 1dp outlineVariant top hairline.

## Motion

Quick, interruptible, and only where it explains a change.

- **Screen changes:** shared axis X. The new screen slides 30dp in over 300ms (emphasised decelerate) and fades in after a 90ms wait. The old one fades out in 90ms and slides 30dp the other way over 250ms (emphasised accelerate). Back mirrors it, and predictive back scrubs it with the gesture.
- **Tab changes:** a 150ms cross-fade.
- **Balance changes:** when a balance changes on screen, the old figure slides 8dp up and fades as the new one comes in from 8dp below, over 180ms. There is no animation on first appearance.
- **Press feedback:** main pill buttons scale to 0.96 in 80ms and back in 160ms. Everything else uses the ripple.
- **Rows that leave or return:** the row fades over 150ms while its neighbours close or open the gap on a medium-low spring.
- **Haptics:** `Confirm` when an expense is saved, or a payment is recorded or confirmed; `Reject` when Save is pressed with an error.
- **Reduced motion:** every transition becomes a cut or a fade of 100ms or less.

## Navigation

A bottom bar with three destinations: **Home**, **Groups** and **Activity**. Profile opens from your avatar at the top of Home. Group, expense, settle-up, invite and settings screens open over the tabs without the bar. Back from Groups or Activity returns to Home, and Back from Home leaves the app.

## Components

**Hero card.** A 28dp card holding the balance. Home's is black with white text (lime in dark theme). A group's uses the group tint. It holds, in order: a context line ("Across 3 groups"), the sentence ("You're owed"), the figure, and up to two pill actions. TalkBack reads it as one sentence: "You're owed 1,240 rupees 50 paise across 3 groups."

**Pill button.** Height 56dp, full radius, Figtree SemiBold 16, icon 20dp. The main one is primary (black, or lime in dark theme). On the hero card it uses the card's ink colours inverted.

**List card.** A white rounded card holding rows, with hairline dividers inset 72dp. Sections on Home (People, Recent) and settings lists use it.

**Person row.** Avatar 40dp, then the name over "in Goa trip, Pune flat", then the balance words on the right. Tapping it opens the person sheet.

**Person sheet.** A bottom sheet with the person's net balance and their balance in each group, each with Settle up. When they owe you, it also has **Remind on WhatsApp**.

**Activity row.** A 40dp tinted circle with an icon (receipt for expenses, pencil for edits, trash for deletes, rupee for payments), the sentence "Bob added Wifi" over "Pune flat · 2h ago", and the amount on the right.

**Balance words.** Every balance comes with its words: "you're owed ₹600", "you owe ₹300", "settled". Owing never uses the error colour, an alarming icon or an exclamation mark.

**Group tile.** A 44dp rounded square in the group tint with the group's first letter in Bricolage Bold.

**Avatar.** A circle in the person's tint with their initial in Figtree Bold, in the tint's ink colour.

**Repeat tag.** A small repeat icon and "Monthly" or "Weekly", in labelMedium, on rows created by a repeating expense.

**Offline bar, Not synced mark, Remainder line and Date header** keep their earlier behaviour in the new type and colours.

**Empty state.** Centred in its card: a 56dp tinted circle with an outlined icon, a titleMedium line, one sentence, and up to two buttons.

**Feedback.** Snackbars for confirmations and Undo. Inline text under fields for errors. Dialogs only for discarding, deleting, leaving, removing a member, and stopping a repeating expense.
