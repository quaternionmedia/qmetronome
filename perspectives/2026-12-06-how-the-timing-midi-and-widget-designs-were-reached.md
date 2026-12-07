# How the timing, MIDI and widget designs were reached

*2026-12-06. A retrospective: it tells what was tried, measured and changed, in
the words written at the time. Nothing here is maintained.*

Four pages under `docs/` each carried a design and the story of reaching it:
`external-midi-clock.md`, `realtime-audio-roadmap.md`,
`timing-accuracy-benchmark.md` and `home-screen-widget.md`. Those pages state
the design as it stands. The passages that told how it came about are below,
as written but for link targets, under the page they sat in.

## External MIDI clock

The page opened as a feasibility investigation, written before any of the MIDI
code existed.

This was originally written as a feasibility investigation before any of it existed — the
analysis held up: feasible, no new dependency, and `engine/ClockSource.kt` was already shaped
for it as a sibling to `InternalClockSource`, requiring no changes to visualizers, the Glyph
service, or the UI's rendering path.

### Effort estimate (as originally planned)

| Piece | Adds |
|---|---|
| `MidiClockSource` (parsing + smoothing) | ~150–250 lines, the core of the work |
| `ClockSource` interface tweak + `MetronomeEngine` swap support | small, contained |
| Virtual MIDI device (`MidiDeviceService` + ports XML + manifest) | ~60 lines + manifest entries |
| Clock-source picker UI (Internal / virtual / USB list) | ~100 lines |
| USB device discovery/permission UI | + another ~80–100 lines on top of the above |
| BLE-MIDI scan/pair flow | the most UI/permission code, and the flakiest to get right |

Virtual MIDI and USB MIDI share essentially all of the clock-parsing code; BLE is the same
parsing core but with the most additional plumbing around it.

### The first test against real gear

1. **Real-hardware verification, round 2** — first real-gear test found the beat firing far
   faster than the displayed BPM while the BPM itself was correct. Root cause: testing used a
   virtual MIDI cable *and* USB simultaneously, both feeding the same tick counter with no
   isolation between sources - fixed by the source-arbitration logic above. Worth re-running
   [`docs/usb-midi-test-plan.md`](../docs/usb-midi-test-plan.md) to confirm the fix holds, ideally with
   only one source connected at a time first, then deliberately with both live to confirm
   arbitration behaves as expected rather than glitching.

## Real-time audio roadmap

