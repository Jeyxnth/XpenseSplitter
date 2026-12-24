# XpenseSplitter design system

## Idea

Indian shop signboards: a flat field of enamel paint, the shop's name lettered in heavy condensed capitals with a solid painted shade, a thin pinstripe set in from the edge. You read them from across the street.

In this app the board carries one thing: where you stand. "You're owed ₹1,240.50" is painted on the board at the top of Home and of each group, big enough to read at arm's length while standing in a moving bus. Everything below the board is plain working Material: rows on a limewash ground, standard buttons, tabs, sheets and snackbars. The signboard is the only ornament, and it only ever shows a balance.

Each group gets its own paint, the way each shop on a street has its own board. Its colour is picked from six enamels by the group id, so a person learns "Goa trip is the pink one" without being asked to choose.

Three disciplines carry through every screen:

- **The figure answers the question.** Wherever an amount answers "how much", it is the largest thing in its area and uses tabular figures.
- **One ink means yours.** The board paint marks only what belongs to you: your balance, your share, your row. Nothing else borrows it.
- **Totals land exactly.** Any list that has to add up shows its running remainder, right-aligned against the margin ("₹120 left to assign"), until it reads "Adds up".

What it refuses: a white fintech card with a green or red number under a purple bar; gradient washes; glass; emoji as icons; cards inside cards; rounded boxes around everything.

## Colour

Strategy: full palette. A limewash ground and neutral rows carry the work. Six enamel paints carry the boards and group chips. Two state inks carry owed and owing, and they are always paired with words and a sign.

### Light

| Role | Hex | Use |
|---|---|---|
| background | `#F2F3EE` | Limewash ground |
| surface | `#FAFBF7` | Sheets, dialogs, top bar off-board |
| surfaceContainerLow | `#EEF0E9` | Text fields, segmented controls |
| surfaceContainer | `#E8EBE3` | Selected row, chips |
| surfaceContainerHigh | `#E1E4DC` | Menus |
| onSurface | `#1A1C18` | Primary text |
| onSurfaceVariant | `#454A42` | Secondary text |
| outline | `#737970` | Field borders |
| outlineVariant | `#C5C9BF` | Dividers |
| primary | `#00626C` | Peacock enamel: FAB, primary buttons, selection |
| onPrimary | `#FFFFFF` | |
| primaryContainer | `#B5ECF2` | Tonal buttons, selected chips |
| onPrimaryContainer | `#00262A` | |
| secondaryContainer | `#FFE08A` | Highlights of "yours" off-board |
| onSecondaryContainer | `#261A00` | |
| error | `#B3261E` | Form errors only, never balances |
| owed ink | `#1E6B30` | "you're owed", "you lent" |
| owing ink | `#8A4A00` | "you owe", "you borrowed" |

### Dark

The scene is a dim auto-rickshaw or a dorm at midnight: low light, the phone at minimum brightness. Boards become the night version of their paint, deep enamel with lit lettering, so the brightest thing on screen is still the figure.

| Role | Hex |
|---|---|
| background | `#111310` |
| surface | `#181B16` |
| surfaceContainerLow | `#1D201B` |
| surfaceContainer | `#222520` |
| surfaceContainerHigh | `#2C2F29` |
| onSurface | `#E2E3DC` |
| onSurfaceVariant | `#C4C8BD` |
| outline | `#8E9388` |
| outlineVariant | `#43483F` |
| primary | `#82D3DD` |
| onPrimary | `#00363B` |
| primaryContainer | `#004F57` |
| onPrimaryContainer | `#B5ECF2` |
| secondaryContainer | `#4D3B00` |
| onSecondaryContainer | `#FFE08A` |
| error | `#F2B8B5` |
| owed ink | `#8FD694` |
| owing ink | `#F2B46E` |

### Enamel paints (boards and group chips)

| Paint | Light board / ink / shade | Dark board / ink / shade |
|---|---|---|
| Marigold (Home) | `#F6C445` / `#1B1600` / `#00626C` | `#3A2E00` / `#FFD86B` / `#000000` |
| Peacock | `#00626C` / `#FFFFFF` / `#00282C` | `#00393F` / `#A6EEF6` / `#000000` |
| Rani | `#B8195A` / `#FFFFFF` / `#47001F` | `#57092B` / `#FFB2CD` / `#000000` |
| Leaf | `#2D7432` / `#FFFFFF` / `#0B2C0E` | `#103B15` / `#A9E5A5` / `#000000` |
| Sky | `#86C8EA` / `#04202D` / `#1D4E89` | `#0D3550` / `#BEE6FF` / `#000000` |
| Brick | `#A2432B` / `#FFFFFF` / `#3A130A` | `#4D1A0E` / `#FFB59E` / `#000000` |

