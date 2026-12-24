---
version: 1
slug: "app-src-main-java-com-example-xpensesplitter-ui"
primary_target: "app/src/main/java/com/example/xpensesplitter/ui"
related_targets: []
---

# App shell: Home and Group

Scope: every app screen; Home and Group first. Mode: Operate. Audience and job: PRODUCT.md and docs/design/flows.md. Constraints: Material 3 components and navigation, system fonts only (offline, no font downloads), 200% font scale, TalkBack.

## Direction contract

THESIS: The balance is painted on a board, like the name of a shop: one bold figure on a flat enamel field you can read from across a room. Refuses the category default of a white fintech card with a green/red number and a purple brand bar.

OWN-WORLD: Enamel paint fields (marigold, peacock, rani, leaf, sky, brick) on a cool limewash ground; condensed heavy numerals with a solid one-step painted shade; a thin pinstripe inset inside every board. Rows are plain lines on the ground, never cards. Owed and owing are words first; leaf green and deep ochre inks second.

STORY: The person opens the app, reads one sentence on the board ("You're owed ₹1,240.50"), sees each group as a painted chip with their position beside it, taps a group, reads who to pay or who pays them, and adds an expense with the one floating button.

FIRST VIEWPORT: Top app bar on the board colour; under it the board fills the width at about 30% of the screen height: label line, the amount in display numerals with shade, a sub-line. Below on limewash: group rows (painted chip with initial, name, member count, my position right-aligned). Extended FAB "New group" bottom right. On Group: board in that group's paint, "Settle up" tonal button on the board, tabs Expenses · Balances, date-grouped rows, FAB "Add expense".

FORM: Hand-painted shop signboards; position 6 of 7 in the grounded list; seed:af81073e726b50ad. Raised by: cassette j-card (every list that must add up carries its running remainder right-aligned against the margin, and the total must land exactly); orienteering map (one reserved ink, the board paint, marks only what is "yours": your balance, your share); transit diagram (each suggested payment is one strict line, from → to, always in the same order and geometry).

FINISH: "unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance"
