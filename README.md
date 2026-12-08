# VoxTone

Android real-time voice-effects prototype targeting Android 8.0+ (API 26), including Android 8.1.

## Current features
- Deep Male: restrained downward pitch shift, added low-frequency body and soft saturation.
- Radio: warm low-frequency emphasis, presence enhancement and simple level control.
- Live microphone-to-headphone/speaker monitoring using Android AudioRecord and AudioTrack.
- Runtime permission handling and a dark red/charcoal interface.

## Important routing limitation
This build monitors processed audio locally. A normal Android application cannot replace the microphone input of another app such as HelloTalk. Therefore this APK does **not** yet transmit the processed signal into HelloTalk voice rooms. That requires a separately validated hardware loopback/interface or a privileged/system-level audio routing approach. Use headphones during monitoring to prevent acoustic feedback.

## Build
Requires JDK 17, Android SDK platform 34, and Gradle 8.7:
`gradle clean assembleDebug`

APK: `app/build/outputs/apk/debug/app-debug.apk`

## Audio notes
This is an initial DSP implementation, not an AI voice-identity conversion model. The pitch effect is deliberately limited to reduce artifacts. Radio processing uses lightweight filtering and dynamics control. Quality and latency must be tested on the target handset and microphone/headset.


