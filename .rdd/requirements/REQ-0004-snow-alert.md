# REQ-0004: Snow alert

The app shall alert the user when more fresh snow is coming than an amount they choose. The data source has no snow depth, so the app estimates it from precipitation and temperature.

## Status

Proposed

## Goal

[G-0001: A weather app of my own](../goals/G-0001-own-weather-app.md)

## Acceptance criteria

- AC-1: The estimate adds up the fresh snow expected in the next 24 hours and gives the time it starts.
- AC-2: The user is alerted when the estimate reaches the chosen amount, and not below it.
- AC-3: There is at most one snow alert in 18 hours, unless the estimate has grown by 5 cm or more.
- AC-4: The estimate is close enough to the snow that really falls to be useful.

## Verification

- AC-1: Test `snowEstimate` in [app tests](../../app/src/test/java/app/homeweather/AppTest.kt)
- AC-2: Test `snowNotificationRules` in [app tests](../../app/src/test/java/app/homeweather/AppTest.kt)
- AC-3: Test `snowNotificationRules` in [app tests](../../app/src/test/java/app/homeweather/AppTest.kt)
- AC-4: Unverified: the estimate has not been compared with real snowfall.
