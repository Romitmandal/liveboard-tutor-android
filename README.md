# LiveBoard Tutor

Lightweight native Android AI Whiteboard Tutor (**Kotlin + Jetpack Compose + Material 3**) designed for split-screen study alongside a Termux / MCP local bridge.

- **Package:** `com.romit.liveboardtutor`
- **SDK:** Min 26 · Target 35 · Compile 35
- **Bridge:** Embedded NanoHTTPD server bound strictly to `127.0.0.1:8085` (configurable port in-app) running inside a `specialUse` Foreground Service.
- **Low RAM footprint:** Zero WebView, zero heavy ML/3D libraries, R8 shrinking enabled for release builds, minimal custom vector icons.

## Local HTTP Endpoints

| Method | Path | Behavior |
|---|---|---|
| `GET` | `/ping` | Returns `{"status":"ok","app":"LiveBoard Tutor","port":8085}` |
| `GET` | `/state` | Returns `{"lessonId":"...","title":"...","currentStepIndex":0,"totalSteps":0,"isPlaying":false,"visibleElementIds":[...]}` (plus `stepId`, `stepLabel`, `progress`) |
| `POST` | `/pause` | Immediately pauses audio playback and canvas stroke animation; returns updated `/state` |
| `POST` | `/draw` | Saves payload to `filesDir/lessons/<lessonId>/lesson.json` (preserving sibling audio/image files), loads on screen, and plays from step `0` (or `startStepIndex` if provided) |
| `POST` | `/resume` | *(Optional helper)* Resumes paused playback and returns updated `/state` |
| `POST` | `/upload?lessonId=<id>&filename=<name>` | *(Optional helper)* Uploads raw audio/image bytes directly into `filesDir/lessons/<id>/<name>` |

## Quick Test from Termux

```bash
curl http://127.0.0.1:8085/ping
curl http://127.0.0.1:8085/state
curl -X POST http://127.0.0.1:8085/pause
```

## Whiteboard Primitives (`elements[].type`)

- `box` (rounded outline via `PathMeasure`, tinted fill, auto-fitted wrapped text)
- `arrow` (progressive shaft + arrowhead wings + optional label)
- `line` (solid or `dashed`)
- `circle` / `ellipse` (progressive oval arc + optional centered text)
- `text` (progressive clip reveal, optional `bold`, `fontSize`, wrap `w`)
- `highlight` / `underline` (marker sweep)
- `path` / `freehand` (normalized `points` array)
- `image` (`imageFile` / `src` / `path`, downsampled + LRU cached)

If `audioFile` is missing or not yet uploaded, playback gracefully falls back to a word-count timed virtual clock so stroke animations stay smooth and testable.

## CI / Signing

All builds run in GitHub Actions (`.github/workflows/android-build.yml`) with a consistent PKCS12 release keystore stored in GitHub Actions Secrets (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`) so future updates install in-place without signature conflicts.
