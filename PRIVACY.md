# Privacy Policy

**Last updated: 2026-12-06**

Quaternion Media collects no data. qMetronome has no accounts, no sign-in,
no ads, no analytics and no third-party SDK that collects data, and it sends
nothing to Quaternion Media or to anyone else.

## What the app stores, and where

Your settings (tempo, time signature, visualizer choice, click, MIDI and
persistent-playback options) and the USB MIDI devices you have starred are
saved locally on your device (Android `SharedPreferences`) so they persist
between sessions. The app sends none of this anywhere - there is no server,
and the app makes no network requests of its own.

**Android's own backup.** If you have turned on backup in Android's
settings, Android copies those same settings to your own Google account, and
carries them to a new phone when you transfer from an old one, so that a
reinstall or a new device starts with your settings. A starred MIDI device is
identified by its vendor, product and serial numbers, or its name. That copy
is Android's, held in your Google account under Google's terms; Quaternion
Media never receives it and cannot read it. Android's Settings → System →
Backup turns it off.

Long-pressing either of the small brand marks in the app opens a GitHub page in your own browser - an explicit, user-initiated link,
not a network call the app makes on your behalf.

## Permissions

- **MIDI** (`android.software.midi`, optional) and USB device access: used
  only to send/receive MIDI Clock to/from other apps or hardware you
  explicitly connect to in Settings. This is local device communication,
  not data collection.
- **Glyph Matrix** (`com.nothing.ketchum.permission.ENABLE`): used only on
  supported Nothing phones to drive the Glyph Matrix LED display. No effect
  on other devices.
- **Notifications** (`POST_NOTIFICATIONS`) - the one permission prompt this
  app can show, and only if you turn on Settings → Playback → "Persistent
  playback" (off by default). It's used solely to show a local, ongoing
  notification ("qMetronome running - N BPM") while that mode keeps the
  metronome going in the background; nothing about the notification is sent
  anywhere. Declining this prompt does not disable the feature - the
  metronome keeps running either way, just without a visible notification.
- **Battery optimization**: the app requests no exemption. With persistent
  playback on, Settings → Playback offers a button that opens Android's own
  battery-optimization list, where you may exempt qMetronome yourself; that
  needs no permission and nothing is sent anywhere.
- **Foreground service** (`FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`) -
  what actually keeps the metronome's timing running in the background while
  persistent playback is on. Declared and used directly by the app for this
  one purpose; not a data-collection mechanism.
- A small set of additional permissions (`WAKE_LOCK`, `ACCESS_NETWORK_STATE`,
  `RECEIVE_BOOT_COMPLETED`) are declared by Android Jetpack libraries this app
  uses (WorkManager, via the home screen widget support library) for
  reliability purposes - the app does not use them to access the network or
  collect data, and none of them trigger a permission prompt.

## Open source

qMetronome's source code is publicly available at
[github.com/quaternionmedia/qmetronome](https://github.com/quaternionmedia/qmetronome)
under the GNU Affero General Public License, version 3 or later, so this policy
can be verified directly against what the app actually does.

## Contact

This policy is linked from the app itself, at the bottom of Settings.
Questions about it: open an issue at
[github.com/quaternionmedia/qmetronome/issues](https://github.com/quaternionmedia/qmetronome/issues).

## Changes

If this policy ever changes (e.g. a future feature adds analytics or a
network call), this file will be updated and the "Last updated" date above
will change accordingly.
