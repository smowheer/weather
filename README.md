# weather
my own weather app, why not?!

Personal Android weather app: DWD forecast, rain radar, official warnings, snow alert, home screen widget.
All data comes from https://brightsky.dev (free, no key). Map: Natural Earth (public domain).

Build: `gradle assembleRelease` with the Android SDK (platform 36) and JDK 17+.
Put `signing/` (kept outside this source) in the project root, or updates will not install over the old app.
Raise `versionCode` for every release. Tests: `gradle testDebugUnitTest`; with `LIVE=1` one test uses the real service.
`tools/` regenerates the map and icons.

## Requirements

Goals, requirements, and decisions are in [`.rdd/`](.rdd/README.md), following [Requirements-Driven Development](https://github.com/smowheer/rdd-metamodel). Check them with `sh .rdd/check.sh`.
