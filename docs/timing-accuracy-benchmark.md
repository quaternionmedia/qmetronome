# Timing accuracy: targets, metrics, and benchmarks

How accurately the engine places a click, as a measured number on real
hardware: the targets, the benchmark that reads them, and its results at the
shipped configuration.
[`realtime-audio-roadmap.md`](realtime-audio-roadmap.md) holds what would
close the open target, and
[`publication_checklist.md`](publication_checklist.md) the on-device checks
still open.
[`../perspectives/2026-12-06-how-the-timing-midi-and-widget-designs-were-reached.md`](../perspectives/2026-12-06-how-the-timing-midi-and-widget-designs-were-reached.md)
holds every run of the benchmark and the hypotheses tried on the way.

## The ceiling

Audio has no finer resolution than one sample period: at 44.1 kHz, about 22.7 microseconds.
Placing a click more precisely than the sample it occupies has no meaning, so
**sample-accurate placement** is the ceiling, the one DAWs, the Web Audio API and Ableton Link
aim at. `StreamingClickEngine.mixPendingBeatIfDue` computes toward it.

What separates the engine from that ceiling is **scheduling lead time**: whether the engine
gets enough advance notice to use the sample-accurate mechanism it has. The hardware is not
the bottleneck; the scheduling model is.

## Research notes: prior art

- **Web Audio's lookahead scheduler** ([Chris Wilson, "A Tale of Two Clocks"](https://web.dev/articles/audio-scheduling))
  is the precedent for `StreamingClickEngine`: resolve a beat's audio ahead of a wall-clock
  timer, and place it against the audio context's sample-accurate clock, not the timer's
  approximate firing time. `MetronomeEngine` and `StreamingClickEngine` split the same way.
