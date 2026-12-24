# Handoff: Hello by QKing, 24 December 2026

This file is for whoever continues the work. Delete it before the branch is merged.

## Where things stand

| Branch | Merge request | State |
| --- | --- | --- |
| `fix/customer-safety` | !15 into `master` | Ready to merge, GitLab green |
| `rebrand/hello-by-qking` | !16, on top of !15 | Ready to merge, GitLab green. Contains the chosen logo (option D, an h inside a Q) |
| `fix/keep-half-filled-form` | none yet, on top of !16 | Finished and pushed. This handoff is about this branch |

Merge in this order, each with a normal merge commit and without squash. After !15 is merged, check that !16 points at `master`.

## What this branch does

- When Android closes the app in the background, the half-filled form comes back for up to 10 minutes after the last change. It is kept in Android's saved state, never in the app's files.
- When the 10-minute privacy limit empties the form, a note at the top says so: "Details cleared to protect privacy. After 10 minutes without changes." It leaves with the first detail typed for the next customer, or with New customer.
- A hidden password stays hidden, the keyboard closes, and the form starts at the top.

Start reading at `viewmodel/SavedIntakeForm.kt`, then `CustomerIntakeViewModel.kt` (`init`, `recordUserActivity`, `checkInactivityTimeout`) and `ui/CustomerIntakePrivacyNote.kt`. The reasons are in `docs/ARCHITECTURE.md`.

## What was checked

- 376 unit tests, ktlint and Detekt pass. GitLab is green on the last code commit, `8d39221`.
- 55 device tests passed twice on a Galaxy A14 (Android 15), and 19 on the optimized build.
- By hand on that phone, with the limit shortened in a throwaway build: the form comes back after Android closed the app; the limit passes with the app open, in the background and closed; New customer after a theme change, then Android closes the app; a hidden password; a panel in front of the form while the phone sleeps past the limit; the limit runs out while the cursor is in a filled field.
- The real 10 minutes, once with the app left in the background and once with the app closed by Android. This ran on `b45b2be`. The two later commits only change how the note is shown.
- Twelve rules were broken on purpose, and for each of them a test failed.
- Three reviewers checked the plan before the code was written.

## What was not checked

- **The review of the finished code was stopped early** to close this step. It led to the last two fixes on the screen. Nobody has reported on the state handling (`CustomerIntakeViewModel`, `SavedIntakeForm`) or on the tests and documents yet.
- One open lead from that review: at 320 dp and 200 percent text, the field being typed in may move when the note closes. On the phone it stayed in place at that size, so this is unconfirmed.
- The `ON_START` check in `MainActivity` has no automated test. It was only checked by hand.
- Anything on Android 12 or older.
- TalkBack was not listened to. The note is one merged element with a polite live region.
- A real update from 2.7.3 to the renamed app.

## Next steps

1. Open a merge request for this branch. Target `rebrand/hello-by-qking` while !16 is open, `master` after that. The owner has not asked for it yet. The review bot only looks at merge requests into `master`.
2. Have the state handling reviewed, see above.
3. After the merges, prepare the release. See "Waiting for the owner".
4. The rest of the review list, in order: https://claude.ai/artifact/TNPADyCw6zXA4Pqb6R41FQ (private to the owner).

## Waiting for the owner

- **GitHub billing lock.** The signed app is built by GitHub Actions, and GitHub refused its last run on 21 December. No release is possible until the lock is cleared or the release build moves to GitLab. No automation runs the phone tests at the moment either; GitLab only compiles them.
- **Android 12 or older in the crew?** On those versions the card in Recents can show the form with a readable Wi-Fi password, unless Screen capture protection is on. A possible fix is to set `FLAG_SECURE` while the app is in the background; it needs a test on such a phone.
- **Should an open QR code count as activity?** Today the limit also runs while a customer is scanning, so after 10 minutes the code closes and the form is emptied.

## Easy to break

- Never remove the values in `SavedIntakeForm`, only overwrite them. After a rotation AndroidX still holds an older copy and saves it again when the handle is empty, which brings the previous customer back. `CustomerIntakeSavedStateTest` fails if this is lost.
- Every new form field has to be added to `SavedIntakeForm`.
- The package ID `com.kingpaging.qwelcome`, the signing key and the GitHub address `H2OKing89/QWelcome` must stay. Installed phones accept no update otherwise.

## Testing on a phone

- Open the app exactly as an icon tap does, or Android puts a second, empty screen on top and the form looks lost:
  `adb shell am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -f 0x10200000 -n com.kingpaging.qwelcome.debug/com.kingpaging.qwelcome.MainActivity`
- To play "Android closes the app": fill the form, press Home, wait two seconds, `adb shell am kill com.kingpaging.qwelcome.debug`, open it again.
- To avoid waiting 10 minutes, shorten `AUTO_CLEAR_TIMEOUT_MS` in a throwaway copy. Do not commit that.
- The device tests empty the storage of the debug app. The real app is not touched, because debug builds have their own app ID.
