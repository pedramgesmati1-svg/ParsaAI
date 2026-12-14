# Parsa AI

Android call-assistant prototype for Samsung Galaxy J6 (Android 10).

## Current scope
- Persian setup screen and caller allowlist
- Default dialer role request
- Incoming-call auto-answer for allowlisted numbers

## Important limitation
This starter does not yet implement reliable two-way cellular call audio, speech recognition, AI responses, or voice injection. Android restricts direct access to ordinary cellular call audio. The planned speakerphone + phone microphone acoustic approach must be validated on the target device before claiming a complete assistant.

## Build
The project will use GitHub Actions to build a debug APK and publish it as an artifact.
