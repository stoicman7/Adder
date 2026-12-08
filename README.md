# VoxTone

Android real-time voice-effects prototype targeting Android 8.0+ (API 26), including Android 8.1.

## Version 1.1 changes
- Uses `MediaRecorder.AudioSource.VOICE_COMMUNICATION` rather than the generic microphone source.
- Sets Android to communication audio mode while previewing and restores the prior audio route after stopping.
- Attaches Android `AcousticEchoCanceler` and `NoiseSuppressor` to the AudioRecord session when the device exposes them.
- Uses `USAGE_VOICE_COMMUNICATION` for speaker preview so the input echo canceller can use the playback reference where supported.
- Reduces speaker preview level to limit acoustic feedback.
- Deep Male shift increased from a maximum of about 2.6 to 6 semitones, with stronger low-frequency vocal body and gentle saturation.
- Radio processing now has stronger warmth, presence and smoother compression.
- Version incremented to 1.1.

## Current features
- Deep Male: stronger downward pitch shift, added low-frequency body and soft saturation.
- Radio: warm low-frequency emphasis, presence enhancement and speech-level compression.
- Live microphone-to-speaker preview using Android AudioRecord and AudioTrack.
- Runtime microphone permission handling and dark red/charcoal interface.

## Echo limitation
Android's AcousticEchoCanceler attaches to an AudioRecord session and is only available when supported by the device audio implementation. The app reports whether it was successfully enabled. Some device-specific audio paths may still produce acoustic feedback; reduce speaker volume or use headphones if that happens.

## HelloTalk limitation
This preview does **not** replace HelloTalk's microphone input and does not yet transmit the processed voice into HelloTalk rooms. A normal third-party Android app cannot generally inject its processed audio as another app's microphone source.

## Build
Requires JDK 17, Android SDK platform 34, and Gradle 8.7:
`gradle clean assembleDebug`

APK: `app/build/outputs/apk/debug/app-debug.apk`

## Audio note
This is a DSP prototype, not an AI voice-identity conversion model. The pitch-shifting and tonal profile quality must be tested on the target handset. A six-semitone shift is more noticeable but may sound less natural on some voices.


