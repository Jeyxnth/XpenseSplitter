# XpenseSplitter 2.0: summary

The Java/XML app is rebuilt in Kotlin and Jetpack Compose, for Android only, on Firebase Auth and Cloud Firestore. The work is on branch `compose-rebuild`, which has not been pushed.

## What the app does

- **Sign-in:** with email and password, or with Google. Password reset by email.
- **Look:** a modern pocket-ledger design (DESIGN.md): a black home card with lime for what's yours, Bricolage Grotesque for amounts and headings, Figtree for text, white list cards on warm grey, and a lime-coin launcher icon.
- **Home, Groups and Activity tabs:**
  - Home: a greeting, your overall balance, **People** (what each friend owes you or you owe them, across every group you share), and the five newest **Recent** items.
  - Tapping a person shows each shared group with its balance and Settle up, and **Remind on WhatsApp** when they owe you.
  - Groups: each group with what you owe or are owed.
  - Activity: everything from all your groups, newest first: expenses added, edited and deleted, and payments recorded, waiting, confirmed and declined.
- **Reminders:** "Remind on WhatsApp" opens WhatsApp with a friendly message and your UPI ID, ready for you to pick the chat and send. Without WhatsApp, the share sheet opens. Also on Settle up when the other person owes you.
- **Repeating expenses:** a new expense can repeat every week or every month. Copies are added on their dates by whichever member's app opens first with a connection, and missed ones are caught up. Each copy is tagged "Repeating". Group settings lists the repeats with Stop.
- **Group:**
  - the group's balance, and expenses by date;
  - everyone's balance, and suggested payments that settle the group in as few transfers as possible;
  - members, invites, settings (rename, remove a member, leave, delete).
- **Add and edit expenses:**
  - amount, title, category and date;
  - one payer or several;
  - split equally or by amounts;
  - a preview of each person's share, to the paisa, before saving;
  - a prompt before discarding changes.
- **Expense details:** a full edit history ("Amount ₹60 → ₹80"), and delete with Undo.
- **Settle up:**
  - pay with any UPI app, copy the UPI ID, or show a UPI QR code;
  - record cash or bank payments;
  - a payment changes balances only after the person who received it confirms it;
  - the receiver can also answer "I didn't get this".
- **Invites:** share a link, show a QR code, scan a code, or type it in. Before joining, you see which group it is.
- **Profile:** name, letter-avatar colour, UPI ID, theme (system, light, dark).
- **About (in Profile):** the privacy policy, open-source licences (with the full font licences), the version, and "© 2026 Giant". The policy is one file, `docs/legal/privacy-policy.md`, bundled into the app; host the same file for the Play listing's privacy-policy URL.
- **Offline:** everything works offline. Unsynced rows are marked "Not synced", and a banner shows when the phone is offline.

Old email-based groups from the Java app are left untouched in Firestore and not shown. Expenses saved as percentages or shares still load, and open as amounts when edited.

## What was checked

| Check | Result |
|---|---|
| `./gradlew assembleDebug` | Passes |
| Unit tests (`testDebugUnitTest`) | 89 tests, 0 failures. They cover split maths (property tests over 2,000 random groups), balances, the settlement planner, money parsing, form logic, invite codes, people balances across groups, the activity feed, reminder text, and repeat dates (weekly, month ends, leap years, catch-up). |
| Firestore rules tests (`firestore-tests`, against the emulator) | 76 tests, 0 failures, including 9 for repeating expenses |
| Lint (`lintDebug`) | 0 errors. 1 warning: targetSdk 36, and lint suggests 37. |
| R8 release build (`assembleRelease`) | Passes. The APK is 4.0 MB. In the earlier phase, a debug-key-signed copy launched on the emulator, loaded data and created a group; that was not repeated after the redesign. |
| Two-account run on the Android emulator with the local Firebase emulators | Passes (details below) |
| Screenshots | 36 in `docs/screenshots/`, light theme. All but two show the new design: `05_home_empty` and `22_join_preview` are still the old look, because they need a fresh account and another group's code. |

