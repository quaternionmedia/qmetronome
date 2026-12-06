# Publication Checklist

What is still open before qMetronome ships, on the repository's side. Submitting
to Google Play is [`app-store-checklist.md`](app-store-checklist.md). An item
is removed when it is done; the commit that does it is the record.
[`../perspectives/2026-12-06-what-the-publication-checklist-recorded.md`](../perspectives/2026-12-06-what-the-publication-checklist-recorded.md)
holds the items this page carried as done.

One workflow, `release.yml`, builds both release tracks (`CONTRIBUTING.md` →
Cutting a release):

- **Alpha (`v0.MINOR.PATCH`)**: a GitHub pre-release carrying the signed AAB
  that Google Play's testing tracks take, and a signed APK for installing
  directly. Without the upload key in the repository secrets it carries a
  debug APK and no bundle.
- **Release (`v1.0.0` and later)**: the same assets, and the signing secrets
  are required. The manual verification items below apply here.

## Repository Governance

These are GitHub repo-settings changes, not code - deliberately left as manual
steps for whoever has admin access, rather than attempted via `gh api` against
a guessed ruleset.

- [ ] **Branch protection on `main`**: no ruleset has been decided yet. Typical
      starting point to consider: require the `ci.yml` status check to pass
      before merging, require at least one PR review, disallow force-push and
      branch deletion. Decide the exact rules and apply them via GitHub's
      Settings → Branches UI (or `gh api repos/:owner/:repo/branches/main/protection`
      once the ruleset is decided) - not something to configure blind.

## Final Manual Verification

All of these need a physical device and are tracked here rather than
attempted blind. See `docs/home-screen-widget.md`'s manual test checklist
for the widget-specific ones (cold start, app-shortcut tap, idle-period
reactivity) and `docs/usb-midi-test-plan.md` for the USB MIDI ones.

- [ ] **Cold start**: place widget on a fresh install before opening the app.
- [ ] **Multi-widget**: place two widgets and verify they stay in sync.
- [ ] **Dark/light mode**: verify widget readability against different
      wallpapers/launcher themes — the widget (like the app) is intentionally
      black/white regardless of system theme, so there's no light/dark code
      branch to test, just legibility in practice.
- [ ] **Tempo controls on-device**: press-and-hold acceleration feel and
      drag-to-scrub sensitivity were tuned by reading the code, not by
      holding a phone - confirm both feel right (not too twitchy, not too
      sluggish) on real hardware, and that all three input methods (tap
      tempo, step buttons, drag) agree with each other and the Glyph Matrix.
- [ ] **MIDI clock-out, virtual**: confirm another app on the same phone can
      pick "qMetronome Clock" as a MIDI input and actually receives clock
      when "Send MIDI clock" is on - this path has never run end-to-end on a
      device, only compiled and unit-tested against a fake `MidiReceiver`.
- [ ] **MIDI clock-out, USB**: per `docs/usb-midi-test-plan.md` section 5 -
      sending to a USB device, following one device while sending to
      another, and the deliberately-allowed-not-blocked case of following
      and sending to the *same* device (the one combination with a real,
      documented, unverified loop risk if that device echoes MIDI Thru).
- [ ] **MIDI device starring/auto-reconnect**: per `docs/usb-midi-test-plan.md`
      section 6 - star a device, unplug/replug it (with Settings both open
      and closed) and confirm it reconnects and restores its follow/send
      state automatically, and that unstarring actually stops that from
      happening rather than just hiding the star icon.
- [ ] **Idle glyph**: with the metronome stopped, the preview should show a
      very faint version of the current visualizer's resting pose rather than
      a black square. Confirm it's visible but not distracting, and that it
      updates when the visualizer is changed from Settings.
- [ ] **BPM direct entry**: long-pressing the BPM number should open a
      numeric entry dialog. Confirm the keyboard auto-focuses, the current
      BPM is pre-selected, values outside 1–400 are rejected, and the
      running engine immediately reflects the new tempo on confirm.
- [ ] **Visual timing offset feel**: set a large positive or negative offset
      (e.g. ±200 ms) in Settings → Visual timing offset, run the metronome,
      and confirm the flash/animation visibly leads or lags the audible click
      by a perceptible amount. Reset to 0 ms and confirm alignment restores.
