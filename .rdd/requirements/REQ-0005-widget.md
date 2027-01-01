# REQ-0005: Home screen widget

The app shall offer a home screen widget that shows the current weather at a glance.

## Status

Proposed

## Goal

[G-0001: A weather app of my own](../goals/G-0001-own-weather-app.md)

## Acceptance criteria

- AC-1: The widget shows the current temperature and the most severe active warning.
- AC-2: The widget shows when its data was loaded, so that old data is not mistaken for current data.
- AC-3: Before a place is chosen, the widget asks the user to set one.
- AC-4: The widget looks right and keeps itself up to date on the user's phone.

## Verification

- AC-1: Test `widgetSizes` in [app tests](../../app/src/test/java/app/homeweather/AppTest.kt)
- AC-2: Test `widgetSizes` in [app tests](../../app/src/test/java/app/homeweather/AppTest.kt)
- AC-3: Test `widgetSizes` in [app tests](../../app/src/test/java/app/homeweather/AppTest.kt)
- AC-4: Unverified: not yet confirmed on a real phone.
