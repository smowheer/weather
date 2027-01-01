# ADR-0001: Native Android app with DWD data from Bright Sky

## Status

Proposed

## Context

The app needs a home screen widget, notifications while it is closed, rain
radar, and official warnings, all without extra costs.

## Decision

Build a native Android app in Kotlin that is installed directly as an APK. Take
all weather data from [Bright Sky](https://brightsky.dev), which serves the open
data of the German weather service (DWD) without a key.

## Consequences

- There are no store fees, servers, or data costs.
- Radar and official warnings cover Germany only.
- The app depends on one free service run by others. If it stops, the app needs
  another source.
- Updates are installed by hand and must be signed with the same key, which is
  kept outside this repository.
- Android decides when background updates run, so alerts can arrive late. The
  app must not be the only source of warnings of dangerous weather.

## Alternatives considered

- DWD's own WarnWetter app: its warnings and widget are free, but the radar is a
  paid purchase and the alert rules cannot be changed freely.
- A web app: it cannot offer a home screen widget.

## Related artifacts

- [G-0001: A weather app of my own](../goals/G-0001-own-weather-app.md)
- [REQ-0006: Free and private data use](../requirements/REQ-0006-free-data.md)
