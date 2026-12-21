# Omni Loud Android — prototype 0.1

This is the first native Android implementation layer for the Omni Loud concept:

- A draggable `SYSTEM_ALERT_WINDOW` floating panel that can remain visible over Messenger screens both in and out of calls, while its service is running.
- Calm / Loud / Max presets and persistent slider settings.
- A standalone Kotlin PCM DSP engine with six EQ bands (100 Hz, 250 Hz, 1 kHz, 3 kHz, 6 kHz, 12 kHz), bounded microphone gain, a gentle noise gate, high-frequency de-essing, automatic level riding, soft saturation and a peak ceiling.

## Critical limitation — Messenger audio is not connected yet

This prototype does **not** intercept or replace Messenger's microphone stream. Android apps are sandboxed; an overlay cannot modify another app's audio. The `OmniDspEngine.process(FloatArray)` method is the DSP module that must be called from inside the actual Messenger/RTC capture pipeline (or from a legitimate supported audio integration point). The existing DEX patches only disabled selected settings calls; they do not insert this DSP engine into Messenger.

Do not interpret the panel's slider changes as proof that Messenger call audio is being processed. The UI currently saves settings; the next integration step must pass those values to the DSP engine and connect its output to the RTC audio sender.

## Build

1. Open this folder in Android Studio (Giraffe or newer; AGP 8.7.3 / Kotlin 2.0.21).
2. Let Gradle sync and install the app on Android 8.0+.
3. Open **Omni Loud**, grant **Display over other apps**, then tap **Start Omni Loud floating panel**.
4. The panel can be dragged by its header. Tap the × / header to stop the overlay service. The app's Stop button also stops it.

Android may require notification permission for the persistent foreground-service notification. The panel is user-started; it is not configured to secretly launch or capture audio.

## Safety and audio quality

The supplied browser extension contains extreme/unsafe preset values (including very large master/rage gain values). Those values are intentionally not copied. This Android DSP bounds gain, EQ and output peaks to reduce clipping risk. A limiter cannot prevent all distortion caused upstream by a bad microphone or codec, and aggressive noise gating/de-essing can damage speech quality.

## Next integration work

1. Identify the exact Messenger RTC capture path and the native audio-device boundary for this APK version.
2. Determine whether a supported Rsys/WebRTC audio-processing hook exists before modifying native libraries.
3. Bridge the persisted controls into the RTC callback and process the microphone PCM before encoding/transmission.
4. Test with loopback recordings and real calls, comparing latency, clipping, echo cancellation, noise suppression and intelligibility.

No Messenger runtime integration or call-quality test has been completed in this prototype.