The two-account run, with Asha and Bob on one emulator, switching accounts:

1. Asha creates "Pune flat" and opens the invite (code and QR).
2. Bob signs in, types the code, sees the preview and joins.
3. Bob adds Groceries, ₹900, split equally. Bob is owed ₹450.
4. Bob adds Wifi, ₹1,000, split by amounts (Bob ₹600, Asha ₹400). Bob is owed ₹850.
5. Asha's home shows the totals of all her groups. She records ₹850 paid to Bob. It shows as "Waiting for Bob to confirm", and the balance does not change.
6. Bob sees "Asha says they paid you" and taps Got it. The group is settled.
7. Bob turns on airplane mode and adds Milk, ₹60. It shows as "Not synced" and syncs about 5 seconds after the network returns. The server holds all three expenses and the confirmed payment.
8. Bob edits Milk to ₹80, and the history shows the change.

The run for the redesign and the new features, on the same emulator:

1. Asha's Home shows People and Recent; the Groups and Activity tabs show live data; Bob's person sheet shows each group with Settle up.
2. Asha adds "Cleaning", ₹600, every week. The expense and its repeat are saved together, with the next date a week later.
3. The repeat's next date is moved back two weeks on the server, to stand in for time passing. When Asha's app opens, it adds the missed copies, with ids fixed by date, and moves the next date forward. Rows show "Repeating".
4. Group settings lists the repeat. Stop asks first, then removes it; copies already added stay.
5. Bob opens Asha's sheet and taps Remind on WhatsApp. The emulator has no WhatsApp, so the share sheet opens with the message and Bob's UPI ID. Settle up shows the same button when Asha owes Bob.
6. Airplane mode shows the offline bar on the new Home.

Bugs found and fixed:

- The reminder said "₹140.25 for Goa trip" when Goa alone was ₹1,000.25 and ₹860 went the other way in Pune flat. It now shows both sides.
- Repeating copies looked like ordinary new expenses in Activity; they are now tagged "Repeating".

Bugs found and fixed in the earlier phase:

- A group just created or joined could open as "Couldn't load this group." The server refuses reads until it has the write, and a refused listener stops. Refused reads are now retried for about 3 seconds before the error shows.
- Back on "Make an account" or "Reset password" closed the app. It now returns to sign-in.
- Lint errors:
  - Text was read through `LocalContext`, which can show stale text after a language change.
  - Date formats were fixed to the locale at app start.
  - Plurals were missing for "1 other" and "1 character".
  - Five strings were unused.
  - A Credential Manager case was unhandled.

## Not verified

- **Google sign-in, password-reset emails, and Firestore with real servers.** Everything above ran against the local Firebase emulators. Google sign-in needs the real project and its SHA fingerprints, and the auth emulator sends no emails.
- **Paying through a real UPI app.** The emulator has no UPI app. The "no UPI app" path, Copy UPI ID and the QR code were checked; handing the payment to GPay, PhonePe or Paytm was not.
- **The QR scanner reading a real code.** The scanner opens. It uses Google Play services' code scanner, so phones without Play services can only type the code.
- **Haptics.** The emulator has no vibration motor.
- **Handing a reminder to WhatsApp.** WhatsApp isn't on the emulator, so only the share-sheet fallback was seen. The app opens WhatsApp by package name when it is installed.
- **Repeats over real time.** Copies were checked by moving the next date back on the server, not by waiting a week. The month-end and leap-year rules are covered by unit tests.
- **The drag gesture on split checkboxes on a real touchscreen.**
- **The release build against the local emulators for sign-in.** Release builds allow no plain-HTTP traffic, and the auth emulator uses plain HTTP. This is intended: release builds talk to Firebase over HTTPS.

## Known limitations

