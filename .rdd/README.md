# RDD artifacts

This directory is the source of truth for this repository's goals,
requirements, and significant architecture decisions. Keep artifacts specific
to this project; do not copy example artifacts from the RDD metamodel project.

## Layout

- `goals/`: desired outcomes and why they matter.
- `requirements/`: functional behavior and project constraints.
- `adrs/`: significant technical decisions and their trade-offs.
- `templates/`: starting formats for new artifacts.

## Conventions

[MODEL.md](MODEL.md) defines the artifact format, and [WORKFLOW.md](WORKFLOW.md)
how work moves from a request to a verified change. Update the index below when
adding an artifact, and keep language- or platform-specific practices in project
documentation.

## Goals

- [G-0001: A weather app of my own](goals/G-0001-own-weather-app.md)

## Requirements

- [REQ-0001: Forecast for a chosen place](requirements/REQ-0001-forecast.md)
- [REQ-0002: Rain radar](requirements/REQ-0002-rain-radar.md)
- [REQ-0003: Official weather warnings](requirements/REQ-0003-official-warnings.md)
- [REQ-0004: Snow alert](requirements/REQ-0004-snow-alert.md)
- [REQ-0005: Home screen widget](requirements/REQ-0005-widget.md)
- [REQ-0006: Free and private data use](requirements/REQ-0006-free-data.md)

## ADRs

- [ADR-0001: Native Android app with DWD data from Bright Sky](adrs/ADR-0001-native-app-with-bright-sky.md)
