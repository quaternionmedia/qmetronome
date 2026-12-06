# What the publication checklist recorded

*2026-12-06. A retrospective: it tells what was done and why, in the words
written when each item was closed. Nothing here is maintained.*

`docs/publication_checklist.md` carried every finished item beside the open
ones, each with the story of the change. The open items stay there. The
finished ones are below as written, under the headings they sat under. The
commits and the tag annotations in `CHANGELOG.md` are the record of the
changes themselves.

## Technical Polish

- [x] **Application identity**: `applicationId`/`namespace` were still
      Android Studio's `com.example.qmetronome` template default. Renamed to
      `media.quaternion.qmetronome` (package directories, all source files,
      `app/build.gradle.kts`, the one stale path in
      `governance/qm/adr/DRAFT-glyph-matrix-sdk-dependency.md`) before any beta install
      happens, since changing it later means every existing install has to
      be uninstalled and reinstalled from scratch.
- [x] **Thread safety review**: `MidiClockSender`'s destination set is
      mutated from the main thread (UI buttons, service `onCreate`/`onClose`)
      but iterated from the tick loop's background dispatcher - was a plain
      `MutableSet` (risk of `ConcurrentModificationException`), now
      `CopyOnWriteArraySet`. `wasPlaying` is written from both threads too,
      now `@Volatile`.
- [x] **USB device identity review**: the Settings USB device list matched
      "is this row the connected one" by display name string. Two devices
      can share a name (including the generic "USB MIDI device" fallback),
      which would make the UI show the wrong row as connected. Now matches
      by `MidiDeviceInfo.id`, the platform's actual stable identity.
- [x] **BPM persistence debounce**: the new press-and-hold/drag-to-scrub
      tempo controls can call `MetronomeEngine.setBpm()` dozens of times a
      second; it was persisting to `SharedPreferences` on every single call.
      Engine state stays instant, the disk write is now debounced (250ms).
- [x] **`MidiDevice.close()` exception safety**: it declares `throws
      IOException`; `UsbMidiConnector`'s disconnect paths weren't all
      guarded, so closing an already-unplugged device could crash whatever
      UI action triggered it. All three close sites now go through one
      `closeQuietly()`.
- [x] **Branch/CI mismatch**: `.github/workflows/ci.yml` triggers on
      `main`, but the repo's only branch was `master` - meaning CI would
      never have run on a push to the actual default branch. Renamed the
      branch to `main` (nothing had been pushed yet, so this was free).
- [x] **Tracked IDE session noise**: `.idea/deploymentTargetSelector.xml`
      (last-selected run device + timestamp), `.idea/studiobot.xml` (AI
      assistant sharing opt-in), and `.idea/planningMode.xml` (a session
      approval-state UUID) were committed in the previous round - all
      per-machine/per-session state, not shared project config. Untracked
      and added to `.gitignore`.
- [x] **ProGuard/R8 rules**: Release `optimization` is currently disabled
      (`app/build.gradle.kts`), so nothing is obfuscated today — but added
      forward-looking keep rules anyway (`app/src/main/keepRules/rules.keep`)
      for the Glyph Matrix SDK and Glance's reflection-dispatched
      `ActionCallback`/`GlanceAppWidget`/`GlanceAppWidgetReceiver` classes, so
      enabling optimization later doesn't silently break either.
- [x] **Final log cleanup**: `Log.d`/`Log.e` calls in `MetronomeWidget` and
      `QMetronomeApp` were preserved for stability during on-device testing.
      With R8 now enabled for release builds, these can be stripped
      automatically via ProGuard rules if desired, but they are safe to
      leave as-is for the first beta.
- [x] **Resource optimization**: Removed the unused legacy raster launcher
      icons (`mipmap-*/ic_launcher*.webp`) — `minSdk` 33 always resolves the
      adaptive vector icon (`mipmap-anydpi-v26/`), so they were dead weight
      left over from the default Android Studio template, never updated past
      the stock green-robot art.
