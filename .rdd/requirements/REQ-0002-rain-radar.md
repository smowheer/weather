# REQ-0002: Rain radar

The app shall show where precipitation is falling and where it is expected to move.

## Status

Proposed

## Goal

[G-0001: A weather app of my own](../goals/G-0001-own-weather-app.md)

## Acceptance criteria

- AC-1: The radar contains both measured precipitation and a forecast.
- AC-2: The radar is available for the surroundings of the chosen place and for all of Germany.
- AC-3: A place's position on the radar grid matches the official projection to within 10 m.
- AC-4: The radar map is readable and moves smoothly on the user's phone.

## Verification

- AC-1: Test `radarDecodesAndLocates` in [app tests](../../app/src/test/java/app/homeweather/AppTest.kt)
- AC-2: Test `radarDecodesAndLocates` in [app tests](../../app/src/test/java/app/homeweather/AppTest.kt)
- AC-3: Test `projectionMatchesPyproj` in [app tests](../../app/src/test/java/app/homeweather/AppTest.kt)
- AC-4: Unverified: not yet confirmed on a real phone.
