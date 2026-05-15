---
name: Train Arrival Alert MVP
overview: Build an Android-first MVP that lets commuters pin a destination station and receive a spoken earphone alert when entering that station geofence on LRT/MRT lines.
todos:
  - id: bootstrap-android-app
    content: Initialize Android MVP app with destination selection and trip arming flow
    status: completed
  - id: implement-geofence-monitoring
    content: Build foreground service with GPS geofence monitoring for selected station
    status: completed
  - id: add-audio-announcement
    content: Implement audio focus and TTS alert repeated 3 times over earphones
    status: completed
  - id: station-dataset
    content: Add LRT/MRT station coordinate dataset with tuned geofence radii
    status: completed
  - id: test-and-tune
    content: Run simulated and real-route tests to tune false-positive and battery behavior
    status: completed
isProject: false
---

# Android MVP Plan: LRT/MRT Earphone Arrival Alerts

## Goal

Create a real-time Android app for Philippine train commuters that announces a pinned destination station (e.g., "Pureza station") through earphones even when music is playing.

## Scope for V1

- Android app only.
- GPS geofence-based arrival detection.
- User picks one destination station per trip.
- Spoken alert repeats 3 times on arrival.
- Works while app is backgrounded.

## User Flow

```mermaid
flowchart TD
  OpenApp[OpenApp] --> SelectStation[SelectDestinationStation]
  SelectStation --> ArmTrip[ArmTripMonitoring]
  ArmTrip --> BackgroundMonitor[BackgroundLocationMonitoring]
  BackgroundMonitor --> EnterGeofence{EnterDestinationGeofence}
  EnterGeofence -->|No| ContinueMonitor[ContinueMonitoring]
  ContinueMonitor --> BackgroundMonitor
  EnterGeofence -->|Yes| AudioFocus[RequestAudioFocusDuckOrTransient]
  AudioFocus --> SpeakAlert[SpeakPurezaStation3x]
  SpeakAlert --> MarkDone[MarkTripCompleted]
```



## Technical Design

- **Station data**: maintain a curated local dataset of LRT/MRT stations with latitude/longitude and default geofence radius (e.g., 180-250m; tune per station density).
- **Location engine**: use Android fused location provider with balanced accuracy in background; increase accuracy when nearing any station cluster.
- **Geofence logic**: register destination geofence after user arms trip; add debounce rules:
  - minimum dwell/consistency window (e.g., 20-40s in-zone),
  - minimum speed threshold handling (walking vs train),
  - one-time trigger lock to avoid repeated alerts.
- **Audio behavior**:
  - request audio focus (`AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK` first, fallback to transient gain if needed),
  - use Text-to-Speech at high clarity with station phrase repeated 3 times,
  - route to connected Bluetooth/wired headset if available.
- **Foreground service**: show persistent notification while trip monitoring is active (Android background compliance).
- **Permissions**: handle foreground + background location permission flows clearly with rationale screens.

## Reliability and Safety Guards

- Add anti-false-positive checks for adjacent stations by requiring geofence persistence before firing.
- Add cooldown after trigger (e.g., 5-10 minutes) to prevent duplicate alerts.
- If GPS confidence is low, announce a softer "approaching" state only if configured (optional stretch).

## Testing Plan

- Simulate routes using emulator + mock location scripts for Antipolo -> Pureza path.
- Field-test at 3-5 actual stations with different phone models and earbuds.
- Validate behavior while Spotify/YouTube Music is playing:
  - music ducks/pauses,
  - TTS is audible,
  - music resumes after alert.
- Measure battery impact over a 1-2 hour commute session.

## Suggested Project Structure

- `[android/app/src/main/java/.../data/StationRepository.kt](android/app/src/main/java/.../data/StationRepository.kt)` - station metadata + lookup.
- `[android/app/src/main/java/.../location/TripMonitorService.kt](android/app/src/main/java/.../location/TripMonitorService.kt)` - foreground service + location/geofence orchestration.
- `[android/app/src/main/java/.../alert/ArrivalAnnouncer.kt](android/app/src/main/java/.../alert/ArrivalAnnouncer.kt)` - audio focus + TTS repeat logic.
- `[android/app/src/main/java/.../ui/SetDestinationScreen.kt](android/app/src/main/java/.../ui/SetDestinationScreen.kt)` - pick station and arm trip.
- `[android/app/src/main/assets/stations_lrt_mrt_ph.json](android/app/src/main/assets/stations_lrt_mrt_ph.json)` - station coordinates/radius config.

## Milestones

1. **Core Trip Alert**: pin station -> background monitoring -> single reliable spoken alert.
2. **Audio Robustness**: earphone-first routing and music interruption handling.
3. **Accuracy Tuning**: adjust geofence radii/dwell using real commute traces.
4. **Polish**: UX copy, onboarding permissions, battery optimizations.

