# Docs index

What's in here, in the order you'd actually want to read it, and how it
relates to `governance/qm/adr/`. The main [`README.md`](../README.md) is the entry point
for architecture/setup/testing; [`CONTRIBUTING.md`](../CONTRIBUTING.md)
covers getting a build running (with and without Android Studio) and the
contribution norms; this directory is feasibility investigations, test plans,
and the project's relationship to the org's decision-record discipline -
the *why* and *how to verify*, not the *what*.

## Getting started

- **[`onboarding.md`](onboarding.md)** — step-by-step first build for
  someone new to Android development: JDK/SDK setup for Windows and
  macOS/Linux (with and without Android Studio), annotated expected output,
  and "if this goes wrong" notes.
- **[`cookbook.md`](cookbook.md)** — quick-reference for experienced
  contributors: build/device/release commands, visualizer recipe,
  engine API, MIDI shortcuts, and common errors.

## For end users, not contributors

- **[`user-guide/`](user-guide/README.md)** — every major gesture (tempo scrub,
  HOLD staging, the bar queue, Settings' chip rows, the Glyph Matrix preview,
  layout toggles), one page per topic with a screenshot (or video, for
  motion-based gestures). Generated, not hand-written - see `TutorialTopics.all`
  (`app/src/main/java/.../tutorial/`) and CONTRIBUTING.md's "Test coverage" section
  for how a new topic gets added and why the screenshot can never silently go
  stale. The same content also drives the in-app Help screen (`ui/HelpScreen.kt`),
  reached via the help icon next to Settings' gear - that version embeds the
  real, live controls instead of a static image.
- **[`../CHANGELOG.md`](../CHANGELOG.md)** — generated from this repo's own
  annotated tag history (`scripts/generate-changelog.sh`); see
  CONTRIBUTING.md's "Cutting a release" section.

## Feature docs

Each states a feature's design as it stands, what it cannot do and what is
open.
[`../perspectives/2026-12-06-how-the-timing-midi-and-widget-designs-were-reached.md`](../perspectives/2026-12-06-how-the-timing-midi-and-widget-designs-were-reached.md)
tells how each was reached: the test rounds, the measurements and the
hypotheses that failed.

- **[`external-midi-clock.md`](external-midi-clock.md)** — MIDI Clock sync,
  both directions, over virtual (inter-app) and USB transports. Pairs with
  **[`usb-midi-test-plan.md`](usb-midi-test-plan.md)**, the manual checklist
  for the parts that need real hardware.
- **[`home-screen-widget.md`](home-screen-widget.md)** — the BPM + play/stop
  widget, with its manual test checklist.
- **[`timing-accuracy-benchmark.md`](timing-accuracy-benchmark.md)** — the
  accuracy targets, the on-device benchmark that reads them and its results.
- **[`realtime-audio-roadmap.md`](realtime-audio-roadmap.md)** — three
  capabilities the engine is not built for: audio routing per beat type,
  several clocks at once (true polyrhythm), and a native audio callback.
  Multi-phrase bar queues (`engine/Phrase.kt`) are sequential sections on
  one clock, not the second of these; that file's kdoc says how they relate.

Corresponding decision records: `governance/qm/adr/DRAFT-midi-clock-as-open-
standard-seam.md`, `governance/qm/adr/DRAFT-home-screen-widget-via-glance.md`,
`governance/qm/adr/DRAFT-per-beat-type-midi-action-routing.md` (per-beat-type
MIDI actions), and
`governance/qm/adr/DRAFT-per-beat-and-phrase-midi-overrides.md` (extends them
to a specific beat/phrase, plus manual triggering via the main screen's TAP
button). The roadmap's open items have no record; nothing is decided.

## Project governance

The org's constitution is vendored as a git submodule at
[`../governance/qm`](../governance/qm), checked out on this project's own
dedicated branch (`project/qmetronome`) — which is also where this
project's own `adr/` directory lives, rather than as a top-level directory
in this repo. The branch's ancestry is the pin; see
`governance/qm/adr/README.md`'s "Adopted org records" section.

- **[`governance-perspective.md`](governance-perspective.md)** — this
  project is the org's first mobile/cross-platform-device project, and two
  of the `qm` constitution's enforcement mechanisms (built around self-hosted
  server infrastructure) don't transfer cleanly to a sideloaded app with a
  closed hardware-vendor SDK. Named explicitly rather than papered over, fed
  back to the org as an open question.
- **`governance/qm/adr/DRAFT-constitution-adoption-scope.md`** — the full,
  record-by-record disposition (adopted in full / adopted-but-scoped /
  not-applicable) for every record in the pinned corpus, including the
  baseline dependency-license audit the constitution requires at adoption.
  `governance-perspective.md` covers two headline gaps worth surfacing to
  the org; this ADR is the complete internal decision.
- `governance/qm/adr/README.md`'s "this project is a deliberate experiment"
  section, `governance/qm/adr/DRAFT-glyph-matrix-sdk-dependency.md`, and
  `governance/qm/adr/DRAFT-android-kotlin-platform-stack.md` are the two
  specific gaps' own dedicated records.
- **[`governance-next-steps.md`](governance-next-steps.md)** — what's left
  after the adoption and broadening passes, grouped by whether it needs
  review, an audit, or new work, across both this repo and `qm`.

## Release readiness

- **[`publication_checklist.md`](publication_checklist.md)** — what is still
  open on the repository's side, most of it checks that need a device.
- **[`app-store-checklist.md`](app-store-checklist.md)** — publishing it:
  Google Play's listing, signing and review requirements, the Play Console
  steps in order, and what Nothing's side needs. [`../PRIVACY.md`](../PRIVACY.md)
  is the privacy policy Play Console asks every app for.

## How `governance/qm/adr/` fits in

`docs/` is investigation and verification; `governance/qm/adr/` is the
decision record once something's actually been decided. A doc here can
exist with no ADR (a test plan doesn't need one) or alongside one (the MIDI
and widget docs both do). Read `governance/qm/adr/README.md` first if you
haven't - it's the process contract, and explains why this project's ADRs
are filed `Proposed`/numberless rather than `Accepted`/numbered
(ratification is a human action, not something either of us assigns
ourselves).
