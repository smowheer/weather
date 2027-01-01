# REQ-0006: Free and private data use

The app shall work without paid services and shall not send the user's exact position to the weather service.

## Status

Proposed

## Goal

[G-0001: A weather app of my own](../goals/G-0001-own-weather-app.md)

## Acceptance criteria

- AC-1: The app's data sources need no payment, account, or key.
- AC-2: The position is rounded to three decimals, about 100 m, before it is sent to the weather service.

## Verification

- AC-1: Unverified: no dated review of the services and their terms has been recorded.
- AC-2: Test `refreshNotifiesOnceForEachWarning` in [app tests](../../app/src/test/java/app/homeweather/AppTest.kt)
