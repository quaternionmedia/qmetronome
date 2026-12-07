# External MIDI clock

qMetronome follows an external MIDI clock and sends its own, over virtual
(inter-app) MIDI and USB MIDI. Following is `midi/MidiClockSource`; sending is
`midi/MidiClockSender`; `midi/VirtualMidiClockService` and
`midi/UsbMidiConnector` open the connections. Bluetooth LE MIDI and Song
Position Pointer are not supported; "Open work" below says what each would
take. [`usb-midi-test-plan.md`](usb-midi-test-plan.md) is the checklist for
the parts that need real hardware.
[`../perspectives/2026-12-06-how-the-timing-midi-and-widget-designs-were-reached.md`](../perspectives/2026-12-06-how-the-timing-midi-and-widget-designs-were-reached.md)
tells how the design was reached.

## The protocol

MIDI Clock is a System Real-Time message: a single byte, `0xF8`, sent 24 times per quarter
note (24 PPQN). A receiver derives tempo from the *interval between clock bytes*, not from any
explicit BPM value — there is no "set tempo" message. Related real-time bytes:

| Byte | Meaning |
|------|---------|
| `0xF8` | Clock tick (24 per quarter note) |
| `0xFA` | Start (from the beginning) |
| `0xFB` | Continue (resume from current position) |
| `0xFC` | Stop |
| `0xF2` | Song Position Pointer (in MIDI beats, i.e. 1/16 notes) |

Real hardware and DAWs do not space ticks evenly, so a receiver that fires a beat on every
24th tick looks jittery. `MidiClockSource` averages a rolling window of received tick
intervals before deriving BPM and the beat callback.

## Android's MIDI API

`android.media.midi` is a platform package, so MIDI adds no Gradle dependency. It has three
transports:

1. **USB MIDI** — a keyboard, groovebox, or computer/DAW connected via USB-OTG.
   `MidiManager.openDevice(...)` shows the system's one-time USB permission dialog per device;
   the app does no `UsbManager` permission handling of its own. Devices are discovered via
   `MidiManager.getDevicesForTransport(TRANSPORT_MIDI_BYTE_STREAM)`.
2. **Bluetooth LE MIDI** — BLE peripherals that advertise the MIDI BLE service. Needs
   `BLUETOOTH_CONNECT`/`BLUETOOTH_SCAN` runtime permissions and a scan/pair flow before
   `MidiManager.openBluetoothDevice(...)`. Peripheral support varies a lot across hardware.
   Not built.
3. **Virtual (inter-app) MIDI** — needs no hardware. The app declares a `MidiDeviceService`;
   any other app on the same phone (a DAW, a looper, a sequencer) can pick "qMetronome Clock"
   as a MIDI destination or source.

Whatever the transport, received bytes land in a `MidiReceiver.onSend(byte[] msg, int offset,
int count, long timestampNanos)` override. The parsing (filter for `0xF8`, roll up 24 into a
beat, smooth the interval) is the same for every transport; the transport only changes how
the connection is opened.

## Following a clock

```kotlin
interface ClockSource {
    fun start(scope: CoroutineScope, bpm: Float, onBeat: (timestampNanos: Long, measuredBpm: Float?) -> Unit)
    fun setBpm(bpm: Float) // no-op for MidiClockSource - it measures tempo, isn't told it
    fun stop()
}
```

`MetronomeEngine.clock` is a `@Volatile private var`, swapped via `useMidiClock()` /
`useInternalClock()`. The engine switches to MIDI the moment
`MidiClockSource.onExternalActivity` fires (any real-time byte, not just a full beat), and the
render loop's per-frame check doubles as the silence watchdog: it falls back to internal
timing after about four beat intervals with no tick.

`0xFA`/`0xFB` map to `MetronomeEngine.start(primeVisualFlash = false)`, `0xFC` to `stop()`.
`start()`'s instant "bar" flash assumes the first beat lands within microseconds, which is
true for the internal clock. Under MIDI the first beat is 24 ticks away, about a full beat
later, so priming would flash "bar" twice.

`0xFB` Continue and `0xF2` Song Position Pointer are not distinguished from Start: Continue
restarts from beat 0. That is right for following along and wrong after stopping, rewinding
on the hardware and expecting qMetronome to resume from the same bar.

Visualizers, the Glyph service and the matrix preview read only `BeatPhase`, which does not
say where the beat came from, so none of them knows about MIDI.

## Sending clock out

`MidiClockSender` generates ticks from `MetronomeEngine.state` and writes raw bytes to a
registered set of destinations. It is one more reader of the same `BeatPhase` everything else
reads, so it needs no seam of its own.

Because it derives from `MetronomeEngine.state` whatever the tempo's source, clock-out while
the engine is *following* an external clock makes qMetronome a repeater with no special case.

