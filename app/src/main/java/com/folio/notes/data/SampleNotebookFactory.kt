package com.folio.notes.data

import com.folio.notes.model.DrawingTool
import com.folio.notes.model.Folder
import com.folio.notes.model.LibrarySnapshot
import com.folio.notes.model.NotePage
import com.folio.notes.model.Notebook
import com.folio.notes.model.NotebookCover
import com.folio.notes.model.PaperTemplate
import com.folio.notes.model.PaperTone
import com.folio.notes.model.Stroke
import com.folio.notes.model.StrokePoint
import com.folio.notes.model.TextAnnotation
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object SampleNotebookFactory {

    fun createInitialLibrary(): LibrarySnapshot {
        val personalFolder = Folder(id = "folder-personal", name = "Personal")
        val workFolder = Folder(id = "folder-work", name = "Work & Research")
        val now = System.currentTimeMillis()

        val welcomeNotebook = Notebook(
            id = "nb-welcome",
            title = "Welcome to Folio",
            folderId = personalFolder.id,
            cover = NotebookCover.TERRACOTTA,
            defaultTemplate = PaperTemplate.RULED,
            defaultPaperTone = PaperTone.WARM_IVORY,
            isFavorite = true,
            createdAt = now - 3_600_000L,
            updatedAt = now - 60_000L,
            pages = listOf(
                NotePage(
                    id = "page-welcome-1",
                    template = PaperTemplate.RULED,
                    paperTone = PaperTone.WARM_IVORY,
                    strokes = listOf(
                        // Warm lemon highlight behind the title
                        Stroke(
                            id = "s-hl-1",
                            tool = DrawingTool.HIGHLIGHTER,
                            colorArgb = 0xFFF4D35E,
                            baseWidth = 34f,
                            alpha = 0.36f,
                            points = listOf(
                                StrokePoint(72f, 94f, 0.5f, 100L),
                                StrokePoint(260f, 92f, 0.5f, 150L),
                                StrokePoint(435f, 95f, 0.5f, 200L)
                            )
                        ),
                        // Expressive fountain pen underline flourish
                        Stroke(
                            id = "s-flourish-1",
                            tool = DrawingTool.FOUNTAIN_PEN,
                            colorArgb = 0xFFB5623E,
                            baseWidth = 5f,
                            points = buildWavePoints(
                                startX = 76f,
                                startY = 124f,
                                width = 340f,
                                amplitude = 4.5f,
                                cycles = 2.0f,
                                count = 32
                            )
                        ),
                        // Quick hand-drawn sun / lightbulb sketch in top right
                        Stroke(
                            id = "s-sketch-circle",
                            tool = DrawingTool.FOUNTAIN_PEN,
                            colorArgb = 0xFF2C2621,
                            baseWidth = 4.2f,
                            points = buildCirclePoints(cx = 820f, cy = 240f, radius = 48f, count = 36)
                        ),
                        // Soft sage highlight inside sketch
                        Stroke(
                            id = "s-sketch-hl",
                            tool = DrawingTool.HIGHLIGHTER,
                            colorArgb = 0xFFA8D5BA,
                            baseWidth = 28f,
                            alpha = 0.34f,
                            points = listOf(
                                StrokePoint(792f, 240f, 0.5f, 10L),
                                StrokePoint(820f, 236f, 0.5f, 30L),
                                StrokePoint(848f, 242f, 0.5f, 50L)
                            )
                        )
                    ),
                    textAnnotations = listOf(
                        TextAnnotation(
                            id = "t-title",
                            x = 76f,
                            y = 104f,
                            text = "Welcome to Folio",
                            fontSize = 42f,
                            colorArgb = 0xFF2C2621
                        ),
                        TextAnnotation(
                            id = "t-tips",
                            x = 76f,
                            y = 194f,
                            text = "A quiet, tactile notebook built for tablets.\n\n" +
                                "• Fountain Pen responds to stylus pressure & speed\n" +
                                "• Highlighter sits softly behind your ink\n" +
                                "• Toggle Stylus-Only mode for palm rejection\n" +
                                "• Pinch with two fingers to zoom & pan\n" +
                                "• Switch templates anytime or export to PDF",
                            fontSize = 24f,
                            colorArgb = 0xFF4A4038
                        )
                    )
                ),
                NotePage(
                    id = "page-welcome-2",
                    template = PaperTemplate.DOTTED,
                    paperTone = PaperTone.WARM_IVORY,
                    strokes = listOf(
                        Stroke(
                            id = "s-diagram-box",
                            tool = DrawingTool.BALLPOINT_PEN,
                            colorArgb = 0xFF2F557F,
                            baseWidth = 4f,
                            points = listOf(
                                StrokePoint(120f, 220f, 0.5f, 10L),
                                StrokePoint(420f, 218f, 0.5f, 30L),
                                StrokePoint(422f, 360f, 0.5f, 50L),
                                StrokePoint(118f, 362f, 0.5f, 70L),
                                StrokePoint(120f, 220f, 0.5f, 90L)
                            )
                        ),
                        Stroke(
                            id = "s-diagram-arrow",
                            tool = DrawingTool.FOUNTAIN_PEN,
                            colorArgb = 0xFFB5623E,
                            baseWidth = 4.5f,
                            points = listOf(
                                StrokePoint(440f, 290f, 0.4f, 10L),
                                StrokePoint(510f, 288f, 0.7f, 40L),
                                StrokePoint(560f, 290f, 0.5f, 70L)
                            )
                        ),
                        Stroke(
                            id = "s-diagram-circle",
                            tool = DrawingTool.BALLPOINT_PEN,
                            colorArgb = 0xFF3B6E5C,
                            baseWidth = 4f,
                            points = buildCirclePoints(cx = 680f, cy = 290f, radius = 78f, count = 40)
                        )
                    ),
                    textAnnotations = listOf(
                        TextAnnotation(
                            id = "t-sketch-header",
                            x = 80f,
                            y = 120f,
                            text = "Dotted Sketchpad",
                            fontSize = 36f,
                            colorArgb = 0xFF2C2621
                        ),
                        TextAnnotation(
                            id = "t-box-label",
                            x = 180f,
                            y = 298f,
                            text = "Rough Ideas",
                            fontSize = 26f,
                            colorArgb = 0xFF2F557F
                        ),
                        TextAnnotation(
                            id = "t-circle-label",
                            x = 628f,
                            y = 298f,
                            text = "Clarity",
                            fontSize = 26f,
                            colorArgb = 0xFF3B6E5C
                        )
                    )
                )
            )
        )

        val studyNotebook = Notebook(
            id = "nb-cornell",
            title = "Reading & Study Notes",
            folderId = workFolder.id,
            cover = NotebookCover.SAGE,
            defaultTemplate = PaperTemplate.CORNELL,
            defaultPaperTone = PaperTone.WARM_IVORY,
            isFavorite = true,
            createdAt = now - 86_400_000L,
            updatedAt = now - 7_200_000L,
            pages = listOf(
                NotePage(
                    id = "page-cornell-1",
                    template = PaperTemplate.CORNELL,
                    paperTone = PaperTone.WARM_IVORY,
                    textAnnotations = listOf(
                        TextAnnotation(
                            id = "t-cornell-h",
                            x = 64f,
                            y = 104f,
                            text = "Topic: Tablet Ink Ergonomics",
                            fontSize = 32f,
                            colorArgb = 0xFF2C2621
                        ),
                        TextAnnotation(
                            id = "t-cornell-cue",
                            x = 64f,
                            y = 200f,
                            text = "Key Questions:\n\n• Low latency?\n• Palm rejection?\n• Paper contrast?",
                            fontSize = 20f,
                            colorArgb = 0xFF6B5D52
                        ),
                        TextAnnotation(
                            id = "t-cornell-notes",
                            x = 304f,
                            y = 200f,
                            text = "Warm off-white ivory paper reduces glare\nduring long tablet study sessions.\n\nTry the Cornell template to keep cues,\ndetailed sketches, and summaries structured.",
                            fontSize = 22f,
                            colorArgb = 0xFF2C2621
                        )
                    )
                )
            )
        )

        val journalNotebook = Notebook(
            id = "nb-journal",
            title = "Evening Journal",
            folderId = personalFolder.id,
            cover = NotebookCover.ESPRESSO,
            defaultTemplate = PaperTemplate.COLLEGE_RULED,
            defaultPaperTone = PaperTone.CREAM_VINTAGE,
            isFavorite = false,
            createdAt = now - 172_800_000L,
            updatedAt = now - 43_200_000L,
            pages = listOf(
                NotePage(
                    id = "page-journal-1",
                    template = PaperTemplate.COLLEGE_RULED,
                    paperTone = PaperTone.CREAM_VINTAGE
                )
            )
        )

        return LibrarySnapshot(
            folders = listOf(personalFolder, workFolder),
            notebooks = listOf(welcomeNotebook, studyNotebook, journalNotebook)
        )
    }

    private fun buildWavePoints(
        startX: Float,
        startY: Float,
        width: Float,
        amplitude: Float,
        cycles: Float,
        count: Int
    ): List<StrokePoint> {
        return List(count) { i ->
            val t = i.toFloat() / (count - 1).coerceAtLeast(1)
            val x = startX + width * t
            val y = startY + (sin(t * cycles * 2.0 * PI) * amplitude).toFloat()
            val pressure = 0.35f + (sin(t * PI) * 0.5f).toFloat()
            StrokePoint(x = x, y = y, pressure = pressure, timestamp = i * 16L)
        }
    }

    private fun buildCirclePoints(
        cx: Float,
        cy: Float,
        radius: Float,
        count: Int
    ): List<StrokePoint> {
        return List(count + 1) { i ->
            val angle = (i.toFloat() / count) * 2.0 * PI
            val wobble = 1f + (sin(angle * 3.0) * 0.03).toFloat()
            StrokePoint(
                x = cx + (cos(angle) * radius * wobble).toFloat(),
                y = cy + (sin(angle) * radius * wobble).toFloat(),
                pressure = 0.55f,
                timestamp = i * 14L
            )
        }
    }
}
