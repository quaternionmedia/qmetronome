# CI

[← Root README](../README.md)

`.github/workflows/ci.yml` runs on every push to `main` and every pull
request: the Glyph SDK boundary check (the isolation
`governance/qm/adr/DRAFT-glyph-matrix-sdk-dependency.md` states), a full
`assembleDebug` + `testDebugUnitTest`, and the Play bundle built with
`-PwithoutGlyphSdk`. `scripts/check_build.py` reads the source and each
archive built; its header says what it looks for.