- **Landscape phones:** the balance board fills the first screen, and the lists scroll below it.
- **targetSdk is 36.** Moving to 37 needs a test pass on an Android 17 device.
- **Expenses saved with % or shares** in an earlier build open as amounts when edited. The same paise are kept, and saving without changes doesn't count as an edit.
- **Old email-based groups** from the Java app are not shown and not migrated.
- **A false "A change wasn't saved" message after a flaky connection.** Seen once, right after airplane mode went off: the server saved a payment, but its reply was lost. The phone sent the same create again, the server treated the repeat as an edit, and the rules refused it. The data is correct; only the message is wrong. This predates the redesign and can happen to any new expense or payment.
- **Repeating expenses are added only when a member opens the app.** If nobody opens it for a month, that month's copies arrive the next time someone does, dated on their days.
- **A repeat can't be edited.** Stop it and set up a new one. If someone in its split leaves the group, it pauses until it is replaced.
- **Typing an invite code in lower case:** if it is typed very fast, characters can be dropped while the field converts them to capitals. This was seen only with automated input; phone keyboards already type in capitals in this field.

## Signing a release

The release build type shrinks code and resources with R8 but has no signing config, so `assembleRelease` produces `app-release-unsigned.apk`.

1. Create an upload key once, and keep it out of the repository and backed up:

   ```powershell
   keytool -genkeypair -v -keystore xpensesplitter-upload.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000
   ```

2. Either sign with Android Studio (Build → Generate Signed App Bundle), or add a `signingConfigs.release` block that reads the path and passwords from `~/.gradle/gradle.properties` or environment variables, never from a committed file.
3. Upload an `.aab` (`./gradlew bundleRelease`) to Play with Play App Signing on.
4. Add the SHA-1 and SHA-256 of the upload key and of Play's app-signing key in Firebase (below). Without them, Google sign-in fails in release builds.
5. Keep `app/build/outputs/mapping/release/mapping.txt` from each release, to read crash stack traces.

## Firebase console steps

1. **Project settings → Your apps:** make sure an Android app exists for `com.example.xpensesplitter`. Add these SHA-1 and SHA-256 fingerprints:
   - your debug key (`keytool -list -v -keystore %USERPROFILE%\.android\debug.keystore -alias androiddebugkey -storepass android`);
   - your upload key;
   - Play's app-signing key.
2. **Download `google-services.json`** into `app/`. It is in `.gitignore`; don't commit it.
3. **Authentication → Sign-in method:** enable Email/Password and Google. For Google, set the support email.
4. **Authentication → Templates:** optionally edit the password-reset email's sender name and wording.
5. **Firestore:** deploy the rules and indexes in this repository (see the warning below).

### Deploying the rules

```powershell
firebase deploy --only firestore:rules,firestore:indexes
```

This deploy is also needed for **repeating expenses**. The rules now on the server don't know the `recurring` collection or the expense `recurringId` field, so until the deploy, setting up a repeat is refused and the app shows "A change wasn't saved". Everything else works against the old rules.

**Warning: this breaks the old Java app.** The new rules allow a group to be read or written only by signed-in users whose uid is in its `memberIds`.

- The old app's groups are keyed by email and have no `memberIds`. After the deploy, the old app can't read or change any group, so its users see nothing.
- The old data itself is not touched or deleted. It stays in Firestore, readable only from the console or the Admin SDK.
- Deploy when everyone has moved to the new app, or when it's fine for the old app to stop working.

## Changing the applicationId

The app is `com.example.xpensesplitter`, and Google Play does not accept `com.example.*` IDs. To change it (for example to `in.yourname.xpensesplitter`):

- **The code:** change `applicationId` in `app/build.gradle.kts`. The Kotlin `namespace` can stay as it is.
- **Firebase:** register a new Android app with the new ID, add its SHA fingerprints, and replace `google-services.json` with the new one. The Firebase project, users and Firestore data stay the same, so accounts and groups carry over.
- **On phones:** it becomes a different app. Phones keep the old app next to it rather than updating it, and the new app starts signed out. Phone-only settings (the theme choice) and anything not yet synced in the old app stay with the old app.
- **On Play:** it is a new listing with no reviews or installs carried over. Once a listing is published, its ID can't be changed, so choose the ID before the first upload.
- **Links:** update the invite link host or path, if you add Android App Links, to point at the new package.