- [x] **v0.0.25 dependency/APK size cleanup**: `androidx.compose.material:
      material-icons-extended` was an 87.5MB dependency (confirmed via the
      Gradle cache) whose ~2000+ generated icon classes were all fully dexed
      in the unshrunk debug build the alpha track ships — for a total of 14
      icons actually used. Replaced with the much smaller `material-icons-
      core` plus 8 locally-vendored `ImageVector`s
      (`ui/icons/ExtraIcons.kt`) built from simple geometry rather than
      hand-copied bezier data. Also dropped `androidx.appcompat` and
      `com.google.android.material` (the View-based Material Components
      library, not `material3`) — both were fully unused in code, pulled in
      only because `themes.xml`'s style inherited
      `Theme.MaterialComponents.NoActionBar`; switched to a plain platform
      theme instead. Net effect: the built debug APK dropped from ~64MB to
      ~29MB (the remainder is legitimate — Glance's widget stack transitively
      needs WorkManager/DataStore/Room-util).
- [x] **v0.0.25 audio output latency**: `ClickPlayer.buildTrack()`'s
      `AudioTrack.Builder` now sets `PERFORMANCE_MODE_LOW_LATENCY` — the
      standard platform API for a short, timing-sensitive one-shot trigger
      like this, previously left at the platform's default output path.
- [x] **v0.0.25 dedicated timing dispatcher**: `MetronomeEngine` and
      `MidiClockSender` previously ran their beat-firing/render/audio-
      lookahead/clock-tick loops on the implicit `Dispatchers.Default` shared
      thread pool, with no isolation from whatever else happened to be
      running on it. `engine/TimingDispatcher.kt`'s `newTimingDispatcher()`
      gives each subsystem its own small dedicated pool instead. Tried a
      genuine single thread first — measurably broke it (a tight lookahead
      poll starved the actual beat-firing coroutine at fast tempos, zero
      beats fired in 700ms at 400 BPM where several were expected); settled
      on 3 threads (matching the number of concurrent loops a single engine
      can run) after that regression and a follow-up, harder-to-reproduce
      scheduling-jitter flake in an unrelated bar-boundary timing test both
      pointed the same direction. **Superseded later in this same round** by
      the sample-clocked streaming audio engine entry below: `newTimingDispatcher()`
      now hands out exactly one dedicated thread per role rather than a
      shared pool, and `MetronomeEngine` grew a 4th role (the streaming
      writer) - this entry is kept as the historical record of why per-role
      isolation mattered in the first place, not a description of the
      dispatcher's current shape.
- [x] **v0.0.25 render-path allocation reduction**: `GlyphCanvas` used to
      allocate a fresh `IntArray(size*size)` on every visualizer `render()`
      call (40×/sec while playing) — now pooled/reused (`GlyphCanvas.
      BufferPool`), with one defensive `.copyOf()` kept in
      `MetronomeEngine.renderFrame()` right before anything reaches the
      published `StateFlow` (preserving the pre-existing "never republish a
      mutated array" safety guarantee this same file already documented and
      relied on). `MetronomeGlyphService`'s frame collector also now skips
      pushing to the real Glyph Matrix hardware when the new frame is
      pixel-identical to the last one actually pushed.
- [x] **Audio-lookahead busy-spin at high tempo (real bug, reported on-device
      at 300 BPM)**: `MetronomeEngine.startAudioLookahead()` (renamed
      `startAudioScheduling()` in the streaming-engine rewrite below)'s loop,
      after a beat's audio was resolved/fired, looped straight back to the
      top with **no delay at all** for the rest of the offset window (up to
      the full `|audioOffsetMs|`, default 30ms) — one of the engine's 3
      dedicated timing threads (a shared pool at the time; see the dedicated-
      timing-dispatcher entry above) pegged at 100% CPU every single beat. At
      60 BPM that's
      3% of the beat interval, easy to miss; at 300 BPM it's 15%, real
      scheduling contention with the tick/render loops sharing that same
      small pool — the actual cause of the reported timing breakdown, not a
      flaw in the drift-corrected clock math itself. Fixed: every loop
      iteration now delays a bounded slice regardless of whether it just
      fired, mirroring the pattern already correct in the "still waiting"
      branch and in `MidiClockSender`'s own resync loop. New regression test
      asserts click-to-click spacing stays even at 400 BPM.
- [x] **Per-sound `AudioTrack` pool**: `ClickPlayer` used to retrigger the
      same single `AudioTrack` instance per `ClickSound` every beat — now 2
      alternating instances per sound (`GlyphCanvas.BufferPool`'s round-robin
      precedent), so a retrigger never has to interrupt its own
      still-decaying predecessor. Bounded, precedented hardening alongside
      the busy-spin fix above, not a response to a separately-confirmed bug
      of its own.