- **Android's high-performance-audio guidance** ([AAudio](https://developer.android.com/ndk/guides/audio/aaudio/aaudio),
  [Oboe](https://developer.android.com/games/sdk/oboe/low-latency-audio)) says a **native
  callback**, not a Java `AudioTrack.write()` loop, is how an app gets onto AudioFlinger's
  *fast* mixer path (SCHED_FIFO, a documented 2-3ms period —
  [source.android.com](https://source.android.com/docs/core/audio/latency/design)): *"Audio
  latency is high for blocking write() ... Use a callback to get lower latency."* Oboe's
  reference sample for this use
  ([RhythmGame](https://github.com/google/oboe/tree/main/samples/RhythmGame)) tracks a
  frame<->nanoTime reference pair and checks whether an event's frame falls in the callback's
  range, the technique `StreamingClickEngine` implements. The mechanism matches; the
  execution context (a Kotlin thread, not a native audio callback) is the difference.
- **Commercial metronome apps** (Pro Metronome, True Metronome, PolyNome, which claims ±20µs,
  and Flashtronome) describe custom native audio engines, not stock SDK sample code.
- **`AudioTrack.getMinBufferSize()` is documented as an estimate, not a latency guarantee**,
  as is its AAudio-side equivalent (`PROPERTY_OUTPUT_FRAMES_PER_BUFFER`, "a hint... devices
  that report a very low buffer size may not necessarily be honest about their performance",
  per the [Oboe buffer-terminology wiki](https://github.com/google/oboe/wiki/TechNote_BufferTerminology)).
  `getMinBufferSize()` takes no performance-mode parameter, so it reports a size for the
  *ordinary* mixer. `StreamingClickEngine.configureFromDevice(context)` therefore sizes the
  buffer to twice `AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER`, the native low-latency
  burst, and falls back to `getMinBufferSize()` where the property is unavailable.

## Two things measured

**Placement precision**: once a beat is scheduled with adequate lead, how close it lands to
its intended sample. Benchmark 1 reads this from the engine's frame<->nanoTime calibration
running against real `AudioTrack`/HAL behaviour.

**Scheduling adequacy**: whether there was enough advance notice for that mechanism to engage.
Two gaps sit here. A stream rebuilt cold for each session pays for the rebuild on the first
beat; the engine keeps the stream warm between sessions. Beat 0 has no preceding beat to
schedule from; a short count-in, capped in Settings, gives it the lead every later beat has.
Benchmark 1's first-beat-against-steady-state comparison measures both.

## Targets

| Tier | Target | Basis and state |
|---|---|---|
| 0. Physical ceiling | Sample-accurate (~23µs @ 44.1kHz) | The finest resolution a digital audio signal has. A fact, not a target. |
| 1. Placement precision (steady-state) | Under 1ms from the intended target, once lead-scheduled | What `StreamingClickEngine`'s design reaches for. **Not met** on either device measured; the results table holds the figures. Closing it takes the native callback in [`realtime-audio-roadmap.md`](realtime-audio-roadmap.md). |
| 2. First-beat excess over steady-state | **≤ 10ms**, stretch **≤ 5ms** | ~10ms is a commonly cited bar for "tight" in live-performance and MIDI contexts; ~5ms approaches published just-noticeable-difference figures for onset asynchrony among trained musicians. Both are standard reference points from the audio-perception literature. **Met** on both devices measured, with the shipped count-in. |
| 3. Acoustic ground truth (speaker to ear) | Not measured | Needs a microphone loopback; see the last section. |

## Benchmark 1: first-beat vs steady-state placement error, on-device

`app/src/androidTest/java/media/quaternion/qmetronome/benchmark/FirstBeatTimingBenchmarkTest.kt`.
It needs a connected device: Robolectric's `AudioTrack` shadow does not model HAL timing.

**What it measures**: for every beat mixed into the real audio stream across four
back-to-back play/stop sessions (10 beats each, 120 BPM), the delta between its intended
target nanoTime and the nanoTime it landed at, read from the engine's self-calibrated
frame<->nanoTime mapping. No microphone is needed, since the mixing decision carries the
ground truth the benchmark is after. It runs twice on the same device: at the shipped default
(100ms count-in cap) and with the count-in disabled (0ms cap).

**Run it** (AGP's connected-test task takes its class filter differently from `test`'s `--tests`):
```sh
./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=media.quaternion.qmetronome.benchmark.FirstBeatTimingBenchmarkTest
adb logcat -d -s FirstBeatBenchmark:I *:S   # after the run, to read the report back
```
The report goes to logcat (`adb logcat -s FirstBeatBenchmark`) and the instrumentation
runner's stdout: the per-session beat-0 error, the steady-state (beats 3-8) mean and max, and
every raw sample.

### Results table

At the shipped defaults (`audioOffsetMs = DEFAULT_AUDIO_OFFSET_MS = 0f`, buffer sized from the
device's burst size):

| Date | Device | Count-in cap | Beat 0 \|error\| (mean / max, ms) | Steady-state \|error\| (mean / max, ms) | Excess of beat 0 over steady-state |
|---|---|---|---|---|---|
| 2026-07-09 | Nothing A024 (SDK 36) | 100ms (shipped default) | 15.07 / 16.01 (sessions 1-3) | 13.56 / 15.55 | **~1.5ms** (sessions 1-3: 0.72, 2.45, 1.36) |
| 2026-07-09 | Nothing A024 (SDK 36) | 0ms (count-in disabled) | 34.22 / 35.56 | 13.08 / 15.57 | ~21ms |
| 2026-12-07 | Google Pixel Fold (SDK 37) | 100ms (shipped default) | 42.32 / 48.77 (sessions 1-3) | 44.18 / 51.50 | **within steady-state** (sessions 1-3: -4.91, -5.26, 4.59) |
| 2026-12-07 | Google Pixel Fold (SDK 37) | 0ms (count-in disabled) | 91.08 / 92.40 | 41.43 / 42.96 | ~50ms |

A row is added for each device and date measured. Steady-state error is the device's: the
Pixel Fold's is about three times the Nothing phone's, on a track its mixer reports as
fast-path. Each device's two rows show that the buffer sizing
and the count-in are separate: without the count-in, beat 0 has no lead of its own and its
excess stays outside the target. The retrospective linked at the top holds the rows measured
at each step before these.

Two findings from the runs govern the code as it stands:

- **`startAudioScheduling`'s coroutine is cancelled and relaunched each session, not kept
  warm.** It owns no expensive resource. Kept idle it sleeps inside its
  `AUDIO_LOOKAHEAD_IDLE_POLL_MS` `delay()`, and a `delay()` in flight is not woken when
  `start()` flips `isPlaying`; a fresh launch runs its first iteration at once. Kept warm, it
  measured worse.
- **`LeadMarginCalibrator`'s correction does not shorten a blocking `write()`.** It tracks a
  moving average of `actualNanos - targetNanos` and adds it to the lead margin, which holds
  where the buffer estimate is wrong; a writer that blocks for longer than a chunk period
  notices a scheduled beat late however early it was asked.

## Deferred: acoustic ground truth

Benchmark 1 measures the engine's scheduling and mixing precision against real hardware. It
does not measure speaker-to-ear latency (DAC settling, propagation, room acoustics). An
`androidTest` could: capture the device's microphone (`AudioRecord`) while the click plays,
detect the click's onset in the recorded PCM, and compare against the target timestamps
Benchmark 1 reads. It is not built. `RECORD_AUDIO` is a user-visible permission; an
`androidTest`-only declaration does not reach the shipped manifest or `PRIVACY.md`'s claims,
but an onset detector needs tuning against ambient noise and speaker/mic variance across
devices, which is a pass of its own.
