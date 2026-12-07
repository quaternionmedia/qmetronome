# App store publication checklist: Google Play + Nothing

What publishing qMetronome needs: signing, listing assets and each platform's
review requirements. [`publication_checklist.md`](publication_checklist.md)
is the repository's side. A checked item is true of the repository as it
stands; an unchecked one is open work.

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
      (`GlyphToy.openManager()`) deep-links to a Nothing-only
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
- [ ] **Phone screenshots** - minimum 2, recommend 4-8.
      `docs/images/play-listing/` holds four at 1080×2160, 24-bit without
      alpha: the main screen playing, a bar queue, Settings and Help.
      `PlayListingScreenshotTest` captures them on every test run and reads
      each back against Play's size and format limits; run with
      `QMETRONOME_RECORD_LISTING=1` it also rewrites the tracked copies. They are rendered
      from source with no status bar; a capture of the home screen widget
      placed needs a device.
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
- [ ] **Data safety form** - the answer is "No data collected", and it is
      still a form to fill in in the console. Play's guidance
      ([Provide information for Google Play's Data safety section](https://support.google.com/googleplay/android-developer/answer/10787469))
      defines collecting as "transmitting data from your app off a user's
      device". The app makes no network request and carries no analytics or
      ads SDK; data only processed on the device is out of scope. Android's
      own backup copies the two settings files to the user's Google account
      (`res/xml/data_extraction_rules.xml`). The guidance does not name
      Android's backup; its nearest case is a user's upload to their own
      cloud storage account under that provider's terms, with the app never
      collecting or reading the data, which it says needs no declaration.
      `POST_NOTIFICATIONS` and the foreground service collect, transmit and
      share nothing; `PRIVACY.md`'s Permissions section says what each is
      for.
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
      `FOREGROUND_SERVICE`,
      `FOREGROUND_SERVICE_SPECIAL_USE`, `POST_NOTIFICATIONS` (requested at
      runtime only when Settings → Playback's "Persistent playback" is turned
      on, never required), and `WAKE_LOCK`, `ACCESS_NETWORK_STATE` and
      `RECEIVE_BOOT_COMPLETED` from WorkManager, a Glance dependency, plus the
      generated `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. A build with the
      Glyph Matrix SDK adds `com.nothing.ketchum.permission.ENABLE`; the
      bundle for Google Play has none of it. The app requests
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
      Toy" button. `scripts/check_build.py` reads every entry of the
      bundle and fails the run if one names the SDK. The APK attached to the
      GitHub Release is the build with the SDK.
- [ ] **Nothing's written answer.** [`glyph-sdk-permission-request.md`](glyph-sdk-permission-request.md)
      is the request. A Play bundle with the SDK waits on it.
- [x] **`NothingKey`**: Ships with the SDK's development placeholder (`"test"`);
      no production key is needed or planned.

## Nothing's distribution channel

There is no separate store submission for Nothing.

- Nothing phones take apps from Google Play.
- A Glyph Toy is not a marketplace entry. An installed app that declares the
  `com.nothing.glyph.TOY` intent filter appears in the phone's Glyph Toys
  picker; `app/src/glyph/AndroidManifest.xml` declares it, and
  `GlyphToy.openManager()` opens that picker.
- No production `NothingKey` is needed: the SDK's development placeholder,
  `"test"`, is what ships.
- [ ] **The Toy's preview image** (`drawable/toy_preview.xml`) is not checked
      against the Developer Kit's spec images (`23112_spec.svg`,
      `25111_spec.svg`) for the dimensions and format a toy's picker entry
      takes.
- Not established: whether Nothing runs a showcase or review for toys. It
  would be a visibility step, not a requirement.

## Play Console, in order

1. **Developer account.** An organisation account needs a D-U-N-S number; a
   personal account needs a closed test with at least 12 testers for 14 days
   before production access. Verification takes days.
2. **Create the app**: name `qMetronome`, default language English (United
   States), an app, free.
3. **Upload key.** `scripts/generate-release-key.bat` makes it; the four
   secrets `release.yml`'s header names go in the repository. In Setup → App
   integrity, Play App Signing holds the app signing key; the upload key
   signs the bundle.
4. **App content**: the privacy policy URL, Data safety, the foreground
   service declaration, target audience, content rating and ads, with the
   answers drafted above.
5. **Store listing**: the icon, the feature graphic, the screenshots and the
   descriptions above.
6. **A testing track first.** Cut a `v0.MINOR.PATCH` tag, take
   `app-release.aab` from its GitHub Release, and upload it under Testing →
   Internal testing or Closed testing.
