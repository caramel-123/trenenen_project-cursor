# Testing and Tuning Guide

## Simulated route test (Antipolo to Pureza)

1. Install the app on an Android device or emulator with mock locations enabled.
2. Select `Pureza` as destination and tap **Start Trip Monitoring**.
3. Feed mock route points moving from Antipolo toward Pureza.
4. Confirm that alert only triggers after:
   - entering geofence radius,
   - maintaining in-zone dwell time (~25 seconds),
   - train-like speed threshold (>= 8 kph).

## Real commute field test

1. Wear Bluetooth earphones and play music from Spotify or YouTube Music.
2. Start monitoring before boarding.
3. Validate:
   - music ducks or pauses during announcement,
   - phrase repeats 3x (`<Station> station`),
   - alert does not repeat after trigger.

## Tuning checklist

- If alerts are late: increase radius by 15-30 meters.
- If alerts are early/false: reduce radius and increase dwell time.
- If duplicate alerts occur: raise cooldown interval.
- If battery drain is high: increase update interval from 10s to 15-20s.
