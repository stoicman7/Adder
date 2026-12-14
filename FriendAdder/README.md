# Auto Cancel Invitations (Android 8.0+)

An Android Accessibility Service app (minSdk 26, Android 8.0 Oreo and above) that finds and clicks buttons matching "Annuler l'invitation" (or any configured text), then scrolls down to process remaining items.

## Features
- Android 8.0+ compatibility using application overlays and accessibility gestures.
- Matches straight and curly apostrophes.
- Clicks matching controls with parent and coordinate-tap fallbacks.
- Scrolls with accessibility actions and swipe-gesture fallback.
- Floating Start/Pause bar with live click counter and drag handle.

## Build and use
Build the debug APK with Gradle (assembleDebug) or Android Studio.

On the phone:
1. Enable the Auto Cancel Invitations accessibility service.
2. Grant the floating-overlay permission.
3. Tap "Show Floating Start/Stop Bar".
4. Open Facebook's "Invitations envoyées" page and tap Start on the floating bar.
