# REQ-0003: Official weather warnings

The app shall notify the user of official warnings of the German weather service (DWD) for the chosen place.

## Status

Proposed

## Goal

[G-0001: A weather app of my own](../goals/G-0001-own-weather-app.md)

## Acceptance criteria

- AC-1: Each new warning at or above the chosen level causes one notification, not one for every update.
- AC-2: A snowfall warning causes a notification even when its official level is below the chosen one.
- AC-3: A warning that arrives while notifications are turned off is delivered once they are allowed, if it is still active.
- AC-4: When warnings cannot be loaded, the app reports that and keeps the warnings it already knows.
- AC-5: Notifications arrive on the user's phone while the app is closed.

## Verification

- AC-1: Test `refreshNotifiesOnceForEachWarning` in [app tests](../../app/src/test/java/app/homeweather/AppTest.kt)
- AC-2: Test `refreshNotifiesOnceForEachWarning` in [app tests](../../app/src/test/java/app/homeweather/AppTest.kt)
- AC-3: Test `notificationsOffKeepsWarningForLater` in [app tests](../../app/src/test/java/app/homeweather/AppTest.kt)
- AC-4: Test `failuresAreVisibleAndKeepOldData` in [app tests](../../app/src/test/java/app/homeweather/AppTest.kt)
- AC-5: Unverified: not yet confirmed on a real phone.
