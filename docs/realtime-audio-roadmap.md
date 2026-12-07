# Real-time audio roadmap

Three capabilities the engine is not built for, and what each would take:
audio routing per beat type, more than one clock at once, and a native audio
callback. None is started and none is a decision record. They are written down
so that the single-track, single-clock design is not extended in a way that
shuts them out.

Per-beat-type MIDI actions are built: `midi/MidiActionSender`, with
`governance/qm/adr/DRAFT-per-beat-type-midi-action-routing.md` as the decision
and `readme/glossary.md` for the term.
[`../perspectives/2026-12-06-how-the-timing-midi-and-widget-designs-were-reached.md`](../perspectives/2026-12-06-how-the-timing-midi-and-widget-designs-were-reached.md)
tells how the audio path reached its present shape.

## The direction

1. **Independent audio routing per beat type.** Every `ClickSound` (`BAR`, `ACCENT`,
   `REGULAR`, `STRONG_ACCENT`, `CUSTOM`) plays through one output, whatever
   `AudioAttributes.USAGE_ASSISTANCE_SONIFICATION` resolves to on the device. The goal: each
   beat type routes to its own destination, such as a different output device, a channel a
   DAW or mixer can address, or its own stereo position.
2. **Several independently-tempo'd beat threads.** True polyrhythm or polymeter: more than
   one clock running at once (a 3-against-4 pattern, or a separate tempo track over the main
   one), each with its own bar queue, its own audio routing and possibly its own visualizer.
   The multi-phrase bar queue (`engine/Phrase.kt`) is a different thing: one clock, one
   active phrase at a time, sequential song-form sections. That file's kdoc says how the two
   relate.
3. **A native AAudio/Oboe callback**, for sub-millisecond placement. The last section here.

## What the design already accommodates

- **`ClickSound` is an open enum with an independent `ClickSpec` per sound.** The data model
  for "each beat type has its own audio identity" exists, shared by `StreamingClickEngine`
  (the primary path, one continuously running stream that mixes in whichever sound a beat
  resolves to) and `ClickPlayer` (the discrete-retrigger fallback, with an `AudioTrack` pool
  per sound). Either could take per-sound output routing without changing the model.
- **The resolve-once-per-beat cache (`MetronomeEngine.ResolvedBeatAudio`) is keyed by an
  opaque beat counter (`totalBeats`)**, not a timestamp or "the one clock". A second beat
  counter for a second thread would not collide with the first one's cache.
- **`engine/TimingDispatcher.kt` separates timing-critical work from `Dispatchers.Default`.**
  A second clock would want its own dispatcher for the same reason, and creating one is a
  one-line call.
- **`MidiActionSender` and `MidiClockSender` are separate senders**, each with its own
  `MidiReceiverRegistry`. `MidiClockSender`'s 24-ppqn loop sends only `CLOCK_TICK`; `onBeat`
  calls `MidiActionSender.fireForBeat(beatType, timestampNanos)` beside it. A change to one
  does not touch the other's timing.

## What would need to change

- **`MetronomeEngine` and `MidiClockSender` are process-wide Kotlin `object`s; `ClickPlayer`
  and `StreamingClickEngine` are classes, each instantiated once as a field of
  `MetronomeEngine`.** All assume one session for the app. Item 2 needs at least the engine's
  core (clock, bar queue, beat resolution) to be instantiable per thread. That is a refactor:
  the UI, the widget and the Glyph service reach `MetronomeEngine.state` and
  `MetronomeEngine.frame` as the singleton. `StreamingClickEngine` being a class means a
  second instance is at least possible.
- **`StreamingClickEngine` and `ClickPlayer` each build one `AudioAttributes` and output
  configuration, shared by every `ClickSound`.** Item 1 makes that per-sound configuration:
  `AudioTrack` routing to a device via `setPreferredDevice()`, or a multi-channel
  `AudioMixerAttributes` setup. Since `StreamingClickEngine` is one running stream, routing
  happens inside the streaming writer: several parallel streams, one per output, or a
  multi-channel `AudioTrack` the writer mixes into per channel, each fed by the same
  sample-clocked placement.
- **The scheduling and resolve-once mechanism (`resolveBeatAudio`, `startAudioScheduling`,
  `StreamingClickEngine.scheduleBeat`) assumes one clock, one cache, one stream.** Item 2
  needs one cache and stream per thread, or a compound key of thread ID and beat counter.

## A native AAudio/Oboe callback

The project has no NDK/C++ toolchain; this adds one.
[`timing-accuracy-benchmark.md`](timing-accuracy-benchmark.md) measures steady-state placement
at about 13ms against a sub-millisecond target, and its prior art agrees that closing the
rest takes a native audio callback, which no Java API can request.

**Why**: `Process.THREAD_PRIORITY_URGENT_AUDIO`, which `newTimingDispatcher` uses, is a
nice-value boost under the ordinary CFS scheduler, not the SCHED_FIFO real-time class
AudioFlinger's fast mixer thread gets. Only an AAudio or Oboe callback, run with
`PERFORMANCE_MODE_LOW_LATENCY` and `SHARING_MODE_EXCLUSIVE`/MMAP, is scheduled in that class.

**What it would and would not fix**: sub-millisecond placement needs this. A report that the
click "still feels late" may not: the benchmark measures the engine's target against the
frame it mixed, not acoustic latency (speaker, DAC, room), and a perceived delay may be the
count-in's deliberate pause, which Settings tunes. Before spending the estimate below, set
the count-in cap toward zero; if the feeling is unchanged, it is not the count-in.

**Estimate**, for one person with no major surprises (JNI debugging has a long tail): half a
day to a day of NDK/CMake/Oboe scaffolding (Oboe is the Maven Central dependency
`com.google.oboe:oboe`), three to five days porting `StreamingClickEngine`'s contract to a
native callback and JNI bridge, one to two days reworking the tests, one to two days of
regression, and open-ended device tuning. About two weeks.

**Rails**:

1. **`ClickPlayer`'s discrete-retrigger fallback survives unchanged.** No click at all is
   worse than the older mechanism. A native engine that fails to construct or warm up falls
   back as the Java one does (`StreamingClickEngine.hasFailedWarmup`,
   `MetronomeEngine.usingStreamingClickEngine`).
2. **The JNI surface is lifecycle plus a lock-free schedule handoff.** Deciding when a beat
   is due (`resolveBeatAudio`, mute probability, the bar queue) stays in Kotlin; only placing
   an already-decided click moves, the split `StreamingClickEngine`'s kdoc already draws.
3. **Whatever does not cross the JNI boundary stays JVM-testable.** `LeadMarginCalibratorTest`
   and `beatZeroCountInNanos`'s tests stay pure Kotlin.
4. **Budget for more than one ABI.** arm64-v8a (devices) and x86_64 (emulator, CI) both build
   and pass the on-device benchmark.
5. **`FirstBeatTimingBenchmarkTest`, run before and after on the same device, is the
   acceptance test**, extended to assert the steady-state target.
6. **It raises the contribution bar.** C++/NDK becomes a prerequisite for touching the audio
   engine; `CONTRIBUTING.md`'s test-coverage section says so when this lands.
