# Folio — Android Tablet Handwriting & Sketching Notebook (v1.1.0)

Folio is a native Android tablet note-taking app built with **Kotlin** and **Jetpack Compose** in a warm minimalist paper aesthetic (supporting both **Warm Paper Light** and **Warm Charcoal Dark** modes).

## Features

- **Stylus-First Smart Ink Engine**
  - **Fountain Pen**: Pressure- and velocity-sensitive quadratic Bézier smoothing for natural calligraphy-like ink flow.
  - **Ballpoint Pen & Textured Pencil**: Crisp uniform ink strokes plus a pressure-modulated graphite Pencil brush.
  - **Highlighter**: Wide translucent highlights rendered behind ink, with *Freehand*, *Hold to Straighten*, or *Always Straight* modes.
  - **Smart Ink Controls**: Configurable **Stabilization** slider (`0%–100%`), **Solid / Dashed / Dotted** line styles, **Hold to Draw Shape** (pause at the end of a stroke to snap into straight lines, arrows, circles, rectangles, triangles, or polygons), and **Scribble to Erase** (zig-zag over strokes or shapes to delete quickly).
  - **Erasers, Lasso & Text**: Stroke Eraser, Precision Eraser (splits strokes smoothly), hardware stylus eraser support (`PointerType.Eraser`), Lasso Select (move, recolor, delete, or send to Gemini), and typed Text Annotations.
  - **Palm Rejection ("Stylus Only" Mode)**: Toggle finger input to pan while reserving drawing for your stylus, alongside smooth two-finger pinch-to-zoom (`55%–400%`) and pan.

- **Shapes Tool & Advanced Math Diagrams**
  - **24 Built-in Shapes** across **Basic** (lines, arrows, boxes, polygons, stars), **3D Solids** (cube, cylinder, cone, sphere, pyramid with dashed hidden edges), and **Math & Graphs** (XY Axes, XYZ 3D Axes, Number Line, Parabola, Sine Wave, Angle Arc, Venn Diagram).
  - Interactive corner resize handles + **warm-orange control handles** to flip/adjust parabola vertices, sine frequency, 3D depth, curve bow, or angle sweep, with fill and line-style toggles.

- **PDF Import, Annotation & Vector Export**
  - **Import PDF**: Import multi-page PDFs or lecture slides directly from the Library as a new notebook, or append PDF pages into any existing notebook via *More → Import PDF Pages…*.
  - **Export Vector PDF**: Export full notebooks or individual pages to PDFs preserving imported PDF backgrounds, templates, ink strokes, shapes, and text annotations.

- **Ask Gemini — Multimodal AI Study Assistant**
  - Highlight any handwritten equation, diagram, or PDF excerpt using **Ask Gemini** (or **Ask Gemini** inside the Lasso selection bar) to crop that exact region and get step-by-step explanations or solutions from Google Gemini (`Gemini 2.5 Flash`, `Gemini 2.5 Pro`, or `Gemini 2.0 Flash`).
  - Quick study prompts (*Explain*, *Solve Math*, *Check Work*, *Summarize*, *Transcribe*), follow-up chat, **Copy**, and **Add to Page**.
  - **Private API Key Setup**: Open **Gemini AI** in the Library sidebar (or in the Ask Gemini panel) and paste your personal key from `aistudio.google.com/apikey`. Keys are saved privately on-device in `SharedPreferences` and never written to notebook JSON files.

- **Paper Templates, Tones & Tablet Library**
  - **7 Templates**: Blank, Ruled, Narrow Ruled (with margin), Dotted Grid, Square Grid, Cornell Notes, and Music Staff.
  - **4 Paper Tones**: Warm Ivory, Vintage Cream, Crisp White, and Dark Charcoal.
  - Adaptive tablet sidebar, 8 cloth-bound covers, custom Folders, Favorites, instant search, sorting, and automatic local JSON persistence.

## Building & Testing

```bash
# Run JVM unit tests & Robolectric screenshot tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`. Open the `Folio` directory directly in Android Studio to deploy to an Android tablet or emulator.