Every ink passes 4.5:1 on its board; every state ink passes 4.5:1 on background and surface in its theme.

## Type

Two families. **Xpense Board** is Teko (Indian Type Foundry, OFL) with its digits re-spaced to equal widths. It is used only for board figures and board headings. **Roboto**, the system face, is used for everything else, with tabular figures (`tnum`) on every amount.

| Token | Face | Size / line (sp) | Use |
|---|---|---|---|
| boardFigure | Xpense Board SemiBold | 64 / 60 | The balance on a board |
| boardFigureSmall | Xpense Board SemiBold | 44 / 42 | Board figure at 150%+ font scale, settle-up amount |
| boardTitle | Xpense Board Medium | 30 / 30 | Group name on its board |
| headlineSmall | Roboto Medium | 24 / 32 | Screen titles off-board, amount field |
| titleLarge | Roboto Medium | 20 / 28 | Top bar title |
| titleMedium | Roboto Medium | 16 / 24 | Row titles |
| bodyLarge | Roboto | 16 / 24 | Body, the board sentence |
| bodyMedium | Roboto | 14 / 20 | Row secondary lines |
| labelLarge | Roboto Medium | 14 / 20 | Buttons, tabs |
| labelMedium | Roboto Medium | 12 / 16 | Date headers, "Not synced" |
| amountRow | Roboto Medium, tnum | 16 / 24 | Amounts in rows, right-aligned |
| amountEntry | Roboto Medium, tnum | 40 / 48 | The amount field on Add expense |

Board figures carry a painted shade: the same text drawn again in the shade colour, offset 2dp right and 2dp down, with no blur. It is signwriter's shade on lettering only, never on boxes.

All sizes are sp and follow the system font scale. At 150% and above the board figure steps to `boardFigureSmall` and the board sentence wraps.

## Space

4dp grid. Screen margin 16dp. Row padding 12dp vertical, 16dp horizontal; minimum row height 64dp. Gaps: 4 (inside a line pair), 8 (between related lines), 16 (between groups of content), 24 (above a section header, with 8 below it), 32 (board inner padding top and bottom).

Touch targets are at least 48 × 48dp with 8dp between them.

## Shape

| Token | Radius | Use |
|---|---|---|
| extraSmall | 4dp | Chips, "Not synced" mark |
| small | 6dp | Buttons, text fields, paint chips |
| medium | 8dp | Menus, snackbars |
| large | 16dp | Bottom sheets (top corners), dialogs |
| full | 50% | FAB is the only round-ish thing (16dp, Material default) |

Boards are square-cornered and full-bleed, with a pinstripe: a 1.5dp line in the board's ink at 30% opacity, inset 8dp from the board's edges, interrupted by nothing.

Rows sit directly on the ground, separated by 1dp `outlineVariant` dividers inset 72dp (aligned to text, past the chip). No card containers.

## Elevation

Flat. Tonal elevation only: top bar level 0 on the board, level 2 when content scrolls under it off-board; sheets and dialogs level 1; FAB level 3 with Material's shadow. No decorative shadows.

## Motion

Quick, interruptible, and only where it explains a change.

- **Screen changes:** Material shared axis X: the new screen slides 30dp in over 300ms (emphasised decelerate) and fades in after a 90ms wait while the old one fades out in 90ms and slides 30dp the other way over 250ms (emphasised accelerate). Back runs it mirrored, and predictive back scrubs it with the gesture.
- **Board figure change:** when a balance changes while visible, the old figure slides 8dp up and fades as the new one comes in from 8dp below; 180ms, standard easing. On first appearance there is no animation.
- **Repeated actions get none:** saving an expense, toggling people in a split, switching tabs (cross-fade 90ms only), opening a row.
- **Press feedback:** the painted plaque buttons (New group, Add expense, Share invite) press 3dp down into their hard shadow in 60ms and lift back in 140ms; everything else uses the Material ripple.
- **Rows that leave or return** (an expense deleted or restored with Undo, a payment confirmed): the row fades over 150ms while its neighbours slide to close or open the gap on a medium-low spring.
- **Sheets:** Material bottom-sheet springs, never custom bounces.
- **Haptics:** `Confirm` when an expense is saved, a payment is recorded or a payment is confirmed as received; `Reject` when Save is pressed with an error. Nothing on scroll or selection.
- **Reduced motion:** when the system animator scale is 0 or "Remove animations" is on, every transition becomes an instant cut or a ≤100ms cross-fade; the board figure swaps without sliding.