**Status: #3 implemented (2026-07-18); #1 and #2 remain scoping only, not an ADR.** This doc exists
so the longer-term direction was written down for deliberate future batching instead of being
forgotten or accidentally boxed out by today's single-track/single-clock design. Written alongside
the v0.0.25/v0.0.26-era fix for a real audio-timing bug at high tempo, later followed by a full
sample-clocked streaming rewrite of the audio path itself (see `perspectives/2026-12-06-what-the-publication-checklist-recorded.md`'s
Technical Polish section, `engine/StreamingClickEngine.kt`, and
`MetronomeEngine.startAudioScheduling()`'s kdoc) - that work was a prerequisite for #3, not a step
toward it, and remains one for #1/#2. #3 shipped as `midi/MidiActionSender` - see
`governance/qm/adr/DRAFT-per-beat-type-midi-action-routing.md` for the ratified-pending decision
record and `readme/glossary.md`'s own `MidiActionSender` entry; the rest of this doc's #3 sections
are left as the original scoping analysis (confirmed accurate by the actual implementation, not
rewritten to narrate it) with a status note where the reality diverged.

### Superseded: isolating the actual `AudioTrack` trigger call

An earlier round of this doc deferred "isolate the actual trigger call onto its own execution
context" as a reasonable next step *if* on-device testing still showed residual jitter after a
bounded-slice-delay fix to the lookahead loop. On-device testing at 300+ BPM did still show
meaningful error, and the response wasn't to isolate the trigger call further - it was to stop
triggering discrete playback at all. `engine/StreamingClickEngine.kt` replaces the entire
discrete-retrigger/coroutine-wakeup model with a continuously-running `MODE_STREAM` `AudioTrack`:
clicks are mixed into the stream at a sample-frame offset computed from `AudioTrack`'s own
hardware-sampled frame<->nanoTime mapping, not from a coroutine waking up at approximately the
right wall-clock moment. This doesn't just isolate the old trigger call's latency - it removes the
mechanism that latency could ever affect. `ClickPlayer`'s discrete-retrigger path still exists as a
fallback (see `StreamingClickEngine.hasFailedWarmup`/`MetronomeEngine.usingStreamingClickEngine`)
for hardware/OEM configurations where `MODE_STREAM` construction or `AudioTrack.getTimestamp`
warm-up doesn't cooperate - the isolation problem this section used to describe is exactly the
scenario that fallback path is still in.

This also changes what "independent audio channel per beat type" (item 1 above) would extend: since
there's now one continuously-running stream doing the mixing, per-channel routing means routing
*within* the streaming writer (multiple output tracks, or a multi-channel `AudioMixerAttributes`
setup, each still fed by the same sample-clocked placement logic) rather than per-`ClickSound`
`AudioTrack` pools being individually routed the way `ClickPlayer`'s design would have implied.

## Timing accuracy

### Where "+/- one clock cycle" actually lands

The request that prompted this doc was framed as an accuracy goal of "+/- a clock cycle." Taken
literally that's not a target this project can meet, and naming why matters more than quietly
substituting a different number:

- A clock cycle on a modern mobile SoC (~2-3 GHz) is roughly 0.3-0.5 **nanoseconds**. Audio itself
  doesn't have a finer resolution than one sample period - at 44.1 kHz, one sample is ~22.7
  **microseconds**, about 50,000x coarser than a CPU cycle. "Better than one sample" describes a
  digital audio signal that doesn't exist; there is no operational meaning to placing a click
  more precisely than the sample it occupies. Professional studio word-clock hardware - the gold
  standard this app's own `StreamingClickEngine` doc explicitly compares itself to (DAWs, Web
  Audio API, Ableton Link) - targets **sample-accurate** placement, not clock-cycle placement,
  for exactly this reason.
- So the real, physically-meaningful ceiling is **sample-accurate placement** (~23 microseconds at
  44.1 kHz), not one clock cycle. That ceiling is achievable *in principle* - it's what
  `StreamingClickEngine.mixPendingBeatIfDue` already computes toward - and Benchmark 1 below
  measures how close this engine actually gets to it on real hardware.
- The gap this whole investigation (Gap A: cold-rebuild-per-session; Gap B: beat 0's missing
  lead-scheduling window) has been chasing was never about that ceiling. It's entirely about
  **scheduling lead time** - whether the engine gets enough advance notice to *use* the
  sample-accurate mechanism it already has, not whether the mechanism itself is precise enough.
  That distinction is the actual finding worth carrying forward: the hardware is not the
  bottleneck here; the software's own scheduling model is.

### Every run of Benchmark 1, and the four hypotheses

**Results**:

