# ToBe — Complete redesign and rebuild brief

You are an elite Android application developer, product designer, and UI/UX architect. Recreate ToBe as a complete native Android breathing application. Preserve the capabilities below while taking full creative freedom over the visual identity. Do not use a generic Material Design template; deliver a distinctive, premium, immersive interface.

## Platform
- Native Android; minimum Android 8.0 (API 26).
- Optimized for low-end devices and limited RAM.
- Offline-first; no permanent internet dependency.
- Proper lifecycle, permission, notification, and background-service handling.
- Complete buildable project and installable APK; no placeholders or inert controls.

## Breathing experience
- A polished practice screen with a large breathing visualization, selected pattern, phase countdown, elapsed session time, start, pause/resume, restart, and stop.
- Configurable inhale, exhale, and optional hold durations.
- Smooth phase transitions and a monotonic-clock timing engine that avoids countdown drift.
- Multiple independently implemented visualizations:
  1. Refractive glass bubble with realistic highlights and depth.
  2. Fluid liquid bar with a moving meniscus and bubbles.
  3. Progress ring with a clear animated phase indicator.
  4. Sand hourglass with visibly moving particles and accumulation.
  5. Additional original visualization concepts.
- Do not merely scale every object; give each visualization distinct, convincing motion.

## Floating widget
- Transparent Android overlay that works above other apps.
- Draggable, resizable, and tap-to-pause/resume.
- Displays the breathing countdown and stays synchronized with in-app practice.
- Continues correctly when the app is backgrounded.
- Handle overlay permission denial gracefully.

## Personalization
- Independent inhale and exhale colors.
- Visual spectrum picker and manual HEX entry.
- Live preview and persistent preferences.
- Adjustable visualization size, opacity, and glow.

## Notifications
- Persistent session notification with functional pause/resume, restart, and stop actions.
- Correct foreground-service lifecycle and background behavior.

## Design direction
Invent a coherent visual identity. Explore spatial interfaces, organic geometry, realistic materials, atmospheric lighting, restrained gradients, depth, fluid transitions, minimal typography, and tactile interactions. Keep it readable and practical on small screens. Avoid visual clutter, childish illustrations, and generic meditation imagery.

## Engineering and quality assurance
- Share rendering and timing logic consistently between the practice screen and overlay.
- Prevent timer drift and memory leaks.
- Optimize Canvas rendering and animation allocations.
- Test Android 8.0 compatibility, low-memory behavior, permissions, lifecycle transitions, overlay dragging/resizing, color persistence, notification actions, and session timing.
- Fix discovered problems before release.
- Deliver the full source, build instructions, test results, and debug APK.

Final objective: a production-quality breathing instrument that preserves ToBe's functionality while reinventing its visual identity. Make strong design decisions independently and deliver the best complete implementation.
