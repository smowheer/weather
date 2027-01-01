# REQ-0001: Forecast for a chosen place

The app shall show the weather forecast for a place the user chooses, in English or German.

## Status

Proposed

## Goal

[G-0001: A weather app of my own](../goals/G-0001-own-weather-app.md)

## Acceptance criteria

- AC-1: The weather screen shows precipitation for the next 2 hours and a forecast for the next days.
- AC-2: The user can search for a town and make it the app's place.
- AC-3: On a phone set to German, the app's screens are in German.
- AC-4: When new data cannot be loaded, the app reports the failure and keeps the last loaded forecast.

## Verification

- AC-1: Test `english` in [screen tests](../../app/src/test/java/app/homeweather/ScreenTest.kt)
- AC-2: Test `english` in [screen tests](../../app/src/test/java/app/homeweather/ScreenTest.kt)
- AC-3: Test `germanDark` in [screen tests](../../app/src/test/java/app/homeweather/ScreenTest.kt)
- AC-4: Test `failuresAreVisibleAndKeepOldData` in [app tests](../../app/src/test/java/app/homeweather/AppTest.kt)
