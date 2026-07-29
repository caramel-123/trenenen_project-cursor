# Riles — Train Arrival Alert

An Android app that monitors your commute on the Philippine LRT/MRT lines and announces your stop out loud as you arrive, so you don't miss it.

## Origin

Built during [Cursor Manila: Hack Sprint](https://www.google.com/maps/search/?api=1&query=Arthaland%20Century%20Pacific%20Tower&query_place_id=ChIJuf6J_yrJlzMRDnd-K2NLKZU), a hands-on build night held Friday, May 15 at Arthaland Century Pacific Tower, Taguig, Metro Manila.

## How it works

1. Pick your destination station from the LRT-1/LRT-2/MRT-3 station list.
2. Tap **Start Trip Monitoring** to begin a foreground location-tracking service.
3. As your device enters the destination's geofence radius and satisfies a minimum dwell time and train-like speed threshold, the app announces the station name aloud (ducking or pausing any music playback) and stops monitoring.

This logic lives in:

- `location/TripMonitorService.kt` — foreground service that polls location updates.
- `location/GeofenceEvaluator.kt` — decides whether an arrival alert should fire (radius, dwell time, speed).
- `alert/ArrivalAnnouncer.kt` — handles the spoken announcement and audio ducking.
- `data/StationRepository.kt` / `data/Station.kt` — loads station data from `assets/stations_lrt_mrt_ph.json`.
- `ui/TripViewModel.kt` / `MainActivity.kt` — Jetpack Compose UI for picking a destination and starting/stopping monitoring.

## Requirements

- Android Studio (Koala or newer recommended) with the Android SDK
- JDK 17
- Android device or emulator running API 26+ (Android 8.0), with location services enabled

## Getting started

Open the project in Android Studio and let it sync, or use the Gradle wrapper directly:

```bash
./gradlew installDebug   # build and install the debug APK on a connected device/emulator
./gradlew assembleDebug   # just build the APK
./gradlew test            # run unit tests
```

npm script shortcuts are also available (they shell out to Gradle):

```bash
npm run android   # installDebug
npm run build     # assembleDebug
npm run test      # test
npm run clean     # clean
```

## Permissions

The app requests foreground and background location access (`ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `ACCESS_BACKGROUND_LOCATION`) and runs a foreground location service while a trip is being monitored, so it keeps working while your phone is locked or the app is backgrounded.

## Testing

See [TESTING.md](TESTING.md) for manual test scenarios (simulated routes, real commute field tests) and a tuning checklist for adjusting geofence radius, dwell time, and cooldown behavior.

## Project structure

```
app/
  src/main/java/com/trenenen/arrivalalert/
    alert/       # spoken arrival announcements
    data/        # station data + trip preferences
    location/    # geofencing + foreground trip monitor service
    ui/          # Compose UI + ViewModel
  src/main/assets/stations_lrt_mrt_ph.json  # LRT/MRT station coordinates
  src/test/      # unit tests
```
