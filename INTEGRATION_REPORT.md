# Omni Loud Android — Technical Integration Report

## 1. Existing Repository Structure (Inspected Before Changes)

The imported `SonGokuKakarrot/OmniLoudAndroid` repository contained the following source tree (no `.zip`, Messenger APK, DEX patches, or browser extension files were present inside the repository):

- `README.md` — prototype documentation warning that Messenger audio was not hooked
- `build.gradle.kts` — AGP `8.7.3`, Kotlin `2.0.21`
- `settings.gradle.kts` — root project `OmniLoudAndroid`, module `:app`
- `gradle.properties` — AndroidX enabled
- `app/build.gradle.kts` — `com.omni.loud`, `compileSdk 35`, `targetSdk 35`, `minSdk 26`, no library dependencies
- `app/src/main/AndroidManifest.xml` — `SYSTEM_ALERT_WINDOW`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `POST_NOTIFICATIONS`
- `app/src/main/java/com/omni/loud/MainActivity.kt` — plain imperative Android `View` prototype
- `app/src/main/java/com/omni/loud/OmniOverlayService.kt` — plain imperative overlay service (no master switch, no collapse, hardcoded px sizes)
- `app/src/main/java/com/omni/loud/OmniDspEngine.kt` — prototype DSP class (had broadband bass bug, ultra-low gate threshold, no voice stage, no bypass, no telemetry)
- `app/src/main/java/com/omni/loud/OmniSettings.kt` — basic `SharedPreferences` wrapper missing several controls
- `app/src/main/res/values/styles.xml` — base theme

---

## 2. What Works Right Now (Confirmed)

1. **Jetpack Compose Material 3 App (`MainActivity` + `ui/screens/`)**
   - Edge-to-edge dark mastering console aesthetic with bundled local Google Fonts (`Space Grotesk`, `Inter`, `JetBrains Mono`) and custom adaptive launcher icon.
   - Adaptive layout (`NavigationBar` on phones, `NavigationRail` on wide screens).
   - Live bidirectional state sync between main app and floating overlay via `OmniSettings.state`.
   - Runtime permission handling for `SYSTEM_ALERT_WINDOW`, `POST_NOTIFICATIONS` (Android 13+), and `RECORD_AUDIO` (only requested when launching the local live mic test).

2. **Draggable Floating Overlay (`OmniOverlayService` + `FloatingOverlayPanel`)**
   - Runs as a `LifecycleService` hosting real Jetpack Compose UI inside `WindowManager` (`TYPE_APPLICATION_OVERLAY`).
   - Uses `foregroundServiceType="specialUse"` with `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` for Android 14/15 compliance.
   - Persistent low-priority notification with **Toggle** and **Stop** actions.
   - Supports dragging both the **collapsed pill** and the **expanded card**, clamping cleanly to screen edges and remembering coordinates & expanded/collapsed state across restarts.
   - Includes Master ON/OFF, Calm/Loud/Max presets, mini live EQ curve, Mic Gain, 6-band EQ, Voice Enhancement, Bass Shelf, Noise Gate, De-esser, AGC toggle, Clipping Protection toggle, Collapse, and Close controls.

