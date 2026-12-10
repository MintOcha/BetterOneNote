<div align="center">
  <img src="assets/icon.png" alt="BetterOneNote icon" width="160">
</div>

<h2 align="center"><strong>the right way to use OneNote</strong></h2>

<div align="center">

**BetterOneNote** — one Morphe bundle that fixes OneNote for Android's worst bugs and rebuilds its tablet UI the way the iPad version should have felt all along.

![GitHub stars](https://img.shields.io/github/stars/MintOcha/BetterOneNote?style=for-the-badge)
![GitHub forks](https://img.shields.io/github/forks/MintOcha/BetterOneNote?style=for-the-badge)
![Latest release](https://img.shields.io/github/v/release/MintOcha/BetterOneNote?style=for-the-badge)
![License](https://img.shields.io/github/license/MintOcha/BetterOneNote?style=for-the-badge)

[![Add to Morphe Manager](https://img.shields.io/badge/➕_Add_to_Morphe_Manager-one_tap-purple?style=for-the-badge)](https://morphe.software/add-source?github=MintOcha/BetterOneNote&app=com.microsoft.office.onenote&appName=Microsoft%20OneNote&appIcon=https%3A%2F%2Fplay-lh.googleusercontent.com%2F9EfkTyLOKF8za5xRjWQOSkGn-YuXnPVYbXBN9mT_HZp9PcIuMl4wqxTBeE-iN0fbfYDqBiUdr8Vd2ip9sX2n0g%3Ds128-rw)
[![Download latest .mpp](https://img.shields.io/badge/⬇_Download_latest-.mpp-%237719AA?style=for-the-badge)](https://github.com/MintOcha/BetterOneNote/releases/latest)
[![Report a bug](https://img.shields.io/badge/🐛_Report_a_bug-GitHub_Issues-black?style=for-the-badge)](https://github.com/MintOcha/BetterOneNote/issues)

![Platform](https://img.shields.io/badge/Platform-Android-green?style=flat-square)
![Root](https://img.shields.io/badge/Root-required%3F-no-important?style=flat-square)
![Target](https://img.shields.io/badge/Microsoft_OneNote-16.0.19725%20～%2020625-7719AA?style=flat-square)
![Arch](https://img.shields.io/badge/Arch-arm64--v8a%20·%20armeabi--v7a%20·%20x86__64-blue?style=flat-square)

</div>

![BetterOneNote full screen — Liquid Glass ribbon, placeholder demo page](assets/screenshots/full-home.jpg)

> Stock OneNote on Android is a scaled-up phone app with a typing bug that eats your first letter.
> BetterOneNote fixes the bug, docks an iPadOS-style Liquid Glass ribbon on top, makes tables actually editable on a tablet, and signs in like stock — no root, no extra bundles, one install.

---

## 🏆 The showoff tour

### ⌨️ 1. The newline glitch is dead — `fun` stays `fun`

The bug: hit **Enter**, start typing, and the cursor jumps *left of your first character* — `fun` becomes `unf`.

- Root cause found in `OMInputConnection.sendKeyEvent`: Enter (`ACTION_UP`) called `WorkArea.resetInput()`, resetting the input connection mid-keystroke.
- The legacy Gboard v6+ line-split cursor reset to offset `0` is neutralized too.
- Result: the first letter you type on a new line is the first letter that shows up. Every time.

### 🔓 2. Non-root. Native. Standalone. Upgradable.

Re-signed Morphe builds used to die at Microsoft's anti-tamper check and at sign-in. Not anymore:

- `libplat.so` anti-tamper signature wiper patched for **arm64-v8a, armeabi-v7a, x86_64**.
- `android:sharedUserId` stripped — no more `INSTALL_FAILED_SHARED_USER_INCOMPATIBLE` with other Microsoft apps installed.
- MSAL/MAM signing certificates spoofed to stock Microsoft SHA-1/SHA-512 — sign-in works re-signed, no `AADSTS50011`, broker settings pinned (`getSkipBroker`/`getUseBroker`).
- Standalone `16.0.20625.*` `versionCode` normalized for **in-place upgrades without data loss**.
- No root. No stacking someone else's bundle. One `.mpp`, done.

### 🍎 3. Liquid Glass ribbon, docked on top — where it belongs

No floating bottom bar. No duplicate back/forward buttons. No fullscreen mode you never asked for.

- Reuses OneNote's **existing top `Toolbar`** — the segmented capsule (`Home` · `Insert` · `Draw` · `View`, plus contextual `Table` and collapse chevron) lives there now, iPad-style.
- One constant-height Liquid Glass tool pill right below it. No solid gutter bar, no height jumps when you switch tabs.
- Native back/forward, search, undo/redo stay exactly where OneNote put them; the sync indicator slots in beside them (see #7).
- Frosted restyle reaches the chrome around the page: status bar, AppBar, sidebars, native dropdown popups and dialogs — plus a floating Liquid Glass hamburger drawer that declutters the Microsoft feedback nags, and a **non-blocking progress pill** replacing the modal "Opening notebook…" dialog, so a popup never freezes your other actions.

![Insert ribbon](assets/screenshots/ribbon-insert.jpg)

### 📊 4. Tables. Finally. Editable on a tablet.

![Table ribbon](assets/screenshots/ribbon-table.jpg)

The phone UI's biggest tablet crime, fixed properly:

- **Insert Table** grid picker: interactive `6×8` drag-to-select, quick presets (`2×2`, `3×3`, `4×4`), Header Row toggle.
- Contextual **`Table` tab** that appears the moment your cursor enters a table and disappears when you leave it — same capsule, same pill, no weird bubble.
- Insert Row Above/Below · Insert Column Left/Right — icons point the way they act (above really is above, right really is right).
- Delete Row/Column, **20-color Cell Shading** picker + No Fill, Show/Hide Borders, Delete Table with confirmation.

### 🎨 5. Formatting that actually shows it's on

![Bold active state](assets/screenshots/ribbon-bold.jpg)

- One-tap `B` / `I` / `U` / `S` with a live purple active-state glow — selecting Bold is no longer basically invisible.
- Multi-tone Font Color & Highlight, one-tap Date/Time insertion, Zoom `−` / `100%` / `+`, New Page, Share as Plain Text.
- Every formatting button wired and live: More formatting (`Aₓ`), Bulleted/Numbered lists, alignment, Styles — no dead buttons. The font-color icon follows the color you're *actually typing in* and resets with the cursor, instead of sticking on your last pick.
- Sharper PDF printouts, up to **2.5×** render scale, memory-capped — on by default, no settings-menu spelunking.

**Full keyboard shortcuts** — the ones OneNote for Android disables but iPadOS has:

| Shortcut | Action |
|---|---|
| `Ctrl+B` / `Ctrl+I` / `Ctrl+U` | Bold / Italic / Underline |
| `Ctrl+.` / `Ctrl+/` / `Ctrl+1` | Bulleted / Numbered / To-do list |
| `Ctrl+L` / `Ctrl+E` / `Ctrl+R` | Align left / center / right |
| `Ctrl+Shift+X` | Strikethrough |
| `Ctrl+Shift+N` | Clear formatting |

No “BetterOneNote Studio” settings popup in your face either — BetterOneNote's toggles are injected into OneNote's **native Settings screen** (that's where stylus-only drawing lives, where it belongs).

### 🖊️ 6. Draw pill, rebuilt

![Draw pill](assets/screenshots/ribbon-draw.jpg)

- Crisp, **100% opaque** vector pens & highlighters — no more black bitmap boxes, no semi-transparent mush, no clipped selection rings.
- **Unlimited custom presets**: add your own pen/highlighter (16 colors × 5 native stroke thicknesses), tap to select, tap again to edit, reorder with `←`/`→`, or remove. Persisted on-device, with instant direct native pen-style switching.
- Official OneNote stroke widths for pens and highlighters, synced to your live pen colors.
- Eraser, lasso, shapes — a dedicated **Type / Stop** button that exits ink mode, plus auto-exit when you switch back to `Home`/`Insert`/`View`/`Table`. (Trying to draw used to crash the app; that native-handle bug is fixed.)
- Stylus-only drawing is OneNote's native setting, not a custom override fighting it.

### ☁️ 7. Sync status you can actually read

- Live indicator in the top toolbar next to Search, wired to OneNote's native sync callbacks — not a static icon guessing.
- Stationary cloud + green check when synced · smoothly rotating dual arrows while syncing · coral `!` on error.
- Tap it → syncs the page now. No diving into menus to force a sync.
- No redundant “Syncing…” toast at the bottom — the icon itself shows the state.

![View ribbon](assets/screenshots/ribbon-view.jpg)

### 🚫 Skipped on purpose

Ruler, equation editor, ink-to-math — asked about, deliberately benched. This bundle ships the features people actually use, polished, instead of everything halfway.

---

## 📸 Screenshot gallery

Captured live on device on the demo **Test page** (`this page is a test / it has content`) — real study notes are never published; ribbon close-ups in the tour above are cropped to the UI only.

| Table editing (contextual `Table` tab) | Insert Table picker (6×8 + Header row) |
|---|---|
| ![Full Table tab](assets/screenshots/full-table.jpg) | ![Insert Table grid picker](assets/screenshots/full-picker.jpg) |
| Draw (custom opaque pens + multi-color ink) | Insert |
| ![Full Draw pill](assets/screenshots/full-draw.jpg) | ![Full Insert](assets/screenshots/full-insert.jpg) |
| Home (live Bold/Italic state) | View |
| ![Full Home on Test page](assets/screenshots/full-home.jpg) | ![Full View](assets/screenshots/full-view.jpg) |

---

## ⚖️ Feature comparison — Stock Android vs iPad vs BetterOneNote

| Feature | Stock OneNote (Android) | OneNote for iPad | BetterOneNote |
|---|---|---|---|
| **Typing after Enter** | ❌ `fun` → `unf` cursor jump | ✅ | ✅ **Fixed** (`OMInputConnection`) |
| **Tablet ribbon & chrome** | ❌ Scaled-up phone UI | ✅ iPadOS top bar | ✅ **Liquid Glass** top capsule + floating pill |
| **Table creation** | ⚠️ Fixed 2×2 only | ✅ Grid picker | ✅ **6×8 drag grid**, `2×2`/`3×3`/`4×4` presets, Header row |
| **Table editing on tablet** | ❌ No Table tab | ✅ | ✅ **Full contextual `Table` tab** (rows, cols, 20-color shading, borders, delete) |
| **Hardware keyboard shortcuts** | ❌ Disabled | ✅ | ✅ **`Ctrl+B/I/U`**, lists (`Ctrl+.`/`/`/`1`), align (`Ctrl+L/E/R`), strike, clear |
| **Live formatting state** | ⚠️ Barely visible | ✅ | ✅ **Purple active glow** + live cursor font/highlight color |
| **Custom pens & highlighters** | ❌ Fixed 4 pens + 2 highlighters | ✅ | ✅ **Unlimited** custom presets (16 colors × 5 widths, reorderable) |
| **Stylus-only drawing** | ⚠️ Missing on many tablets | ✅ | ✅ Native Settings toggle (finger pans, stylus inks) |
| **Sync status indicator** | ❌ Buried in menus | ✅ | ✅ **Live toolbar cloud** + tap-to-sync |
| **Progress dialogs** | ❌ Modal blocking popup | ✅ | ✅ **Non-blocking** floating Liquid Glass pill |
| **PDF printout sharpness** | ⚠️ Blurry low-res | ⚠️ Stock | ✅ **Up to 2.5×** high-res (memory-capped) |
| **Non-root re-signed install** | n/a | n/a | ✅ `libplat.so` + MSAL spoof + `sharedUserId` strip |
| **In-place upgrades** | n/a | n/a | ✅ `versionCode` normalized (no data loss) |

---

## 🚀 Install

### Morphe Manager (recommended)

[![Add BetterOneNote to Morphe Manager](https://img.shields.io/badge/➕_Add_source-Morphe_Manager-purple?style=for-the-badge)](https://morphe.software/add-source?github=MintOcha/BetterOneNote&app=com.microsoft.office.onenote&appName=Microsoft%20OneNote&appIcon=https%3A%2F%2Fplay-lh.googleusercontent.com%2F9EfkTyLOKF8za5xRjWQOSkGn-YuXnPVYbXBN9mT_HZp9PcIuMl4wqxTBeE-iN0fbfYDqBiUdr8Vd2ip9sX2n0g%3Ds128-rw)

Manual source URL: `https://github.com/MintOcha/BetterOneNote`

### Morphe Desktop (CLI)

```bash
java -jar morphe-desktop-2.6.3-all.jar patch \
  --patches patches-1.0.0.mpp \
  -o onenote-better.apk \
  base.apk
```

### Supported versions

| OneNote version | Status |
|---|---|
| `16.0.19725.20156` | ✅ tested |
| `16.0.20625.20070` | ✅ tested |
| `16.0.20625.20126` | ✅ tested |
| anything newer | 🧪 experimental target included |

Architectures: **arm64-v8a · armeabi-v7a · x86_64**. All three patches are on by default:

1. **BetterOneNote Tablet Studio** — the ribbon, tables, draw pill, shortcuts, chrome.
2. **Fix typing cursor jump** — the newline glitch.
3. **OneNote Non-Root Native** — `libplat.so`, `sharedUserId`, MSAL spoof, versionCode normalization.

> [!WARNING]
> A re-signed build has a different signature than stock OneNote. **Back up / sync your notebooks first**, then uninstall stock OneNote before installing the patched build — Android won't install over a different signature, and uninstalling stock loses local unsynced data. On Xiaomi/HyperOS, watch the phone and tap **Install** on the USB-install prompt if it appears. Once you're on BetterOneNote, later builds install in place over it without losing data.

---

## 🗺️ Roadmap — asked for, honestly not shipped yet

Straight from the build sessions, so nothing is vapor:

- 🔒 Lock page (iPad parity)
- 🎨 Notebook recolour + richer notebook/page actions in the long-press bar
- ↕️ Rearranging notebooks & pages

Got an idea that belongs on this list? [Open an issue](https://github.com/MintOcha/BetterOneNote/issues) — especially with a screenshot from the iPad version.

---

## 🔨 Build from source

Requires JDK 21, Android SDK (`ANDROID_HOME`), and a GitHub token with `read:packages` scope (`gh auth refresh -s read:packages`):

```bash
JAVA_HOME="$TOOLS_DIR/jdk21" \
ANDROID_HOME="$HOME/Android/sdk" \
GITHUB_ACTOR="$(gh api user -q .login)" \
GITHUB_TOKEN="$(gh auth token)" \
./gradlew buildAndroid generatePatchesList
```

Architecture: 1–5 line smali hooks matched by bytecode fingerprints in `patches/`, delegating to normal Java extension classes in `extensions/` (`BetterRibbon`, `BetterPageBridge`, `TablePopups`, `PenPresets`, `GlassIcons`, `LiquidGlassDrawable`, `BetterChrome`, `BetterCanvas`, `NonRootSpoof`).

## 📋 Patches index

<!-- PATCHES_START -->
> **[v1.1.0](https://github.com/MintOcha/BetterOneNote/releases/tag/v1.1.0)**&nbsp;&nbsp;&middot;&nbsp;&nbsp;`main`&nbsp;&nbsp;&middot;&nbsp;&nbsp;**3 patches** across **1 app**&nbsp;&nbsp;&middot;&nbsp;&nbsp;[Full details](PATCHES.md)

| # | App | Patches | Version | Package |
|---|---|---|---|---|
| 1 | [**Microsoft OneNote**](PATCHES.md#microsoft-onenote-commicrosoftofficeonenote) | 3 | `16.0.20625.20126`, `16.0.20625.20070`, `16.0.19725.20156` | [`com.microsoft.office.onenote`](https://play.google.com/store/apps/details?id=com.microsoft.office.onenote) |
<!-- PATCHES_END -->

Full per-patch details: [`PATCHES.md`](PATCHES.md).

## 🙏 Credits

- Upstream tablet-workspace heritage: [youssefnoser/onenote-tablet-morphe](https://github.com/youssefnoser/onenote-tablet-morphe) — BetterOneNote unifies and extends it (ribbon, tables, ink, typing fix, shortcuts) into one standalone bundle.
- [Morphe](https://morphe.software) patching framework & Manager.

## 📄 License & disclaimer

GPL-3.0 — see [`LICENSE`](LICENSE). BetterOneNote is a community patch project, **not affiliated with or endorsed by Microsoft**. OneNote and Microsoft are trademarks of the Microsoft group of companies. Use at your own risk; your notebooks, your backup.

<div align="center">

**the right way to use OneNote** ⭐

[⬆ back to top](#betteronenote)

</div>
