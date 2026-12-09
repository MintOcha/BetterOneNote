# BetterOneNote (Morphe Patches)

Morphe patch bundle fixing long-standing bugs in **Microsoft OneNote for Android** (`com.microsoft.office.onenote`).

## Add to Morphe Manager

- **One-tap link:** https://morphe.software/add-source?github=MintOcha/BetterOneNote
- **Manual URL:** `https://github.com/MintOcha/BetterOneNote`

> [!NOTE]
> For non-root devices, stack this bundle alongside [`youssefnoser/onenote-tablet-morphe`](https://github.com/youssefnoser/onenote-tablet-morphe) so **OneNote Non-Root Native** patches `libplat.so`'s anti-tamper signature check.

## Patches Included

### Fix typing cursor jump
Fixes the cursor jumping to the left of the first typed character after pressing Enter on Android keyboards (e.g. typing `fun` on a new line turning into `unf`).

- **Root cause:** `OMInputConnection.sendKeyEvent` called `WorkArea.resetInput()` on both `ACTION_DOWN` and `ACTION_UP` of Enter (`keyCode == 66`). Because `ACTION_UP` does not trigger a native `setWorkArea` callback, `WorkArea`'s work-area offset stayed at `-1`, causing the 2nd typed character to insert at offset `-1 + 1 = 0` (to the left of the 1st character).
- Also neutralizes a legacy Gboard v6+ branch in batch-edit line-split playback that forcibly reset selection to `0`.
- Strips `android:sharedUserId` and spoofs stock OneNote's MSAL SHA-1/SHA-512 signature hashes so re-signed builds can install alongside other Microsoft Office apps and sign into Microsoft accounts.

## Building

Requires JDK 21, Android SDK (`ANDROID_HOME`), and a GitHub token with `read:packages` scope (`gh auth refresh -s read:packages`):

```bash
GITHUB_ACTOR="<your-github-username>" GITHUB_TOKEN="$(gh auth token)" ./gradlew buildAndroid generatePatchesList
```