## Components

**Board.** Full-width paint field under the status bar, pinstripe inset. Holds, in order: a one-line label in board ink at 80% ("Across 3 groups", "Goa trip · 4 people"), the balance sentence in bodyLarge ("You're owed"), the figure with shade, and an optional action (tonal button in board ink, "Settle up"). TalkBack reads it as one node: "You're owed 1,240 rupees 50 paise across 3 groups."

**Balance words.** Every amount that is a balance comes with its words and sign: "you're owed ₹600", "you owe ₹300", "settled". Owing never uses the error colour, an icon of alarm, or exclamation marks.

**Paint chip.** 40dp square, small radius, in the group's paint with the group's first letter in Xpense Board, ink colour. Decorative to TalkBack (the row label carries the name).

**Group row.** Paint chip · name (titleMedium) over "4 people" (bodyMedium) · right-aligned balance words in state ink, amount in amountRow. Wraps the balance under the name at large font scale.

**Expense row.** Category icon (Material Symbols outlined, 24dp, onSurfaceVariant) · title over "Asha paid ₹900" · right: your effect in state ink, with "not involved" in onSurfaceVariant. Pending rows add the Not synced mark under the amount.

**Payment line.** "Rahul → Asha" with the amount at the end of the same line; always from on the left, to on the right, one arrow glyph from Material Symbols. Lines involving you lead and use the primary ink for your name.

**Remainder line.** Pinned under a split editor: "₹120.00 left to assign" (owing ink), "₹40.00 too much" (error), "Adds up" (owed ink, check icon). Always right-aligned.

**Date header.** labelMedium, onSurfaceVariant, 24dp above and 8dp below: "Today", "Yesterday", "Mon 21 Dec", "21 Dec 2025".

**Offline bar.** 32dp strip under the top bar in surfaceContainerHigh: cloud-off icon and "Offline. Changes will sync when you're back." Appears and disappears with a 150ms height change. Never red.

**Not synced mark.** labelMedium in onSurfaceVariant with a small sync icon: "Not synced".

**Empty state.** Left-aligned within the content column, no illustration: a titleMedium line, one bodyMedium sentence, then up to two buttons (filled primary, outlined secondary).

**Buttons.** Material filled for the one primary action, tonal for board actions, outlined for secondary, text for tertiary. Labels say what they do: "Add expense", "Record ₹300", "Delete group".

**Feedback.** Snackbars for confirmations and undo; inline text under fields for errors; dialogs only for deleting a group, leaving and removing a member.

## Lorry-art trim (revision 2)

- **Board frame**: a 12dp band in the paint's shade, filled with accent sawtooth teeth, edged by 1.2dp accent rules, with eight-petal rosettes (11.5dp radius) at the corners and a dotted inner trim in ink at 50%. Board content is padded 40dp horizontally and 36dp vertically to clear it.
- **Fringe**: a 20dp strip under every board, a bar of board paint with chains and drops every 18dp, alternating accent and board paint (ink in dark).
- **Accent**: each paint carries an accent for trim only, never for text. No pink trim anywhere: marigold boards get black trim, sky boards get marigold, the rest get marigold. Dark: the same pairs, lightened.
- **Wordmark**: "XpenseSplitter" in Rozha One (Indian Type Foundry, OFL, cut to Latin), 28sp, solid ink with no shadow: Rozha's hairline serifs blur under any offset shade at this size.
- **Top bar**: the same on every screen: near-black (`#1B1A15` light, `#26231B` dark) with marigold lettering and icons. It never takes a board colour and never uses Material's default blue, so the bar always reads as a separate piece from the board under it.
- **Plaque lettering**: black letters with a 3dp cream keyline drawn under them, the way a signwriter outlines letters. The keyline hugs the letters with no offset, so nothing looks doubled. The plaque's hard shadow is black.
- **Plaque buttons**: the main action on each screen (New group, Add expense) is a cut-corner plaque in board paint with an accent pinstripe, shaded 24sp board lettering and a hard shadow 4dp right and down. Pressing pushes the plaque 3dp into its shadow (60ms down, 140ms up, instant with reduced motion). Home uses peacock, Group uses marigold, so the plaque never matches the board above it.
- **Ground**: a block-print repeat of four-petal flowers, 44dp half-drop, in on-background at 5.5% (light) or 7% (dark). It shows on the open page only: text fields, outlined and disabled buttons and segmented buttons get a solid surface fill so the pattern never appears inside a box.
- **Avatars**: the person's initial in board lettering on a disc of one of the six paints, with an accent ring. The person picks the colour; there are no patterns and no photo uploads.
