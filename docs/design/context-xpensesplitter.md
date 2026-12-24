# XpenseSplitter, Compose rebuild

## Users
- Friends, flatmates and trip groups in India who split costs in rupees.
- Add expenses one-handed, standing at a counter or in a cab, within seconds of paying.
- Use mid-range Android phones (4–6 GB RAM, 1080p, often large system font) on patchy mobile data; a trip group can be offline for hours.
- Settle money outside the app, mostly over UPI apps (GPay, PhonePe, Paytm, BHIM).
- Check the app to answer two questions: "Do I owe or am I owed, how much, and to whom?" and "Can I add this expense in a few seconds?"
- Groups are small: 2–12 people, tens to a few hundred expenses each.

## Product
- Android app, one Activity, Kotlin and Jetpack Compose, Firebase Auth and Cloud Firestore with the offline cache.
- Replaces a Java app whose balances were wrong and whose identity was based on display names.
- Free, no ads, no payments processed in-app. The Firebase project stays on the free plan, so there are no Cloud Functions.

## Constraints
- minSdk 24; Material 3; edge-to-edge; predictive back.
- Writes complete locally and sync later; anything that needs the server (joining, deleting a group) says so and waits for a connection.
- Security rules cannot sum maps, so share totals and zero balances before leaving are enforced in the app.
- Out of scope: notifications, receipt scanning, recurring expenses, multiple currencies, charts.

## Ethical stance
- Owing money is stated as a fact with an amount and a person, never with judgement, red alarm styling or reminders the user did not ask for.
- No streaks, badges, nudges or notifications; the app is opened when there is something to record or check.
- A payment is marked as done only when the user confirms it; opening a UPI app never records a settlement.
- A UPI ID is optional, and the profile says that group members will see it before it is saved.
- Destructive actions are reversible where possible (undo for expense deletion) and confirmed with the consequence named where not (deleting a group).
- Minimum data: name, email, optional photo and UPI ID.

## Success
- A person can see what they owe or are owed, to whom, without scrolling, on the first screen after launch.
- A simple expense (amount, title, Save) takes three interactions from the group screen.
- Balances are correct to the paisa and add up to zero in every group.
- Nothing typed offline is lost, and the person can tell what has not synced yet.

## Open questions
- Should any member be able to rename the group, or only its creator?