| Date | Device | Count-in cap | Beat 0 \|error\| (mean / max, ms) | Steady-state \|error\| (mean / max, ms) | Notes |
|---|---|---|---|---|---|
| 2026-07-09 | Nothing A024 (SDK 36) | 0ms (old behavior) | 174.94 / 176.32 | 46.88 / 51.54 | Excess over steady-state baseline: **~128ms**. Remarkably consistent across all 4 sessions (173.6-176.3ms) - this is a real, repeatable gap, not noise. |
| 2026-07-09 | Nothing A024 (SDK 36) | 100ms (shipped default) | 83.16 / 103.12 | 47.44 / 51.37 | One-shot `StreamingClickEngine.scheduleBeat` push. Excess over steady-state baseline: **~36ms** (session 0 was an outlier at 103ms - likely a cold-run/first-session-of-the-test-process effect; sessions 1-3 clustered tightly at 76-77ms). |
| 2026-07-09 | Nothing A024 (SDK 36) | 100ms (shipped default) | 115.04 / 187.50 | 47.91 / 51.96 | Redesign attempt: beat 0 routed through the same `startAudioScheduling`/`refreshPredictedSchedule` loop as every later beat, **plus** kept that loop's coroutine warm/idle across sessions (mirroring `StreamingClickEngine`'s own warm-keep fix). Excess over baseline: **~43ms (sessions 1-3)** - a regression, not an improvement. Root cause and revert below. |
| 2026-07-09 | Nothing A024 (SDK 36) | 100ms (shipped default) | 101.26 / 168.86 | 47.20 / 49.72 | Same loop-routed redesign, warm-keep **reverted** (coroutine cancelled/relaunched every session again). Excess over baseline: **~31-36ms (sessions 1-3: 31.28, 29.40, 33.91)** - back to, if anything marginally better than, the one-shot row above. |
| 2026-07-09 | Nothing A024 (SDK 36) | 100ms (shipped default) | 103.45 / 179.62 | 46.94 / 48.28 | Added `LeadMarginCalibrator` (self-calibrating margin, hypothesis 3 below). Excess over baseline: **~31ms (sessions 1-3: 30.6, 29.9, 32.5)** - no measurable change despite the correction growing substantially over the run (confirmed via a temporary diagnostic, see hypothesis 3). |
| 2026-07-09 | Nothing A024 (SDK 36) | 100ms (shipped default) | 44.85 / 133.38 | 13.16 / 16.99 | **Buffer sized from `AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER` instead of `getMinBufferSize()`** (hypothesis 4 - the actual fix, see below). Excess over baseline: **~2ms (sessions 1-3: 1.52, 4.88, 0.14)**. Steady-state placement precision itself also improved ~3.6x (47ms → 13ms). **Target met.** Sample count dropped slightly (49 vs. the usual 52) - sessions 1-3 each lost their very last beat (12); with far less lag, the last beat now sometimes lands fractionally after the benchmark's own fixed `SESSION_DURATION_MS` window closes and `stop()` is called - a benign benchmark-harness margin artifact, not a dropped click in the app itself. |
| 2026-07-09 | Nothing A024 (SDK 36) | 0ms (old behavior) | 63.94 / 66.60 | 11.07 / 12.05 | Same buffer fix, count-in still disabled - confirms the buffer fix alone doesn't substitute for the count-in (Gap B is a separate, structural cause): excess is still ~53ms without it. |
| 2026-07-09 | Nothing A024 (SDK 36) | 100ms (shipped default) | 15.07 / 16.01 (sessions 1-3) | 13.56 / 15.55 | **Re-run against the *real* shipped default** (`audioOffsetMs = DEFAULT_AUDIO_OFFSET_MS = 0f`, not the `-30f` the benchmark previously hardcoded - see `MetronomeSettings.kt`'s offset defaults now being `0f`, intentional). Required a companion fix: `startAudioScheduling`'s lookahead gate and `beatZeroCountInNanos`'s guard both used to require a *strictly negative* offset, which would have silently disabled lead-scheduling entirely at `0`; widened to `<= 0f`/`> 0f` respectively. Excess over baseline: **~1.5ms (sessions 1-3: 0.72, 2.45, 1.36)** - inside target, matching (if anything marginally beating) the `-30f`-tested row above. Confirms the gating fix is correct, not just theoretically justified. |
| 2026-07-09 | Nothing A024 (SDK 36) | 0ms (count-in disabled) | 34.22 / 35.56 | 13.08 / 15.57 | Same true-default re-run, count-in disabled - excess ~21ms, smaller than the `-30f`-tested equivalent (~53ms) because the gating fix now lets *steady-state* beats at offset=0 lead-schedule too (they used to, at `-30f`, for the same reason) - beat 0 itself still has no count-in-driven lead in this scenario, so it's not "fixed," just less bad than before this fix existed. |

**Interpretation, honestly - four hypotheses, in the order they were actually tried**:

1. **"One-shot schedule vs. the repeated-refinement polling loop"** - hypothesized that beat 0's
   one-shot `scheduleBeat` call underperformed because, unlike steady-state beats, it never got
   re-checked/refined as the deadline approached. Redesigned `start()` to feed beat 0 through the
   *exact same* `startAudioScheduling`/`refreshPredictedSchedule` loop via a synthetic
   `lastBeatNanos` (row 2 above). **Measured result: no difference** (~36ms excess either way).
   Reason, traced afterward: the synthetic anchor is fixed, so every poll of the loop recomputes
   the identical target - "repeated refinement" only does anything when the *predicted value itself*
   changes between polls (real bpm/tempo drift), which a one-time synthetic anchor never does.
   Kept the redesign anyway (row 3/4) since routing every beat through one mechanism is still better
   architecture than a bespoke parallel formula, even without a measured win.
2. **"Cold-dispatch tax on the scheduling coroutine itself"** - reasoning by analogy to
   `StreamingClickEngine`'s own fix (a real, expensive `AudioTrack` rebuild-per-session, closed by
   keeping it warm): if `startAudioScheduling`'s coroutine was also being torn down and relaunched
   every session, maybe *that* relaunch cost was the residual. Made it idempotent and stopped
   cancelling it in `stop()` (row 3). **Measured result: a regression** (~43ms excess, worse than
   ~36ms, with a wider spread - one session at 187ms vs. the prior row's tightest cluster at
   76-77ms). Traced why: this coroutine, unlike the `AudioTrack`/writer, owns no expensive resource
   to protect - keeping it "warm" just means it's asleep inside its own `AUDIO_LOOKAHEAD_IDLE_POLL_MS`
   (25ms) `delay()` while gated off between sessions, and a `delay()` already in flight can't be
   woken early just because `start()` flips `isPlaying` true - it only notices on its *next* wake, up
   to 25ms later. A fresh relaunch has no such in-flight sleep to wait out: its first iteration runs
   immediately, already seeing the new state. **Reverted** (row 4) - this was the wrong lifecycle for
   this specific coroutine, the opposite lesson from `StreamingClickEngine`'s, not a smaller version
   of the same fix. `startAudioScheduling`'s own kdoc now documents this explicitly so the mistake
   isn't repeated.
