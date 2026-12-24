# LiveBoard Tutor

Lightweight native Android AI Whiteboard Tutor (**Kotlin + Jetpack Compose + Material 3**) designed for split-screen study alongside a Termux / MCP local bridge.

- **Package:** `com.romit.liveboardtutor`
- **SDK:** Min 26 · Target 35 · Compile 35
- **Local Bridge:** Embedded NanoHTTPD server bound strictly to `127.0.0.1:8085` (configurable port) running inside a `specialUse` Foreground Service with a persisted **ON/OFF toggle** in both the Top Bar (`Bridge ON :8085` / `Bridge OFF`) and Settings sheet.
- **Permissions:** `INTERNET`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `POST_NOTIFICATIONS`, `WAKE_LOCK`.

## Local HTTP Endpoints

| Method | Path | Behavior |
|---|---|---|
| `GET` | `/ping` | Returns `{"status":"ok","app":"LiveBoard Tutor","port":8085}` |
| `GET` | `/state` | Returns `{"lessonId":"...","title":"...","currentStepIndex":0,"totalSteps":0,"isPlaying":false,"visibleElementIds":[...]}` |
| `POST` | `/pause` | Pauses audio playback and canvas animation at the exact millisecond; returns updated `/state` |
| `POST` | `/draw` | Saves `lesson.json` under `filesDir/lessons/<lessonId>/` (decodes optional `audioBase64` per step, preserves sibling files), loads it, and plays from step `0` (or `startStepIndex`) |
| `POST` | `/insert-step` | Inserts a doubt/sub-step right after `afterStepIndex` in an existing `lesson.json` (supports `isDoubt`, `words`, `audioBase64`, `autoPlay`) without deleting existing steps or audio |
| `POST` | `/resume` | *(Helper)* Resumes playback and returns updated `/state` |
| `POST` | `/upload` | *(Helper)* Raw asset upload via `?lessonId=<id>&filename=<name>` or `?target=diagrams&filename=<name>` |

## Quick Termux Test

```bash
curl http://127.0.0.1:8085/ping

curl -X POST http://127.0.0.1:8085/draw \
  -H "Content-Type: application/json" \
  -d '{
    "lessonId": "photosynthesis_demo",
    "title": "Photosynthesis Demo",
    "steps": [{
      "id": "step_1",
      "label": "Word Meaning",
      "narration": "Photo matlab light, aur Synthesis matlab banana.",
      "elements": [
        {"id":"el_1","type":"box","x":0.08,"y":0.2,"w":0.36,"h":0.22,"text":"Photo = Light","color":"#4F46E5","startFrac":0.0,"endFrac":0.45},
        {"id":"el_2","type":"arrow","x1":0.44,"y1":0.31,"x2":0.56,"y2":0.31,"color":"#10B981","startFrac":0.45,"endFrac":0.6},
        {"id":"el_3","type":"box","x":0.56,"y":0.2,"w":0.36,"h":0.22,"text":"Synthesis = Banana","color":"#059669","startFrac":0.6,"endFrac":1.0}
      ]
    }]
  }'
```

## Whiteboard Primitives (Normalized `0.0..1.0`)

- `box` — rounded rectangle with centered auto-wrapped text
- `circle` / `ellipse` — oval/circle with centered text
- `arrow` — animated line with arrowhead (`x1,y1` → `x2,y2`)
- `text` — heading/block at `x,y`
- `image` — loads `imagePath` from lesson folder, `filesDir/diagrams/`, or user-selected `ScienceDiagrams` folder with aspect ratio preserved inside `x,y,w,h`
- *(Also supported: `line`, `highlight`, `underline`, `path`)*

Previous steps stay rendered softly dimmed behind the active step unless a step sets `"clearPrevious": true`.

## Audio Sync & Responsive Split-Screen

- `MediaPlayer.currentPosition / duration` drives canvas animation as master clock with a smooth narration-length timer fallback (minimum 6 seconds) when no `.mp3` exists.
- **Crisp 320 ms snap-in drawing:** Once an element reaches its `startMs`, matched `triggerWord` timestamp, or `startFrac`, its border/stroke snaps in cleanly in `320 ms` (ease-out) and stays razor-sharp.
- **Word-by-word karaoke captions:** Optional step `words: [{w, startMs, endMs}]` drives a Reels/Shorts-style sliding caption strip; falls back smoothly to collapsible narration text when omitted.
- **Doubt step badges:** Steps inserted with `"isDoubt": true` show a distinct amber badge/border in the scrollable step chips bar.
- Controls: Play/Pause, Replay Step (resets audio & canvas to 0%), Previous/Next Step, horizontal scrollable step chips, collapsible narration captions, speed toggle, pinch-zoom/drag-pan + **Reset View** button.
- `BoxWithConstraints` compacts top bar, padding, captions, and transport controls in Android Split-Screen and floating windows.