- [x] **`docs/realtime-audio-roadmap.md`**: scoped (not implemented) the
      longer-term direction named alongside the bug report above -
      independent audio-channel routing per beat type, multiple simultaneous
      beat "threads" (true polyrhythm), per-beat-type MIDI actions - and what
      in today's design already accommodates vs. would need to change.
- [x] **v0.0.25 sample-clocked streaming audio engine (real rewrite, not a
      further mitigation)**: on-device testing after the busy-spin fix above
      still showed real placement error at 300+ BPM - the discrete
      `MODE_STATIC` retrigger model rides the OS scheduler's own granularity
      for *when the trigger call happens*, which isn't the same thing as
      *when the audio is produced*, no matter how well-isolated the thread
      is. `engine/StreamingClickEngine.kt` replaces it with one continuously-
      running `MODE_STREAM` `AudioTrack`; a dedicated writer thread mixes each
      click's waveform into the stream at an exact sample-frame offset,
      computed by self-calibrating `AudioTrack.getTimestamp()`'s
      frame<->nanoTime mapping against `System.nanoTime()` (the two-arg
      overload that names a specific timebase turned out to be `@SystemApi`,
      not in the public SDK - confirmed against the actual android-35/36 stub
      jars). `ClickPlayer`'s old discrete-retrigger path is kept as an
      automatic fallback (`StreamingClickEngine.hasFailedWarmup`,
      `MetronomeEngine.usingStreamingClickEngine`) if `MODE_STREAM`
      construction or timestamp warm-up doesn't cooperate on a given device.
      `MetronomeEngine` also moved from one shared timing dispatcher to four
      dedicated ones (clock/render/audio-schedule/audio-writer - the writer
      specifically can never share a thread with anything else, since its
      `AudioTrack.write()` calls block for real), and the render loop
      tightened from 25ms to 10ms ticks. Found and fixed two genuine
      concurrency bugs uncovered by this rewrite along the way: a beat-
      resolution cache that could clobber a validly-resolved future beat when
      accessed from truly parallel threads for the first time (fixed by
      switching from a single nullable slot to a small map keyed by beat
      number), and a resolve-ahead window that was firing a full beat early
      instead of just the configured offset's lead time (both caught by the
      existing Robolectric regression tests, not by inspection).