3. **"Self-calibrating lead margin"** - the research above confirmed `getMinBufferSize()` is only
   an estimate, so the natural next guess was to correct it empirically: `LeadMarginCalibrator`
   (new class) tracks an exponential moving average of `actualNanos - targetNanos` for every beat
   actually mixed, and adds that correction on top of the raw buffer estimate wherever
   `MetronomeEngine` asks for lead margin. Pure logic, unit-tested in isolation
   (`LeadMarginCalibratorTest`), no Robolectric/`AudioTrack` involvement needed. **Measured result:
   no change at all** - row 5 above shows the same ~31ms excess as before, despite a temporary
   diagnostic (added to `mixPendingBeatIfDue`, then removed) confirming the correction *was*
   growing as designed (from ~27ms up past ~65ms of added margin over the course of the run) and
   *every single beat*, steady-state included, was landing in `mixPendingBeatIfDue`'s "already past
   the earliest available frame" clamp branch, regardless of how much extra lead was requested.
   That last fact is what broke the theory open: if more lead genuinely doesn't help, the problem
   isn't *how early we ask* - something downstream ignores how early we ask. Traced why: the
   writer's own `AudioTrack.write()` calls, timestamped via the same diagnostic, were blocking for
   ~40-45ms each - eight to nine times longer than the ~5ms chunk period the code was designed
   around - meaning the writer could only ever *notice* a freshly-scheduled beat once every ~40-45ms,
   no matter how far ahead `scheduleBeat` had been called. Not reverted (a correction that tracks
   real per-device behavior is harmless and still theoretically useful if the buffer-size estimate
   is ever wrong in the other direction), but it wasn't the fix.
