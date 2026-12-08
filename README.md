# LifeSteps — Android MVP

LifeSteps is a local-first personal timeline prototype. It lets you explicitly select photos and documents using Android's system pickers, extracts basic metadata on-device, and creates a text report.

## Current prototype

- Select photos/videos with Android Photo Picker.
- Select documents with the Storage Access Framework.
- Read basic metadata (display name, date, and available image EXIF date/location).
- Show a locally generated, date-ordered timeline.
- Export a plain-text report through Android's document picker.
- No broad storage permission, account, analytics SDK, network permission, or automatic upload.

Original files are not modified or copied by the app. Selected URIs and extracted metadata are kept in memory in this initial prototype; closing the app clears the timeline. Export is an explicit user action. This app does not read private WeChat databases or claim to produce a complete GPS track.

## Open in Android Studio

1. Open this repository root in Android Studio (Koala or newer recommended).
2. Use JDK 17 and allow Gradle sync to download dependencies.
3. Run the `app` configuration on Android 8.0+ (API 26+).

The repository does not yet include a Gradle wrapper; Android Studio can sync the project, or you can generate one with `gradle wrapper` using a local Gradle installation.

## Build from command line

With Gradle installed:

```bash
gradle assembleDebug
```

## Privacy notes

- Access is limited to items selected by the user in system UI.
- File and photo contents are not sent to a server.
- EXIF GPS, when present, is displayed only as a coarse coordinate in this prototype; review before sharing.
- This is an early prototype, not a complete or forensic activity-history system. Timestamps may be missing or reflect file modification time rather than the event time.

## License

Apache-2.0. See `LICENSE`.