- [x] **v0.0.25 tempo-stability tightening pass, round 2**: a follow-up review
      of the streaming rewrite above found the predictive scheduling loop
      pushed a beat's schedule to `StreamingClickEngine` only once within the
      configured `audioOffsetMs`'s own lead window - correct for the old
      discrete-trigger model, but not enough for the new one: the writer
      thread's own `AudioTrack` buffer keeps its `framesWritten` cursor
      running some amount *ahead* of real time (steady-state, from its
      blocking `write()` calls), so a push arriving only `|offsetMs|` early
      could still land *after* the writer had already committed that frame -
      silently losing precise placement for exactly the leading case this
      rewrite was for, falling back to "fires at the earliest frame the
      writer can still place it" instead. Fixed: `StreamingClickEngine.
      leadMarginNanos()` exposes the buffer's own duration; the scheduling
      loop now pushes that much earlier still, capped by *both* an absolute
      ceiling (100ms - generous for a real low-latency buffer) and a fraction
      of the current beat interval (25% - what actually binds at fast tempos,
      where the absolute cap alone could still encroach into resolving more
      than one beat ahead, re-triggering the exact class of bug the rewrite's
      own resolve-ahead fix above was for; caught by the same regression
      tests going flaky again at 400 BPM before the fractional cap was
      added). Also tightened `InternalClockSource`'s own live-bpm poll
      granularity (`POLL_SLICE_MS`) from 30ms to 3ms, matching the audio-
      scheduling loop's own cadence - safe now that the clock loop has a
      genuinely dedicated, uncontended thread, and negligible overhead even
      at the very slow end of the new BPH range (a cheap nanoTime() poll,
      not a delay affecting the eventual beat's own firing precision).
- [x] **v0.0.25 BPH floor bug**: `EXTENDED_MIN_BPM` was a bare `0.1f` constant
      - exactly 6 BPH (0.1 × 60) - so the extended range could never go below
      6 beats/hour no matter how far a press-and-hold or drag went, regardless
      of the generous-sounding "0.1 BPM" label. Now derived from a new
      `MIN_BPH = 0.1f` (one beat per *ten hours*) instead of the other way
      around, so the number that actually matters is the explicit one.
- [x] **v0.0.25 logarithmic BPH/BPS stepping**: outside the normal 1-400 BPM
      range, both the +/- hold-repeat buttons and the BPM drag gesture used to
      apply the same flat step size the normal range uses - imperceptible
      near the old 3000 BPM ceiling, a giant single leap near 0.1 BPH.
      `MainScreen.kt`'s new `steppedBpm()` switches to a multiplicative
      formula outside the normal range instead (unchanged, flat stepping
      inside it - later tuned from 5%- to 10%-per-step, see the "BPM drag
      responsiveness cliff" entry below), so traversal feels far more
      equally responsive at either extreme of the 0.1-12000 BPM span.
- [x] **v0.0.25 drag-to-scrub on time signature numbers**: `TimeSignatureNumberRow`
      (both beats-per-bar and unit-note-value) had steppers and long-press-to-
      type but no drag gesture, unlike the BPM number. Added a second
      `pointerInput` block with a locally-remembered pixel accumulator (same
      shape as `PreviewBox`'s existing swipe accumulator - needed since these
      are `Int`-backed engine state, unlike BPM's `Float`, so reading the value
      back between drag events would silently discard sub-step progress) at
      the same 6dp-per-step sensitivity as BPM's own drag.
- [x] **v0.0.25 BPM/BPH/BPS unit switcher + unit-aware direct entry**: there
      was no way to type or jump directly to a value in BPH/BPS terms - the
      long-press dialog only ever accepted raw BPM (typing "30 BPH" meant
      mentally converting to "0.5" first), and reaching BPH/BPS at all meant
      dragging the whole way there through the log-scale steps. `ui/BpmUnit.kt`
      adds an explicit `BpmUnit` (BPM/BPH/BPS) with conversion helpers
      (`bpmToUnitValue`/`bpmFromUnitValue`/`bpmRangeFor`/`bpmDefaultUnitValue`),
      matching `bpmDisplayValue`/`bpmDisplayUnit`'s own thresholds exactly so
      the two can never disagree. `ui/BpmUnitEntryDialog.kt` (replacing the
      generic `NumericEntryDialog` for BPM specifically) adds unit chips to
      the long-press dialog - switching units is the "convert between BPH/BPM/
      BPS" affordance itself. Settings gets a matching "Jump to unit" chip row
      (mirroring the "Outgoing clock feel" chips) that jumps straight to a
      representative value in whichever unit is picked, auto-enabling extended
      range if needed - a quick escape from having to drag the whole way there.
- [x] **v0.0.25 BPM drag responsiveness cliff at the BPM=1 boundary**: right at
      the boundary between flat/additive stepping (inside 1-400) and
      multiplicative/log stepping (outside it), a log step's *absolute* size
      at bpm≈1 was `1 * (LOG_BPM_STEP_FACTOR-1)` - at the original 5% factor,
      a 20x smaller step than the flat range's fixed `+1`, so dragging across
      that exact boundary felt like the control suddenly barely responding.
      Bumped the factor 5%→10%, narrowing (not eliminating - a single constant
      factor can't be continuous at both the 1 *and* 400 boundary at once,
      since they differ by 400x) the cliff to ~10x. The new unit
      switcher/long-press-convert dialog above exist as the precise,
      non-drag path into BPH/BPS specifically because of this remaining
      tension - see `LOG_BPM_STEP_FACTOR`'s kdoc for the full reasoning.
- [x] **v0.0.25 BPS ceiling raised 3000→12000 BPM (50→200 BPS)**: an estimate,
      not a measured device limit - `StreamingClickEngine`'s sample-frame
      placement has no hard ceiling of its own, so the real constraint is
      `InternalClockSource`'s tick loop keeping up with its own overhead
      rather than repeatedly hitting its stale-wait resync path. A 5ms floor
      interval is deliberately generous headroom on a dedicated
      `THREAD_PRIORITY_URGENT_AUDIO` thread - see `EXTENDED_MAX_BPM`'s kdoc,
      and revisit from real on-device profiling if it's off in either
      direction for a given device.
- [x] **v0.0.25 "Outgoing clock feel" Settings copy clarified**: the
      Mechanical/Organic explanation didn't say this setting only affects the
      MIDI clock *sent to other apps/gear*, not this app's own click/flash -
      easy to test by just listening to the phone and conclude "doesn't do
      much," when the real test needs a device actually receiving the
      outgoing clock. Added a sentence making that explicit.

## Documentation

- [x] **Tempo controls & MIDI clock-out**: README's "Using qMetronome" section covers the
      press-and-hold step buttons, drag-to-scrub, and bidirectional MIDI clock (virtual + USB,
      both ways) as narrative; its Glossary covers the same ground by class/file name (`ui/` and
      `midi/`). `docs/external-midi-clock.md` and the MIDI ADR cover the design rationale,
      including the deliberate choice to allow rather than block
      following-and-sending-to-the-same-USB-device.
- [x] **Widget implementation**: `docs/home-screen-widget.md` documents the
      `collectAsState` reactivity pattern and the round-by-round path to it.
- [x] **User guide**: README's "Using qMetronome" section has "A widget for the home screen"
      (placement, toggle, the background-tap app shortcut, why it's not a live preview).
- [x] **Developer handover**: the standalone `walkthrough.md` has been
      folded into `docs/home-screen-widget.md` as that doc's fourth test
      round, instead of living as a second, overlapping narrative of the same
      debugging thread. [`docs/README.md`](../docs/README.md) is the new top-level
      index tying every doc to its corresponding ADR.
- [x] **Beat Overrides, Phrase Actions, Trigger, and bar/phrase proportional scaling**:
      README's "Using qMetronome" → "Staying in sync with other gear" covers overriding one
      beat/phrase and the manual Trigger action as narrative; the Glossary's `MidiActionSender`/
      `HelpScreen` entries cover the same ground by class name, including the one MIDI category
      whose five topics needed `HelpScreen` restructured to demo them live rather than a shared
      control. `governance/qm/adr/DRAFT-per-beat-and-phrase-midi-overrides.md` covers the design
      rationale (the override-layering model, and reusing TAP instead of a fourth transport
      button). All three MIDI topics this round added now have `docs/user-guide/` video coverage,
      not just a static screenshot - the same bar as `bar-queue-management`/`phrase-queue-
      management`, which the earlier per-beat-type MIDI actions round didn't extend to since
      they didn't exist yet.

## Compliance & Meta

- [x] **Iconography**: Launcher icon finalized (navy/white monochrome
      metronome mark matching the app's theme) and the widget now sets
      `previewImage` (reusing the existing `toy_preview` asset rather than
      adding a redundant new one).
- [x] **Permissions**: Reviewed the merged manifest. Beyond the Glyph Matrix
      SDK's own permission, everything else (`WAKE_LOCK`,
      `ACCESS_NETWORK_STATE`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`,
      the dynamic-receiver signature permission) is auto-merged by
      WorkManager, a transitive dependency of Glance — not declared by this
      app directly, and not safely removable without breaking the widget
      update reliability the last several rounds of work were about. Nothing
      unnecessary found.