3. **Real Native Kotlin PCM DSP Engine (`OmniDspEngine`)**
   - Click-free Master ON/OFF wet/dry crossfade bypass.
   - Safe controlled input gain (`0.5×` to `3.0×`, `-6.0` to `+9.5 dB`).
   - Six-band RBJ peaking EQ (`100 Hz`, `250 Hz`, `1 kHz`, `3 kHz`, `6 kHz`, `12 kHz`, clamped `-6` to `+6 dB`, `Q = 1.0`).
   - True 110 Hz RBJ low-shelf bass enhancement (fixed from original prototype's broadband multiplier).
   - Voice enhancement: sub-bass rumble HPF (`45–85 Hz`) + vocal presence peaking boost (`2.4 kHz`, up to `+3.5 dB`).
   - Smooth hysteresis noise gate (`-60 dBFS` to `-26 dBFS`) with 45 ms hold timer (fixed from original prototype's ineffective threshold).
   - Dynamic 5.4 kHz split-band high-frequency de-esser.
   - Noise-floor-aware Automatic Gain Control (AGC, targets `-18 dBFS`, clamped `±6 dB`, freezes on silence).
   - Soft-knee `tanh` saturation + instantaneous peak limiter ceiling (default `0.92` ≈ `-0.72 dBFS`) + NaN/Infinity guard.
   - Exact `magnitudeResponseDb()` used to plot the live Canvas EQ curve.
   - Thread-safe parameter updates & real-time `Telemetry` snapshot.

4. **Local Real-Time DSP Test Bench (`OmniAudioMonitor`)**
   - **Synthetic Voice Signal Mode**: realistic 4-second cycle (speech formants, quiet pause for gate, 6.5 kHz sibilant burst for de-esser, loud peak for limiter, quiet talker for AGC) processed through `OmniDspEngine.process()`.
   - **Live Microphone Mode**: opens `AudioRecord` (`VOICE_COMMUNICATION`, 48 kHz fallback 44.1/16 kHz) and feeds real microphone PCM through `OmniDspEngine.process()`.
   - Displays live input/output dual-trace waveform, RMS/peak dBFS meters, Limiter GR, AGC gain, de-esser cut, and gate state.

5. **Unit Tests (`app/src/test/java/com/omni/loud/OmniDspEngineTest.kt`)**
   - Verifies bypass, gain scaling & clamping, 6-band EQ math & RMS, low-shelf bass vs highs, voice rumble cut & presence, noise gate open/close, de-esser band selectivity, AGC lift & cap, hard limiter ceiling & NaN/Inf safety, and safe preset bounds.

---

## 3. Messenger Integration — Confirmed Limits vs Required Hook Points

### Confirmed Android OS Limitation
A normal third-party Android application **cannot** intercept, filter, or replace Facebook Messenger's private outgoing microphone stream. Android enforces strict app sandboxing on `AudioRecord`, Oboe, AAudio, and native RTC capture pipelines. Running a `SYSTEM_ALERT_WINDOW` overlay or a separate `AudioRecord` instance **does not** modify Messenger's live call audio.

### Unverified / Not Present in Repo
- No Messenger APK, smali/DEX files, native `.so` libraries, or browser extension presets were supplied in the repository.
- Exact obfuscated class/method names and native symbol offsets for a specific Messenger APK version are **unverified** and must be inspected on the target APK before making any modification.
- Per the original `README.md`, prior DEX patches only disabled selected settings calls and did **not** invoke `OmniDspEngine`.

### Required Integration Points (for a Modified Messenger Build)
1. **Java Capture Layer (assumption — verify per APK)**: WebRTC-derived `AudioRecord` wrapper (commonly `org.webrtc.audio.WebRtcAudioRecord` or equivalent Rsys Java ADM class) reading 10 ms PCM16 frames.
2. **Native C++/JNI Layer (assumption — verify per APK)**: `webrtc::AudioDeviceBuffer::DeliverRecordedData()` or a custom `webrtc::AudioProcessing` (`APM`) processing module inside Meta's Rsys/WebRTC native library.
3. **Recommended Signal Ordering**:
   `Hardware Mic -> AEC3 (Echo Cancellation) -> OmniDspEngine.process() -> Opus Encoder -> RTP`
   Running Omni DSP *after* AEC3 prevents nonlinear saturation, gating, and AGC from breaking echo cancellation.
4. **Settings IPC Bridge**: Pass persisted `OmniState` values across processes via `ContentProvider` / `BroadcastReceiver` / AIDL (or embedded controls) cached atomically in the audio engine — never perform IPC or allocations inside the real-time audio callback.
5. **Frame Conversion**: Convert 10 ms PCM16 shorts (`-32768..32767`) to normalized `FloatArray` (`-1.0f..1.0f`), run `OmniDspEngine.process(frame)`, convert back with rounding & `coerceIn(-32768, 32767)`.

### What Cannot Be Tested Without Messenger Integration
- Live remote listener loudness, clarity, clipping, or distortion on 1:1 and group Messenger calls.
- Interaction with Meta's echo cancellation (AEC3), noise suppression (NS), and adaptive Opus bitrate.
- Native RTC thread latency and Messenger APK signature / integrity checks.