**The repeater case has its own smoothing.** While following, `state.bpm` is
`MidiClockSource`'s measured tempo: smoothed once by the rolling tick-interval window, and
still a measurement that shifts by a fraction of a BPM beat to beat. `MidiClockSender`
re-derives a 24-way tick subdivision from what it reads every beat, so passing the raw
measurement through would turn each small shift into a timing change in the outgoing stream.
`engine/TempoStabilizer`, a small EMA smoother, sits in front of that, engaged only while
`MetronomeEngine.clockStatus` is `Midi`. A manually set or internal-clock tempo passes through
unsmoothed, since it is a deliberate change that should reach followers immediately.

**Phase can drift as well as tempo.** `MidiClockSender`'s 24-ticks-per-beat schedule is
free-running, seeded when playback starts or stops. It and `MetronomeEngine`'s beat firing
are two timers at the same nominal rate with no shared phase reference, so with the tempo
value correct the outgoing beat boundary can still drift from the audible beat over a long
session.

**`ClockTimingMode` (Mechanical/Organic) governs both, as a user choice.** `Mechanical`, the
default, applies `TempoStabilizer` and resyncs the tick schedule to
`MetronomeEngine.state.totalBeats` every beat, so phase never drifts far. `Organic` skips
both corrections and lets the scheduler's and the measurement's own variance through. Organic
is never simulated with a `Random` or similar: it means "stop correcting", not "add jitter".

`VirtualMidiClockService` declares an input port (for `MidiClockSource`) and an output port
(for `MidiClockSender`) on one logical device, "qMetronome Clock". The output port's receiver
comes from the platform's `MidiDeviceService.getOutputPortReceivers()`, a `final` method, and
is registered with `MidiClockSender.addDestination()` in `onCreate()` and unregistered in
`onClose()`.

For USB, `UsbMidiConnector.connectForSending(deviceInfo)` opens the device's input port
(`device.openInputPort(0)`; a `MidiInputPort` is a `MidiReceiver`, so it registers through
the same `MidiClockSender.addDestination()` call as the virtual port) and
`disconnectSending()` closes it. It is a separate connection from
`connectForFollowing()`/`disconnectFollowing()`: the app can follow one device while sending
to another, follow and send to the same device, or do one direction.

Following and sending to the same physical device is allowed. On gear with separate MIDI
IN/OUT jacks it is normal and is not a loop; it becomes one only if that device has MIDI
Thru/echo enabled, a per-device setting the app cannot query. Blocking the combination would
also block the common case, so Settings shows a heads-up text when both point at the same
device.

`UsbMidiConnector` is a process-wide singleton, `attach()`'d from `QMetronomeApp.onCreate()`
like `MetronomeEngine` and `MidiClockSender`, so a connection outlives the settings sheet.
That is what makes starring possible: `StarredMidiDevices` persists a stable per-device key
(vendor ID + product ID + serial number, falling back to display name —
`UsbMidiConnector.deviceKey()`, since `MidiDeviceInfo.id` is reassigned on every reconnect)
plus the desired follow/send state, and a `MidiManager.DeviceCallback` registered in
`attach()` calls `connectForFollowing()`/`connectForSending()` when a starred device's
`onDeviceAdded` fires, whether or not Settings is open. Unstarring forgets the saved
follow/send state.

## Adding a transport

`MidiClockSource` exposes `receiverFor(source: MidiClockSource.Source): MidiReceiver`, and a
transport feeds raw MIDI bytes into the receiver for its tag:

```kotlin
enum class Source { VIRTUAL, USB }
```

To add one, such as Bluetooth LE MIDI:

1. Add an entry to `MidiClockSource.Source` (e.g. `BLE`).
2. Write the connection and discovery code that transport needs (for BLE: scanning, pairing,
   `MidiManager.openBluetoothDevice(...)`).
3. Once connected, get its receiver with `MidiClockSource.receiverFor(Source.BLE)` and hand it
   to the platform as `UsbMidiConnector` does with `outputPort.connect(receiver)`.

The engine, the parsing and the smoothing do not change.

**One source drives the clock at a time.** The first byte from any source claims
`activeSource`; a different source takes over only after the current one has been quiet for
500ms (`SOURCE_TAKEOVER_SILENCE_MS`). More than one transport is easily live at once, such as
a virtual MIDI cable and a USB device both sending clock. Without arbitration both would feed
one tick counter and the beat would fire faster than the displayed BPM.
`Log.d("MidiClockSource", ...)` lines on every source switch and every beat, with tick count
and source, make this diagnosable from logcat.

Merging or voting across two live clocks is not supported. Two external clocks give a
metronome no single tempo to derive, so last-active-wins is the behaviour.

## Open work

1. **Source arbitration against real gear.** [`usb-midi-test-plan.md`](usb-midi-test-plan.md)
   has not been run since arbitration was added: first with one source connected, then with a
   virtual cable and USB both live.
2. **USB clock-out against real gear.** `connectForSending()` and following and sending to
   the same device have not run on hardware. A device with a MIDI Thru/echo setting would
   show whether the heads-up text is enough or a guard is needed.
3. **Song Position Pointer and Continue.** Needed only for stop-and-resume-from-position.
4. **Bluetooth LE MIDI.** The same parsing core, with the most connection and permission
   code around it and the least consistent peripherals.