- [x] **Nothing key**: Hardcoded to the SDK's development placeholder (`"test"`).
      No production key is needed or planned — shipping with `"test"` is intentional.

## Final Manual Verification
- [x] **Double-tap and long-press on preview**: now covered end-to-end by
      `PreviewGestureScreenshotTest` (double-tap toggles play/stop, long-press
      opens Settings, swipe cycles visualizers - see
      [`docs/user-guide/`](../docs/user-guide/README.md)'s Glyph Matrix section). Remaining
      manual nuance, if ever revisited: real-finger gesture disambiguation
      timing (a brief swipe not accidentally read as a long-press) isn't
      something a synthetic touch sequence can fully stand in for.
- [x] **HOLD staging**: now covered by `HoldButtonScreenshotTest`'s momentary
      test - stages a tempo change while held (display shows the staged
      value, engine's real bpm untouched), then flushes it in one step on
      release.
- [x] **v0.0.25 time signature drag-to-scrub**: now covered by
      `TimeSignatureDragScreenshotTest` - drags both the beats-per-bar and
      unit-note-value numbers through a real gesture and confirms each moves
      the expected direction.
- [x] **v0.0.25 BPM long-press unit-aware entry**: now covered by
      `BpmUnitEntryDialogScreenshotTest` - opens on the natural unit showing
      the real current value, switching chips resets to a sensible default
      rather than a nonsense converted number, and confirming converts back
      to raw bpm correctly.
- [x] **v0.0.25 Settings "Jump to unit" switcher**: now covered by
      `SettingsJumpToUnitScreenshotTest` - tapping each of the BPM/BPH/BPS
      chips jumps to a representative value in that unit's range and
      auto-enables Extended range. Not explicitly asserted: tapping the
      already-active unit's chip is a no-op (a minor edge case, low risk).