- [ ] **Compact landscape layout**: rotate to landscape with the toggle off
      (default) — controls should overflow as before. Enable compact mode in
      Settings, rotate again — preview and controls should sit side-by-side,
      all controls reachable without scrolling.
- [ ] **Random mute + progressive mute ramp**: enable random mute at a mid
      probability and confirm clicks actually drop out audibly and
      unpredictably (not on a fixed pattern); separately, enable progressive
      mute and confirm the mute probability visibly ramps over the configured
      duration rather than jumping straight to its target.
- [ ] **Latch mode - stop() force-clear only**: the promote-to-latch/stays-
      staged-without-holding/subsequent-tap-flushes-and-exits sequence is now
      covered by `HoldButtonScreenshotTest`'s sticky-latch test. Not covered
      (still needs a real device/session): confirm `stop()` force-clears an
      active latch rather than leaving it stuck engaged across a stop/start
      cycle.
- [ ] **Bar queue end-to-end**: add several bars with different beats-per-bar/
      BPM/unit-note-value combinations, confirm each recalls its own tempo
      correctly on tap-to-jump, confirm long-press removes a bar, confirm the
      trash/reset button (always showing its red destructive-action badge)
      requires a long-press (a plain tap should do nothing) before it clears
      the whole queue back to a single default bar, and cycle through
      all three `QueueMode`s (confirm playback order/looping behavior matches
      each mode's intent).
- [ ] **Per-bar visualizer pinning**: pin a specific visualizer to one bar in
      the queue (distinct from the global visualizer pick), jump to that bar
      via tap and via normal playback advance, and confirm the pinned
      visualizer is the one that actually renders both times rather than the
      global default.
- [ ] **Tempo-preserving denominator changes**: change a bar's unit note
      value (e.g. 6/4 ↔ 3/2 style) and confirm the audible tempo is unchanged
      (BPM rescales to compensate) rather than the metronome suddenly
      speeding up or slowing down.
- [ ] **Ambient glyph background (`QueueOverlay`) on hardware**: with a
      multi-bar queue active, confirm the per-bar row overlay actually renders
      on the physical Glyph Matrix (not just the on-screen `MatrixPreview`)
      and blends *behind* the active visualizer (brightens, never masks or
      clips it) — this pixel-blending behavior is unit-tested against
      `IntArray` output but has never been confirmed against the real LED
      hardware's brightness/gamma response.
- [ ] **Visualizer toggles**: in Settings, exercise all four
      combinations of "Bar queue background" and "Beat visualizer" (both on,
      both off, each on alone) and confirm the Glyph Matrix output matches
      each combination — in particular, confirm "both off" shows a blank/idle
      glyph rather than a stale frame from before the toggle was flipped.
- [ ] **Visual offset default**: on a fresh install (or after
      clearing app data), confirm Settings → Visual timing offset shows -50 ms
      rather than 0, and that the flash/click feel reasonably in sync out of
      the box - adjust from there by feel per device.
- [ ] **MIDI transport start**: connect an external MIDI clock
      source that sends Start (`0xFA`) before its clock ticks, hit play on
      that source, and confirm the Glyph Matrix shows exactly one "bar"
      flash before the first regular beat - not two in a row.
- [ ] **Tunable click sounds**: in Settings → Click, expand the
      section and switch between the Bar/Beat/Accent tabs, changing each
      one's waveform, frequency and duration; enable "Audible click" and
      confirm all three sound distinct and update live as the sliders move.
      Confirm a fast tempo (short beat interval) doesn't glitch or drop
      clicks when a sound retriggers before its previous decay finished.
- [ ] **Firework visualizer**: select "Firework" in Settings →
      Visualizer and confirm it renders a radiating spark burst on both the
      on-screen preview and the physical Glyph Matrix, bigger/brighter on
      bar 1 than on other beats.
- [ ] **Mechanical/Organic clock-out feel**: with "Send MIDI clock"
      on and following an external clock (repeater case), toggle Settings →
      Clock → "Outgoing clock feel" between Mechanical and Organic and
      confirm a listening device/DAW can perceive the difference - Mechanical
      should feel steadier, Organic should let the followed clock's own
      natural imperfection through rather than ironing it flat. **This mode
      has no effect on this app's own click/flash** - it only changes the
      MIDI bytes sent out, so this genuinely can't be evaluated by ear on the
      phone alone; a real receiving device/DAW is the only way to hear a
      difference (confirmed as working-as-designed this round when reported
      as "not much effect" - the report was testing without a receiver).
- [ ] **Outgoing clock phase lock**: run a long session (several
      minutes) with "Send MIDI clock" on in Mechanical mode, internal clock
      (not following anything), and confirm a device receiving our clock
      stays aligned to our own audible/visual beat throughout, rather than
      gradually drifting out of phase - this was the bug Mechanical mode's
      per-beat resync fixes; Organic mode is expected to drift more freely.
- [ ] **Collapsible Settings UI**: open Settings fresh and confirm
      every section shows collapsed by default with exactly one control
      visible (its title's single most relevant switch/slider), expands on
      tap without also toggling that control, and that the Click section's
      Bar/Beat/Accent tabs switch cleanly without losing any tab's edits.
- [ ] **Long-press-to-reset**: confirm a plain tap on the bar-queue
      trash/reset icon does nothing, and only a long-press actually clears
      the queue back to a single default bar.
- [ ] **Glyph Toy unlock behavior**: with persistent playback OFF
      (default), start playback via the Glyph Toy, lock and unlock the
      phone, and confirm playback stops (today's existing, intentional
      behavior - unchanged). Separately, confirm deliberately swiping to a
      different Glyph Toy also still stops it.
- [ ] **Persistent playback, happy path**: enable Settings →
      Playback → "Persistent playback", grant the notification prompt when
      it appears, start playback via the Glyph Toy,
      then lock/unlock the phone (and separately, background the app
      entirely) - confirm playback keeps running both times, a "qMetronome"
      notification is visible showing BPM while playing, and tapping the
      notification's "Stop" action actually stops playback and dismisses it.
- [ ] **Persistent playback, permissions declined**: repeat the
      above but decline the notification permission - confirm persistent
      mode still keeps playback running through lock/unlock and backgrounding,
      just without a visible notification.
- [ ] **Persistent playback, turned back off**: with persistent
      playback on and the notification showing, turn the setting back off -
      confirm the notification disappears promptly, and that Glyph Toy
      unlock/toy-switch now stops playback again (today's default behavior
      resumes).
- [ ] **Drastic mid-beat tempo changes (both directions)**: while playing,
      make a large, sudden manual tempo change mid-beat - both a big jump up
      (e.g. numeric-entry from 60 to 300) and a big jump down (e.g. 300 to
      60) - and confirm the very next click/flash lands on the new tempo's
      schedule in both cases, not just when speeding up. Also confirm the
      visual flash and audible click stay in sync with each other throughout
      (no early-decay-then-frozen flash, no backward phase jump) immediately
      after a drastic change.
- [ ] **Audio timing offset, lead**: in Settings → Audio timing
      offset, set a negative value (e.g. -100 ms beyond the -30 ms default)
      and confirm the click is audibly *ahead* of the visual flash by roughly
      that amount - this is genuine lookahead scheduling, not a delay trick,
      so confirm it holds up across a range of tempos (slow and fast) without
      stuttering, skipping, or doubling a click.
- [ ] **Audio timing offset, lag**: set a positive value and confirm
      the click now trails the visual flash instead, and that switching
      between a negative and a positive value while playing takes effect
      cleanly on the next beat or two, not with a stuck/duplicated click.
- [ ] **Audio offset vs. visual offset, independent**: confirm the
      two offsets (Settings → Visual timing offset vs. Audio timing offset)
      can be set to different values and both apply independently - e.g. a
      more-negative audio offset than visual offset should make the click
      lead the flash, not just both leading the true beat by the same amount.
- [ ] **Audio offset while following external MIDI clock**: with
      "Send MIDI clock" off and instead *following* an external MIDI clock
      source, set a negative audio offset and confirm the click does **not**
      lead the incoming clock (there's nothing of ours to predict there) -
      it should just play reactively, same as a 0ms offset would.
- [ ] **Real version string on a sideloaded/dev build**: check
      Settings' version footer on a build installed directly from Android
      Studio (not a tagged CI release) - confirm it shows a real
      `git describe`-derived string (e.g. `v0.0.23-4-gabc1234-dirty`) rather
      than the old hardcoded `1.0 (build 1)`.
- [ ] **Settings "Tempo & Bars" live mirror**: open Settings while
      the metronome is playing, expand "Tempo & Bars", and confirm the BPM,
      time signature and bar-queue dots shown there update live in step with
      the main screen and the Glyph Matrix - including which bar is
      highlighted as active - rather than only updating on open/close.
      Confirm editing tempo/beats-per-bar from *within* Settings also updates
      the main screen and Glyph Matrix immediately.
- [ ] **Tap tempo decoupled from play**: with the metronome stopped,
      tap the BPM number/TAP button several times - confirm the tempo number
      updates but playback does **not** start. Separately, engage HOLD's
      sticky latch (long-press or double-tap HOLD), tap out a tempo (more
      than once), and confirm that tapping while latched both commits the
      tapped tempo *and* starts playback at that tempo, using the current
      time signature.
- [ ] **Extended BPM range - re-clamp-on-disable only**: the
      below-1-BPM/above-400-BPM display switch itself is now covered by
      `BpmDragBoundaryScreenshotTest` and `SettingsJumpToUnitScreenshotTest`.
      Not covered (still needs a device): turning the toggle back off with
      tempo out of the normal range snaps it back within 1-400 BPM rather than
      getting stuck, and that the Glyph Matrix/audible click still track
      correctly at both extremes.
- [ ] **Progressive mute ramp length**: in Settings → Random mute,
      enable "Progressive start", set a short ramp (e.g. 2 bars) and a long
      one (e.g. 24 bars) on separate runs, and confirm the mute probability
      audibly reaches full strength faster with the short ramp and more
      gradually with the long one, rather than the ramp length having no
      audible effect.
- [ ] **APK size**: sanity-check the installed app's size (Settings →
      Apps → qMetronome on the device) against the previous alpha - expect a
      dramatic drop (measured ~64MB → ~29MB in the build that produced this
      round) now that `material-icons-extended`/`appcompat`/`material` are
      gone.
- [ ] **Vendored icons render correctly**: every icon that used to
      come from `material-icons-extended` is now hand-built - confirm each
      one still reads clearly at its actual on-screen size: the Settings
      section expand/collapse chevrons, the bar-queue LOOP/ONCE/MANUAL mode
      icons (repeat arrows / skip-next / tap), the play/pause icon, the +/-
      steppers everywhere (BPM, time signature, sliders), and the USB MIDI
      star/star-outline. None should look clipped, misaligned, or overly
      crude compared to the old library icons.
- [ ] **Theme/background unchanged**: launch the app fresh (cold
      start, not resumed) and confirm the splash/window background is still
      solid black with no flash of an unexpected color or system theme
      bleeding through, now that the theme no longer inherits from
      AppCompat/MaterialComponents.
- [ ] **Low-latency audio**: with "Audible click" on, run a fast
      tempo (e.g. 300+ BPM) for an extended stretch and confirm no clicks
      glitch, drop, or double-trigger - `PERFORMANCE_MODE_LOW_LATENCY` changes
      the platform's audio path and is worth specifically stress-testing.
- [ ] **Unified Settings "Tempo & Bars" control surface**: open
      Settings while playing - confirm TAP, play/stop, and HOLD now appear
      there too (not just BPM/bars), centered, and fully functional (tapping
      TAP in Settings actually taps tempo, HOLD stages/latches, play/stop
      toggles playback) - not just a read-only mirror anymore.
- [ ] **No redundant recomposition while Settings is open**: with the
      metronome playing, open Settings and confirm the main screen's own BPM/
      transport controls are no longer visibly live-updating underneath the
      translucent backdrop (only the Glyph Matrix preview's flash should still
      glow through) - closing Settings should immediately show the main
      screen's controls resume, correctly caught up to the current state.
- [ ] **Symbol-only control mode**: enable "Symbol-only controls" in
      Settings → Layout and confirm every targeted label disappears from the
      main screen (and Settings' "Tempo & Bars" mirror): TAP becomes a tap
      icon, HOLD becomes a lock icon, the BPM unit text (BPM/BPH/BPS)
      disappears, and both "• staged" texts (BPM and beats-per-bar) become a
      small red dot instead. Turn it back off and confirm every label returns
      exactly as before. With a screen reader on, confirm the icon-only
      elements still announce something meaningful (not silent).
- [ ] **Visualizers after buffer-reuse change**: cycle through every
      visualizer (swipe left/right on the preview) while playing, including
      switching mid-decay and stopping/restarting repeatedly, and confirm none
      of them show ghosting, stale pixels, or a frozen/corrupted frame - the
      classic symptom a buffer-reuse bug would produce. Also confirm a
      multi-bar queue's ambient background (`QueueOverlay`) still renders
      correctly layered under the active visualizer.
- [ ] **Audio timing at 300+ BPM (the actual reported bug, now against
      the rewritten sample-clocked path)**: run at 300 BPM and faster (up to
      `MAX_BPM`) with the audible click on and the default audio offset, and
      confirm click placement feels steady and even, with error well under
      the originally-requested 1/300 tolerance - not the audible breakdown
      originally reported, and tighter than the earlier busy-spin fix alone
      achieved. This is the deciding proof for the whole rewrite: a JVM/
      Robolectric test can verify the *decision* logic (which beat, which
      sound, resolved once) but its `AudioTrack` shadow doesn't model real
      HAL/buffer timing, so it cannot itself confirm sample-accurate
      placement - only a real device can.
- [ ] **Streaming engine reliability over a long session**: run the
      audible click continuously for several minutes, changing tempo and
      switching click sounds/waveforms mid-playback several times, and
      confirm no glitches, dropouts, or a click that goes silent/stuck - the
      continuously-running `MODE_STREAM` `AudioTrack` (unlike the old
      per-beat retrigger) never stops between beats, so this is the scenario
      most likely to expose a writer-thread stall or an unbounded
      buffer/latency drift the shorter existing tests wouldn't catch.
- [ ] **Graceful fallback to discrete retrigger playback**: this can't
      be forced from the UI, but watch logcat for `StreamingClickEngine`
      warnings (`MODE_STREAM AudioTrack construction failed`, `AudioTrack.play()
      failed`, or `failed to warm up in time`) on whatever device is used for
      the rest of this checklist - confirm that if any of these fire, the
      click still plays audibly (via the `ClickPlayer` fallback) rather than
      going silent. Absence of these warnings is itself useful signal that
      the primary path is the one actually being exercised throughout every
      other audio item on this list.
- [ ] **Negative audio offset genuinely leads, not just "close"**: set a
      clearly audible negative offset (e.g. -100ms) at a fast tempo (300+
      BPM) and confirm the click leads the visual flash by the *full*
      configured amount consistently, not by a visibly smaller amount that
      would suggest the writer's own buffer-ahead time is eating into the
      requested lead (see `StreamingClickEngine.leadMarginNanos` - the
      follow-up fix that specifically targets this). If the lead feels
      shy of what's configured, that's the signal this margin needs
      revisiting for whatever device this is tested on.
- [ ] **Extended range reaches well below 6 BPH**: with "Extended
      range (BPH/BPS)" on, drag or press-and-hold the tempo all the way down
      and confirm it keeps going well past the old 6 BPH floor (down toward
      0.1 BPH) rather than stopping there.
- [ ] **BPH/BPS hold and drag feel logarithmic**: with extended range
      on, press-and-hold the +/- steppers (and separately, drag) while deep in
      BPH or BPS territory, and confirm each step feels like a *consistent
      proportional* change (similar to how it feels near 120 BPM) rather than
      either imperceptibly small (near 0.1 BPH) or a jarring single leap (near
      200 BPS).
- [ ] **BPM drag direction, above and below 1 BPM - feel only**: the
      directional-correctness question this item was originally tracking (the
      manual bug report that started this whole investigation) is now
      resolved by an actual regression test driving a real gesture -
      `BpmDragBoundaryScreenshotTest` drags across the BPM=1 boundary in both
      directions and asserts the unit/value move the expected way each time,
      not just the underlying math. What's left, real-device-only: confirm
      the responsiveness cliff right at the boundary feels less jarring than
      before (a step change is still expected, just not "stopped responding").
- [ ] **BPS ceiling at 200 BPS (12000 BPM)**: with extended range on,
      push the tempo to the new maximum (via the Settings switcher, direct
      entry, or drag/hold) and confirm the click still fires steadily at that
      rate without the engine falling behind/stuttering - the ceiling is an
      estimate, not a measured limit, so this is the test that tells us
      whether it's too aggressive (or overly conservative) for a given device.
- [ ] **Long custom click duration at a fast tempo**: in Settings →
      Click, set a sound's duration close to or beyond the beat interval at a
      fast tempo (e.g. 150ms+ duration at 300+ BPM, where the interval is
      200ms or less), and confirm no audible glitch/stutter/clipping. The
      primary path (`StreamingClickEngine`) *mixes additively* into the
      continuous stream rather than retriggering, so an overlapping decay
      tail should sound like genuine layering (two hits overlapping), not a
      hard cut or silence - listen specifically for audible clipping/
      distortion where two waveforms sum past 16-bit range. If the
      `ClickPlayer` fallback is active instead (see the graceful-fallback
      item above), its per-sound `AudioTrack` pool exists so a retrigger
      never has to interrupt its own still-playing predecessor - same
      scenario, different mechanism, same "no audible glitch" bar.
- [ ] **No CPU spike from the audio lookahead loop**: with the click
      on and a fast tempo, watch device temperature/battery drain (or a
      profiler if available) over a few minutes of continuous playback and
      confirm nothing suggests a thread pegged at 100% CPU - the busy-spin
      bug's other symptom besides audible jitter.
- [ ] **First-beat lag/catch-up, fixed by keeping the streaming click engine warm**:
      reported as "substantial lag in the first beat followed by what seems like a
      catchup, especially noticeable when trying to line up with an existing tempo."
      Root cause: `StreamingClickEngine` was torn down and rebuilt on every single
      play/stop toggle, re-paying `AudioTrack.getTimestamp()`'s warm-up wait (and, on
      real hardware, real HAL/buffer settling time Robolectric can't model) every time,
      not just once per app session - most commonly triggered by the Glyph Toy's own
      lock/unlock-stops-playback behavior (persistent mode off) mid-practice-session, not
      just a cold app launch. With the click on at a moderate tempo, toggle play/stop (or
      lock/unlock the phone via the Glyph Toy) several times in a row and confirm the
      first click of each *subsequent* session lands as promptly as later beats, not with
      the previously-reported lag/catch-up. Compare specifically against the very first
      play after a fresh install/launch, which is still expected to pay a one-time
      warm-up cost - only *repeated* sessions should now feel instant.
- [ ] **No stale click after pressing stop**: press stop immediately after a
      beat's predictive schedule would have just landed (timing is inexact - repeat
      several times to catch it) and confirm no click sounds after the press. The
      streaming engine's `AudioTrack`/writer now keep running (mixing silence) between
      sessions instead of being torn down, so this specifically guards against a
      schedule that was already pending at the moment of stop still audibly firing.
- [ ] **Long idle-then-resume session**: leave the app open (or backgrounded,
      persistent mode off) for several minutes without playing, then press play and
      confirm the first beat still lands promptly - guards against the writer having
      silently died while idle with nothing to catch it (the one scenario that still
      forces a real rebuild - see `StreamingClickEngine.start()`'s liveness check).
- [ ] **First-beat count-in (Gap B follow-up) - target met**: reported that the
      warm-keep fix above wasn't sufficient on its own - beat 0 structurally has no
      lead-scheduling window the way every later beat does, traced and confirmed in
      `docs/timing-accuracy-benchmark.md`. Fixed with a small, user-tunable, bounded pause
      (Settings → Audio timing offset → "First beat count-in," default 100ms cap) that
      gives beat 0's audio the same genuine lead every other beat gets, at the cost of a
      brief delay before the very first press's flash/click. Two follow-up hypotheses for
      the initial ~31-36ms residual (routing beat 0 through the same polling loop
      steady-state beats use; keeping that loop's own coroutine warm across sessions) were
      tried and measured the same day - one a no-op, one a measured regression, reverted.
      A round of research into how other systems solve this (Web Audio's lookahead
      scheduler, Android's AAudio/Oboe guidance, professional metronome apps - full
      citations in `docs/timing-accuracy-benchmark.md`) led to the actual fix: a
      self-calibrating lead margin (`LeadMarginCalibrator`) surfaced, via a temporary
      diagnostic, that `AudioTrack.getMinBufferSize()` was sizing this engine's buffer at
      ~120ms on the test device - two orders of magnitude larger than a real low-latency
      burst, and large enough to silently route it off AudioFlinger's fast mixer path
      despite `PERFORMANCE_MODE_LOW_LATENCY` being set. Sizing the buffer from
      `AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER` instead (`StreamingClickEngine.
      configureFromDevice`) dropped steady-state placement error ~3.6x (47ms → 13ms) and
      beat 0's excess to **~2ms** (Nothing A024, SDK 36, 2026-07-09) - inside the doc's
      ≤10ms target, close to its ≤5ms stretch goal. Remaining manual check: confirm the
      count-in's pause is barely perceptible at the default cap, and that cap=0 still
      restores the exact old instant-but-unled behavior for comparison.
- [ ] **Audio/visual offset defaults changed to 0ms - intentional, documented**:
      `DEFAULT_VISUAL_OFFSET_MS` (was `-50f`) and `DEFAULT_AUDIO_OFFSET_MS` (was `-30f`) are
      now true zero, not a hand-guessed per-device pre-roll that was never actually
      calibrated against a given unit's real display/audio latency - see both constants'
      own kdoc in `MetronomeSettings.kt` for the reasoning, still fully adjustable via
      Settings. This exposed a real, previously-latent bug rather than being a simple
      value swap: `MetronomeEngine.startAudioScheduling`'s predictive lookahead loop, and
      `beatZeroCountInNanos`, both used to gate on the offset being *strictly negative*,
      conflating "the user wants perceptual pre-roll" with "the streaming engine
      structurally needs some lead time to place any click precisely" - true regardless of
      the offset's sign. Went unnoticed while the shipped default was negative (always
      satisfying the old check); would have silently disabled lead-scheduling for *every*
      beat, not just beat 0, the moment the default became exactly `0`. Fixed alongside the
      default change (`< 0f` → `<= 0f` in the scheduling gate, `>= 0f` → `> 0f` in
      `beatZeroCountInNanos`) - positive (deliberate-lag) offsets are unaffected. Manual
      check: confirm a fresh install (offset=0, default count-in cap) still lands the first
      beat and steady-state clicks with the same precision as the ~2ms/~13ms measured above
      - this should be identical, since 0 now takes the same code path negative offsets do.
- [ ] **Beat accent marking**: long-press the beats-per-bar number, confirm beat 1 shows as a
      fixed non-interactive "Bar" chip and every other beat cycles NONE → Accent → Strong Accent →
      Custom → NONE on tap, and that Settings → Click's now-five tabs (Bar/Beat/Accent/Strong
      Accent/Custom) each sound audibly distinct once marked and tuned.
- [ ] **MIDI Actions, real hardware**: per `docs/usb-midi-test-plan.md` section 7 - Note and CC
      messages per beat type, velocity-0 flooring, firing independent of Click/mute, and no
      interference with simultaneous outgoing clock. Never run against anything but a fake
      `MidiReceiver` in tests.
- [ ] **Phrase-management strip, on-device feel**: with a single phrase (default), confirm the only
      new chrome versus before this feature is one small icon at the end of the bar-queue row - tap
      it and confirm the full phrase-management strip (reset/remove/dots/add/mode) appears below
      without shifting the BPM/transport rows above it. Add a few phrases with different bar/tempo
      content, confirm tap-to-jump always lands on the target phrase's first bar (never "where you
      left off"), long-press removes a phrase, and removing back down to one phrase makes the whole
      strip disappear again - not just go inert the way the bar queue's own controls do with a
      single bar.
- [ ] **Phrase Once-mode cascade, on-device**: build two phrases, set the first phrase's own
      bar-queue mode to Once and the phrase-level mode to Loop, press play, and confirm playback
      actually hands off from the first phrase to the second the moment the first phrase's bars run
      out - this is real-timing engine behavior (unit-tested via `Thread.sleep`-based Robolectric
      tests, not yet watched/heard on a real device).
- [ ] **Hold-gated destructive controls**: with HOLD off, confirm the bar-queue and phrase-strip
      reset/remove icons are absent (dots/add/mode-cycle stay visible); press-and-hold or latch
      HOLD and confirm both icons appear at both levels, then disappear again once HOLD releases.
- [ ] **Bigger time signature, on-screen fit**: confirm the enlarged beats-per-bar/note-value
      numbers and steppers still fit comfortably next to the BPM display at both portrait and
      compact-landscape layouts, on the smallest screen available to test with.
- [ ] **Unit symbols toggle**: with the Settings → Layout "Unit symbols" switch on (default),
      confirm the small bpm/beat-type/bar/phrase marks appear next to their respective
      controls (main screen and the beats-per-bar accent-marking dialog); toggle off and confirm
      every mark disappears with no layout shift. Beats-per-bar itself has no mark - three dots at
      this size read as a stray dash, not "three dots" (removed for that reason).
- [ ] **Beat Overrides across phrases/bars, real hardware**: per `docs/usb-midi-test-plan.md`
      section 7.1 - browse to a specific phrase/bar via the dot pickers, step to a beat within it,
      assign it a Note/CC override distinct from its type's own default, confirm playback sends the
      override (not the type default) for that one beat and the type default for every other beat
      of the same type. With a second bar/phrase queued, confirm an override set on a *non-active*
      one stays silent until playback actually reaches it.
- [ ] **Main screen Trigger action (TAP, once latched), real hardware**: per
      `docs/usb-midi-test-plan.md` section 7.3 - with MIDI Actions on, latch HOLD and confirm TAP
      switches to the lightning-bolt Trigger icon, fires whatever's configured for the engine's
      current beat position both while stopped and while playing without dropping the latch, and
      reverts to tap-tempo once the latch ends or MIDI Actions is turned off.
- [ ] **Phrase dots as mini bar-stacks, on-screen**: with a phrase containing several bars of
      different durations, confirm each phrase dot renders as a small vertical stack of
      bar-segments (not one uniform block), each segment's width roughly tracking that bar's real
      duration (beat count ÷ tempo) relative to *every* bar in *every* queued phrase (not just its
      own phrase's bars - a single-bar phrase should still read as visibly different widths from
      another single-bar phrase with a different duration) - and that the phrase strip's own layout
      doesn't shift as bars are added/removed within a phrase.
- [ ] **Phrase dots show their own beats and which bar is playing, on-screen**: with a multi-bar
      phrase active during playback, confirm each bar-segment inside its dot shows its own beats
      (reading left to right, matching the bar queue's own rectangles above it) rather than a flat
      block, and that exactly the bar actually playing reads brighter with its current beat
      flashing - while every other bar (in the active phrase or any other) stays dim. Switch to a
      different phrase mid-playback and confirm the bright/flashing bar moves to the newly-active
      phrase's own dot, not the one just left. With playback stopped, confirm beats are still
      faintly visible as separate segments (not one solid block) even on a dim, non-playing bar.
- [ ] **Radial phrase indicator, real Glyph hardware**: with more than one phrase queued, confirm
      a small dot per phrase appears around the physical Glyph Matrix's outer rim (and its
      on-screen preview mirror), the active phrase's dot reading brighter than the others, and
      that it's independently toggleable from the bar-queue background via Settings → Visualizer.
      Check legibility specifically at higher phrase counts (6-8+) where dots may start crowding -
      this is the practical ceiling the feature shipped acknowledging, not something engineered
      around for a first pass.
- [ ] **Phrase Actions, real hardware**: per `docs/usb-midi-test-plan.md` section 7.2 - pick a
      specific phrase via its dot, assign it a Note/CC action, and confirm it fires exactly once each time you
      jump to that phrase (tapping its dot, and via the automatic Once-mode cascade), including
      re-entering the already-active phrase directly.