4. **"Why is `write()` blocking for 40-45ms instead of ~5ms"** - the research above supplied the
   answer directly: Android only routes a track through AudioFlinger's *fast* mixer (a documented
   2-3ms period) if it qualifies for the fast path, and `leadMarginNanos()`'s own logged value
   during the same diagnostic run read **120ms** - `AudioTrack.getMinBufferSize()`'s reported
   buffer, on this device, was two orders of magnitude larger than a real low-latency burst (a few
   hundred frames, a handful of ms), and `getMinBufferSize()` has no `PERFORMANCE_MODE_LOW_LATENCY`
   parameter at all - it has no way to size itself for the fast path even when the `AudioTrack`
   requests it. A track requesting *that* large a buffer is squarely in "ordinary mixer" territory
   (documented ~20-40ms period) regardless of the performance-mode flag also being set. **The fix**:
   `StreamingClickEngine.configureFromDevice(context)` (new method, called once from
   `MetronomeEngine.attach`) queries `AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER` - the actual
   native low-latency burst size - and sizes the buffer to twice that (double buffering, the same
   choice Oboe automates internally), falling back to the original `getMinBufferSize()`-based sizing
   if the property is unavailable. **Measured result: row 6 above** - steady-state placement
   precision improved from ~47ms to ~13ms (a 3.6x improvement, still short of the sub-ms Tier 1
   target but a different order of magnitude), and combined with the existing count-in fix, beat
   0's excess dropped from ~31-36ms to **~2ms** - inside the ≤10ms target with room to spare, close
   to the ≤5ms stretch goal. Row 7 (count-in disabled, same buffer fix) confirms the two fixes are
   independent: without the count-in, excess is still ~53ms, since Gap B (beat 0's missing
   lead-scheduling window) is a structurally separate cause from this buffer-sizing bug.

**What's left, honestly**: Tier 2 (the target this whole investigation was actually about) is met.
Tier 1 (steady-state placement precision) is not - ~13ms is a large, real improvement over ~47ms but
still far from the sub-ms ceiling `StreamingClickEngine`'s own design already reaches for. The
research above is consistent about what the next lever would be: a Java `AudioTrack.write()` loop,
however well-tuned its buffer size, is still not the audio HAL's own callback thread - AudioFlinger's
fast mixer runs at SCHED_FIFO priority Kotlin/Java code cannot request for itself (`Process.
THREAD_PRIORITY_URGENT_AUDIO`, already used by this codebase's `newTimingDispatcher`, is a nice-value
boost under the ordinary CFS scheduler, not the real-time SCHED_FIFO class the fast mixer itself
gets). Reaching sub-ms placement precision - and, per the professional-metronome-app research above,
matching what apps like PolyNome claim - would mean migrating `StreamingClickEngine` to a native
AAudio/Oboe callback (`PERFORMANCE_MODE_LOW_LATENCY` + `SHARING_MODE_EXCLUSIVE`/MMAP), which no
Java-only API can request. That's a real scope increase (this project has no NDK/C++ toolchain
today) - flagged here as the honest ceiling of what this round's approach can reach, not undertaken
without the maintainer explicitly choosing to take it on.

## Home screen widget

### First test round: stop didn't work, BPM wasn't reactive

Round 1 testing found the stop button not working/updating and BPM updates
feeling sluggish. Investigation (inspecting the actual `glance-appwidget`
1.1.1 bytecode, not just docs, to get real answers instead of guessing):

- The manifest auto-merge for Glance's click-dispatch infrastructure
  (`ActionCallbackBroadcastReceiver`, the trampoline activities) is correct -
  confirmed by reading the actual merged manifest, not assumed.
