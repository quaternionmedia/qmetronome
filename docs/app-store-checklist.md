# App store publication checklist: Google Play + Nothing

What's needed to actually publish qMetronome, as distinct from
[`publication_checklist.md`](publication_checklist.md) (repo/code
readiness - signing keys, listing assets, and platform-specific review
requirements live here instead). Structured the same way: checked items are
verified true today, unchecked items are real open work, and anything I
don't have confident first-hand knowledge of is flagged as such rather than
guessed at.

## Is this a Nothing-only app, or a general Android app?

This matters because it decides almost everything else below, so it's
worth establishing first rather than assuming.

- [x] **Verified by reading the code, not just asserting it**: `MainActivity`,
      `engine/`, `ui/`, `midi/`, and `visualizers/` import nothing from the
      closed `com.nothing.ketchum.*` SDK - confined entirely to `app/src/glyph/` (see
      `governance/qm/adr/DRAFT-glyph-matrix-sdk-dependency.md`, enforced by CI). The app's
      core (tempo engine, on-screen matrix preview, MIDI clock in/out,
      audible click, the home screen widget) works on **any Android 13+
      device**, Nothing or not.
- [x] **Verified graceful degradation on non-Nothing hardware**: the Glyph
      Toy service only registers if `Common.is23112()`/`is25111p()` match
      (`GlyphMatrixToyService.registerDevice()`), logging a warning and
      doing nothing further otherwise. The "Activate as Glyph Toy" button
      (`MainActivity.openGlyphToysManager()`) deep-links to a Nothing-only
      system activity and catches `ActivityNotFoundException` with a toast
      if it doesn't exist. Neither path crashes or blocks the rest of the
      app on non-Nothing hardware.
- [x] **No manifest restriction**: no `<uses-feature android:required="true">`
      ties the app to Glyph hardware; `android.software.midi` is the only
      declared feature and it's `required="false"`.
- **Recommendation**: list broadly on Google Play, not restricted to
  Nothing devices. Frame the Glyph Matrix integration as a bonus for Phone
  (3)/(4a) Pro owners in the store description, not the headline - the app
  is a fully-functional metronome/MIDI-clock tool without it.

## Google Play

### Store listing (blocking - Play Console won't let you submit without these)

- [ ] **Privacy policy URL** - mandatory for every app in Play Console
      regardless of whether it collects data. Drafted [`PRIVACY.md`](../PRIVACY.md)
      (no data collected, no analytics, no network calls) - paste its GitHub
      URL into Play Console once pushed:
      `https://github.com/quaternionmedia/qmetronome/blob/main/PRIVACY.md`
- [ ] **App icon, 512×512 PNG** - export from the existing adaptive icon
      source (`drawable/ic_launcher_foreground.xml` +
      `drawable/ic_launcher_background.xml`); this is a separate upload from
      the in-app adaptive icon resource.
- [ ] **Feature graphic, 1024×500** - needs new artwork; nothing in the repo
      is sized for this.
- [ ] **Phone screenshots** - minimum 2, recommend 4-8. None exist yet
      (expected - these need a real device/emulator, not something to
      generate from source). Suggest: main screen mid-beat with a visualizer
      active, the full-screen settings overlay (visualizer picker + MIDI
      clock section), and the home screen widget placed.
- **The Play bundle has no Glyph Matrix output.** It is built with
  `-PwithoutGlyphSdk` (see "The closed Glyph Matrix SDK and redistribution"
  below), so the listing does not mention the Glyph Matrix or Nothing phones.
- [ ] **Short description** (≤80 chars) - "Metronome & tempo visualizer for musicians, with MIDI clock sync."
- [ ] **Full description** (≤4000 chars) -
      "qMetronome is a precision metronome and tempo visualizer for performing and
      practicing musicians, built for any Android 13+ phone.

      Key Features:
      - Multiple Input Methods: Tap tempo, step buttons, or drag-to-scrub.
      - Bar Queue: Line up a sequence of differently-metered, differently-paced bars for a
        whole set ahead of time.
      - MIDI Clock Sync: Send/receive MIDI clock over USB or inter-app.
      - Precision Timing: Drift-corrected engine for rock-solid performance.
      - Home Screen Widget: Toggle play/stop directly from your launcher.
      - Minimalist Design: Pure monochrome aesthetic.

      qMetronome is open source and collects zero user data."
- [ ] **App category** - "Music & Audio" fits better than "Tools" given the
      metronome/MIDI framing.
- [ ] **Content rating questionnaire** - nothing in the app suggests
      anything other than "Everyone"; still has to be filled out in console.
- [ ] **Data safety form** - draft answer is "No data collected": no network
      requests in app code, no analytics/ads SDKs, `SharedPreferences` only
      and never transmitted (see `PRIVACY.md` for the full reasoning). Still
      has to be filled out as a form in console, not just asserted in a doc.
      The persistent-playback feature's permissions (`POST_NOTIFICATIONS` and
      the foreground service itself) don't change this answer - neither
      collects, transmits, or shares data; see `PRIVACY.md`'s Permissions
      section for what each is for.
- [ ] **Ads/target-audience declarations** - no ads, not designed for
      children.

### Build & signing (blocking)

- [x] **Release signing configuration prepared**: The build now loads signing
      credentials from a local (non-committed) `keystore.properties` file.
      Use `scripts/generate-release-key.bat` to create your upload key.
- [ ] **Android App Bundle, not APK** - Play requires `.aab` for new apps.
      `release.yml` builds `app-release.aab` for every `v*` tag once the four
      upload-key secrets are in the repository; generating the key and adding
      the secrets is the open part.
