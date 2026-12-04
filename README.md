# Folio — Android Tablet Handwriting & Sketching Notebook

Folio is a native Android tablet note-taking app built with **Kotlin** and **Jetpack Compose** in a warm minimalist paper aesthetic (supporting both **Warm Paper Light** and **Warm Charcoal Dark** modes).

## Features

- **Stylus-First Drawing Engine**
  - **Fountain Pen**: Pressure- and velocity-sensitive quadratic Bézier smoothing for natural calligraphy-like ink flow.
  - **Ballpoint Pen**: Crisp, consistent-width ink strokes.
  - **Highlighter**: Wide, flat-cap translucent highlights rendered cleanly behind your ink.
  - **Stroke Eraser & Precision Eraser**: Erase entire strokes or split strokes smoothly at the erased region; also responds automatically to hardware stylus eraser tips (`PointerType.Eraser`).
  - **Lasso Selection**: Encircle handwritten strokes to drag/move, recolor, or delete them together.
  - **Text Annotations**: Place scalable serif headings and typed notes directly on any page.
  - **Palm Rejection ("Stylus Only" Mode)**: Toggle finger input to pan while reserving drawing for your stylus, alongside smooth two-finger pinch-to-zoom (`55%–400%`) and pan.

- **Paper Templates & Tones**
  - **7 Templates**: Blank, Ruled, Narrow Ruled (with margin), Dotted Grid, Square Grid, Cornell Notes, and Music Staff.
  - **4 Paper Tones**: Warm Ivory, Vintage Cream, Crisp White, and Dark Charcoal.
  - Portrait & Landscape page orientation toggle, plus multi-page notebooks with a visual **Page Overview** (reorder, duplicate, add, delete).

- **Tablet Library & Organization**
  - Adaptive persistent warm-linen sidebar on tablets (collapses gracefully for split-screen windows).
  - Tactile cloth-bound notebook covers in 8 warm tones, custom Folders, Favorites, instant search, and sorting.
  - Automatic local JSON persistence (`folio_library.json`).

- **Vector PDF Export**
  - Export an entire notebook or the current page to crisp vector PDFs via Android's native `PdfDocument` — save directly to Files/Drive via Storage Access Framework or share via Android's Share Sheet.

## Building & Testing

```bash
# Run JVM unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`. Open the `Folio` directory directly in Android Studio to deploy to an Android tablet or emulator.