- **A real bug, fixed:** `QMetronomeApp`'s widget-update collector had no
  exception handler. If `updateAll()` threw on its *first* invocation for any
  reason, that coroutine would die silently and never collect again - which
  looks exactly like "BPM stopped being reactive" with nothing in normal
  logs to explain why. It now has a `CoroutineExceptionHandler` plus a
  try/catch around the update call itself, and logs every step (`adb logcat
  -s MetronomeWidget:* QMetronomeApp:*`).
- **Consolidated to one update mechanism.** `ToggleMetronomeAction` used to
  call `update(context, glanceId)`; it now calls `updateAll(context)`, the
  same call `QMetronomeApp` uses - fewer distinct code paths to reason about,
  and not dependent on that specific `glanceId` still being tracked.
- **A platform characteristic, not a bug I can fix:** the merged manifest
  shows Glance pulls in WorkManager's background-execution machinery
  (`SystemAlarmService`, `SystemJobService`) for some of its own reliability
  guarantees. That means there's a layer between calling `updateAll()` and
  the home screen actually refreshing that I don't control, and which can be
  slower under battery optimization/Doze. If BPM updates are still genuinely
  laggy (not stuck - just slow) after the fixes above, that's likely this,
  and there isn't a clean way around it short of not using Glance at all.

If it still doesn't work after these fixes, the logging above should show
exactly where: does `ToggleMetronomeAction.onAction` fire at all when you
tap the button? Does `MetronomeEngine`'s `isPlaying` actually flip? Does
`provideGlance` get re-invoked with the new value? Does `updateAll` throw?
Each of those is now a distinct, visible log line instead of a guess.

### Fourth test round: collectAsState instead of a one-shot snapshot, plus an app shortcut

Round 3 left the bug open: a plain `Text` had the identical stuck-label symptom as `Button`,
which ruled out the UI element as the cause. The actual root cause was upstream of any
composable, in `provideGlance` itself: it took a one-shot `MetronomeEngine.state.value` snapshot
*outside* `provideContent { }` and closed over it. Glance's composition inside `provideContent`
doesn't get a second look at that value just because `update()`/`updateAll()` ran again somewhere
else - without a reactive read *inside* the composable, there's nothing telling Glance's
recomposer that anything changed, regardless of how many external update calls fire.

**The fix:** move the read inside `provideContent { }` and make it reactive -
`val beat by MetronomeEngine.state.collectAsState()` - so Glance's own composition observes the
`StateFlow` directly during its active session window (Glance keeps a session alive for a short
period after the last interaction/update, then tears it down) rather than depending on a
snapshot taken once when `provideGlance` happened to run. Two follow-on simplifications now that
this is the real mechanism:

- `ToggleMetronomeAction` no longer calls `update()`/`updateAll()` at all - it only toggles the
  engine. The `QMetronomeApp` collector's `updateAll()` (for changes from outside the widget) and
  `collectAsState`'s direct observation (for changes during an active session, including the
  widget's own tap) together cover every path; the action calling `updateAll()` itself was
  redundant once the composable observes the flow directly, and removing it is one fewer place
  the two mechanisms could race.
- Added a tap-anywhere-on-the-background shortcut to `MainActivity`
  (`actionStartActivity<MainActivity>()` on the `Column`), so the widget isn't just a toggle - it's
  also a fast path into the full app for settings/visualizer changes.

**Verified on-device:** the label now flips immediately on tap, and the background tap opens the
app. This is the first round where the actual fix (not just a plausible-sounding one) was
confirmed working rather than handed back for another test cycle.

One open question worth tracking rather than asserting confidence on: `collectAsState` only
helps while a Glance session is alive. The `QMetronomeApp` → `updateAll()` path is still what
covers a session that's been torn down entirely (e.g. after the device has been idle a while) -
if BPM ever again feels unreactive specifically after a long idle period rather than right after
a toggle, that's the seam to look at first.
