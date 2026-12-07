# Home screen widget

The widget shows the current BPM and a play/stop control, and updates when
that state changes (`widget/MetronomeWidget`,
`widget/MetronomeWidgetReceiver`). It does not mirror the in-app preview's
pulsing animation: Android widgets are built for infrequent, event-driven
updates, not a 40Hz render loop. A placed widget needs a real launcher, so
the page ends with a manual checklist.
`governance/qm/adr/DRAFT-home-screen-widget-via-glance.md` is the decision,
and
[`../perspectives/2026-12-06-how-the-timing-midi-and-widget-designs-were-reached.md`](../perspectives/2026-12-06-how-the-timing-midi-and-widget-designs-were-reached.md)
tells what the on-device test rounds found.

## What Android widgets are built for

A widget's content is `RemoteViews`, or Jetpack Glance code that compiles
down to `RemoteViews`: the same platform mechanism behind a different API.
Two things constrain it:

1. **Update frequency.** The declarative `updatePeriodMillis` in the widget's
   metadata has a platform floor of 30 minutes; a lower value is clamped up.
   `WorkManager`'s `PeriodicWorkRequest` floor is 15 minutes. Calling
   `AppWidgetManager.updateAppWidget()` directly has no floor, but each call
   rebuilds the `RemoteViews` and pushes them to the launcher process over
   Binder, which costs CPU and battery at any sustained rate.
2. **Bitmap memory.** A `RemoteViews`'s bitmaps cannot exceed screen width ×
   screen height × 4 bytes × 1.5. A rasterized 13×13 or 25×25 matrix image is
   far below that.

So the design target is glanceable state, updated when it changes.

## How it works

- `MetronomeWidget.provideGlance()` reads `MetronomeEngine.state` *inside*
  `provideContent { }` via `collectAsState()`. A snapshot taken outside the
  composable is not seen by recomposition, however often `update()` or
  `updateAll()` is called. Glance keeps a session alive for a short time
  after the last interaction or update; during it the composition observes
  the `StateFlow` directly.
- `QMetronomeApp.onCreate()` collects `MetronomeEngine.state`, maps it to
  `(roundedBpm, isPlaying)`, and calls `distinctUntilChanged()` before
  `MetronomeWidget().updateAll(this)`. This covers changes while no Glance
  session is active, and keeps updates event-driven instead of following the
  render loop's ~40Hz phase ticks. The collector has a
  `CoroutineExceptionHandler` and a try/catch around the update, so a throw
  from `updateAll()` does not end collection, and it logs each step
  (`adb logcat -s MetronomeWidget:* QMetronomeApp:*`).
- The play/stop control is a `Text` wrapped in
  `GlanceModifier.clickable(actionRunCallback<ToggleMetronomeAction>())`.
  `ToggleMetronomeAction` toggles the engine and calls no update itself; the
  two mechanisms above cover every path.
- Tapping the widget's background opens `MainActivity` via
  `actionStartActivity<MainActivity>()`.
- Cold start (no app process, widget freshly placed) is covered by
  `MetronomeEngine.attach()` inside `provideGlance`, which loads
  `MetronomeSettings`' persisted BPM before the reactive read needs a value.

[Jetpack Glance](https://developer.android.com/jetpack/androidx/releases/glance)
(`androidx.glance:glance-appwidget`; `gradle/libs.versions.toml` holds the
version) is what the widget is written in, so its code reads like the rest of
`ui/` instead of XML layouts and `AppWidgetProvider` boilerplate.

Glance brings in WorkManager (`SystemAlarmService`, `SystemJobService`) for
its own scheduling. Two consequences:

- There is a layer between `updateAll()` and the home screen refreshing that
  the app does not control, and it is slower under battery optimization and
  Doze.
- WorkManager creates its database and input mergers by reflection, so a
  minified build keeps their constructors (`app/src/main/keepRules/rules.keep`),
  and `scripts/check_build.py` refuses a release build that lost them.

## Limitations

- **No matrix-preview thumbnail.** BPM and play/stop are the whole widget.
- **Widget receiver is `android:exported="true"`.** The launcher and system
  process need that to deliver `APPWIDGET_UPDATE`, an action only the system
  may send.
- **`collectAsState` helps only while a Glance session is alive.** After a
  long idle period the `QMetronomeApp` → `updateAll()` path is what
  refreshes the widget. A widget that goes stale after idling, and not after
  a tap, points there.

## Manual test checklist

1. Long-press the home screen → Widgets → place the qMetronome widget.
   Confirm it shows the last BPM the app was set to (the cold-start path)
   and "START".
2. Tap "START" on the widget. Confirm the metronome starts (an audible click
   if enabled, or open the app), and the control relabels to "STOP" promptly.
3. Open the app, change BPM with the slider or tap tempo. Confirm the
   widget's number updates without a tap on the widget (the
   `distinctUntilChanged` collector in `QMetronomeApp`).
4. Force-stop the app from Android's app info screen, then tap "START"/"STOP"
   on the widget. Confirm it still works (the process-dead path through
   `ToggleMetronomeAction`).
5. Resize the widget, if the launcher supports it, and rotate the device.
   Confirm the layout does not clip or crash.
6. Remove and re-place the widget. Confirm it is not duplicated or stuck
   showing stale state.
7. Tap the widget's background, not the START/STOP control. Confirm it opens
   `MainActivity` and does not toggle the metronome.
8. Leave the device idle with the screen off, then change BPM from the app
   or MIDI. Confirm the widget picks it up (the `QMetronomeApp`/`updateAll()`
   path, not the `collectAsState` path step 3 covers).