- [x] **`versionCode`/`versionName` come from the tag**: `release.yml` passes
      `vMAJOR.MINOR.PATCH` as the versionName and MAJOR×10000 + MINOR×100 +
      PATCH as the versionCode, which increases with every later tag as Play
      requires.
- [x] **R8/optimization is enabled** for release builds (`isMinifyEnabled = true`, `isShrinkResources = true`).

### Permissions & API level

- [x] **The merged release manifest's permissions**
      (`app/build/intermediates/merged_manifest/release/`):
      `com.nothing.ketchum.permission.ENABLE`, `FOREGROUND_SERVICE`,
      `FOREGROUND_SERVICE_SPECIAL_USE`, `POST_NOTIFICATIONS` (requested at
      runtime only when Settings → Playback's "Persistent playback" is turned
      on, never required), and `WAKE_LOCK`, `ACCESS_NETWORK_STATE` and
      `RECEIVE_BOOT_COMPLETED` from WorkManager, a Glance dependency, plus the
      generated `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. The app requests
      no battery-optimization exemption: Play allows the direct request only
      for the use cases Android's Doze guidance lists, and a metronome is not
      one. `PlayPolicyManifestTest` refuses that permission.
- [x] **`targetSdk` 36.** Play requires API 36 for new apps and app updates
      from 2026-08-31 (Play Console Help, "Target API level requirements").
- [ ] **Foreground service declaration.** `engine/PersistentPlaybackService`
      calls `startForeground()` only while "Persistent playback" is on and the
      metronome is playing. It is declared
      `foregroundServiceType="specialUse"`, with its subtype in
      `android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE`, the property name Play's
      review reads (`PlayPolicyManifestTest` checks it). Play Console's App
      content page asks, for each type: what the feature does, the impact if
      it is deferred or interrupted, a link to a video showing the steps that
      start it, and a use case. Every type is reviewed.
- [x] **The privacy policy is linked inside the app**, as Play's User Data
      policy requires of every app: "Privacy policy" at the bottom of
      Settings opens `PRIVACY.md` at the URL the store listing gives.

### The closed Glyph Matrix SDK and redistribution

- [ ] **The SDK's terms are the Glyph SDK End User License Agreement**,
      `LICENSE.md` in the GlyphMatrix-Developer-Kit. It grants use of the SDK
      for integrating its functionality in an application, forbids
      redistributing the SDK except as the agreement authorises, and forbids
      commercial use without Nothing's written permission. The AAR is
      therefore not in this repository; the build fetches it from the kit.
      The text does not say whether a published Play Store APK that contains
      the SDK is within the grant, and a paid or monetised release needs
      Nothing's written permission first - the agreement gives the address
      to ask at.
- [x] **The bundle for Google Play holds none of the SDK.** `release.yml`
      builds it with `-PwithoutGlyphSdk`: no SDK classes, no Glyph Toy
      service, no `com.nothing.*` manifest entry, and no "Activate as Glyph
      Toy" button. `scripts/check_no_glyph_sdk.py` reads every entry of the
      bundle and fails the run if one names the SDK. The APK attached to the
      GitHub Release is the build with the SDK.
- [ ] **Nothing's written answer.** [`glyph-sdk-permission-request.md`](glyph-sdk-permission-request.md)
      is the request. A Play bundle with the SDK waits on it.
- [x] **`NothingKey`**: Ships with the SDK's development placeholder (`"test"`);
      no production key is needed or planned.

## Nothing's distribution channel

I want to be explicit here about the boundary between what's verified from
this codebase and what would just be me guessing at a process I don't have
confident knowledge of.

**What's confirmed and already done:**

- Nothing phones run Android with Google Play as the primary app store -
  nothing in this project or the Developer Kit suggests a separate "Nothing
  App Store" for general app distribution.
- "Glyph Toy" isn't a separate marketplace submission. It's the
  `com.nothing.glyph.TOY` intent-filter (already declared in
  `AndroidManifest.xml`) that makes an *installed* app appear in the
  on-device Glyph Toys picker - confirmed by `MainActivity`'s own deep link
  to `com.nothing.thirdparty.matrix.toys.manager.ToysManagerActivity`, a
  system activity, not a store. Once qMetronome is on Play and a user
  installs it on a supported Nothing phone, it already qualifies for that
  picker with no further submission step - this part is done in code today.
- The Glyph Toy preview image (`drawable/toy_preview.xml`) has been replaced
  with generated pixel art matching the app's own static-logo pose (see
  README's Setup notes) - no longer the bare placeholder it was. It has
  **not** been checked against the Developer Kit's own spec images
  (`23112_spec.svg` / `25111_spec.svg`) for exact dimension/format
  conventions Nothing expects for a submitted toy, which is worth doing
  before this is genuinely ready, since it's what users see in the picker.

**What I don't have verified knowledge of, and would be guessing at if I
wrote specific steps:**

- Whether Nothing runs any kind of curated showcase, featured-toys list, or
  community review process beyond the technical registration above. I
  genuinely don't know one way or the other with confidence - if it exists,
  it would be an optional visibility step, not a publication requirement,
  since the technical path to "this app works as a Glyph Toy" is already
  complete.

**Bottom line for Nothing**: there's no separate store submission to do, and no
production `NothingKey` is needed — the app ships with the SDK's development
placeholder (`"test"`) intentionally.

## Suggested order of operations

1. Generate/secure a release signing setup (human-managed secret - start
   this early, it's the slowest-moving piece).
2. Finish the listing assets (icon export, feature graphic, screenshots,
   descriptions).
3. Fill out Play Console's Data safety / content rating / ads forms using
   this doc's drafted answers.
4. Push `PRIVACY.md`, build a signed release AAB, submit to a closed/internal
   testing track first rather than production - this is explicitly a beta.
