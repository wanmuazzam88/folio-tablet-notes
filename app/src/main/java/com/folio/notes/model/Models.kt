package com.folio.notes.model

import kotlinx.serialization.Serializable
import java.util.UUID

const val DEFAULT_PAGE_WIDTH = 1000f
const val DEFAULT_PAGE_HEIGHT = 1414f

@Serializable
enum class AppThemeMode(val displayName: String) {
    SYSTEM("System"),
    LIGHT("Warm Paper"),
    DARK("Warm Charcoal")
}

@Serializable
enum class DrawingTool(val displayName: String) {
    FOUNTAIN_PEN("Fountain Pen"),
    BALLPOINT_PEN("Ballpoint"),
    HIGHLIGHTER("Highlighter"),
    STROKE_ERASER("Stroke Eraser"),
    PRECISION_ERASER("Precision Eraser"),
    LASSO("Lasso Select"),
    TEXT("Text Note"),
    PAN("Hand / Pan")
}

@Serializable
enum class PaperTemplate(val displayName: String, val subtitle: String) {
    BLANK("Blank", "Clean tactile sheet"),
    RULED("Ruled", "Classic 36px writing lines"),
    COLLEGE_RULED("Narrow Ruled", "Compact 28px lines with margin"),
    DOTTED("Dotted Grid", "Subtle 32px bullet dots"),
    GRID("Square Grid", "Fine 32px graph squares"),
    CORNELL("Cornell Notes", "Cue column, notes & summary"),
    MUSIC("Music Staff", "Five-line manuscript staves")
}

@Serializable
enum class PaperTone(
    val displayName: String,
    val backgroundArgb: Long,
    val lineArgb: Long,
    val marginArgb: Long,
    val isDarkPaper: Boolean = false
) {
    WARM_IVORY(
        displayName = "Warm Ivory",
        backgroundArgb = 0xFFFFFDF9,
        lineArgb = 0xFFDED6C8,
        marginArgb = 0xFFD9A396
    ),
    CREAM_VINTAGE(
        displayName = "Vintage Cream",
        backgroundArgb = 0xFFF7F0E2,
        lineArgb = 0xFFD6CBB7,
        marginArgb = 0xFFCC9586
    ),
    SOFT_WHITE(
        displayName = "Crisp White",
        backgroundArgb = 0xFFFFFFFF,
        lineArgb = 0xFFDCE1E7,
        marginArgb = 0xFFE3A6A1
    ),
    WARM_SLATE(
        displayName = "Dark Charcoal",
        backgroundArgb = 0xFF231F1B,
        lineArgb = 0xFF3A342E,
        marginArgb = 0xFF7D5045,
        isDarkPaper = true
    )
}

@Serializable
enum class NotebookCover(
    val displayName: String,
    val coverArgb: Long,
    val spineArgb: Long,
    val labelArgb: Long,
    val textOnCoverArgb: Long
) {
    TERRACOTTA("Terracotta", 0xFFB5623E, 0xFF934B2D, 0xFFFFF8F0, 0xFFFFFBF7),
    SAGE("Sage Linen", 0xFF6B8068, 0xFF536651, 0xFFF9FBF8, 0xFFF8FBF7),
    OCHRE("Warm Ochre", 0xFFC59449, 0xFFA27634, 0xFFFFFAF0, 0xFF2D2318),
    SLATE("Stone Slate", 0xFF5B6770, 0xFF455058, 0xFFF6F8F9, 0xFFF7F9FA),
    ESPRESSO("Espresso", 0xFF4A3B32, 0xFF352922, 0xFFF8F3EC, 0xFFF7F2EB),
    DUSTY_ROSE("Dusty Clay", 0xFFA97470, 0xFF8A5955, 0xFFFFF7F6, 0xFFFFF9F8),
    LINEN("Natural Linen", 0xFFD9CBB8, 0xFFBEA98E, 0xFFFFFDF9, 0xFF2E2620),
    INDIGO("Deep Ink", 0xFF3F4E66, 0xFF2E3B4F, 0xFFF5F7FA, 0xFFF7F9FC)
}

@Serializable
data class StrokePoint(
    val x: Float,
    val y: Float,
    val pressure: Float = 0.5f,
    val timestamp: Long = 0L
)

@Serializable
data class Stroke(
    val id: String = UUID.randomUUID().toString(),
    val tool: DrawingTool = DrawingTool.FOUNTAIN_PEN,
    val colorArgb: Long = 0xFF2C2621,
    val baseWidth: Float = 4.5f,
    val alpha: Float = 1f,
    val points: List<StrokePoint> = emptyList()
)

@Serializable
data class TextAnnotation(
    val id: String = UUID.randomUUID().toString(),
    val x: Float,
    val y: Float,
    val text: String,
    val fontSize: Float = 24f,
    val colorArgb: Long = 0xFF2C2621
)

@Serializable
data class NotePage(
    val id: String = UUID.randomUUID().toString(),
    val width: Float = DEFAULT_PAGE_WIDTH,
    val height: Float = DEFAULT_PAGE_HEIGHT,
    val template: PaperTemplate = PaperTemplate.RULED,
    val paperTone: PaperTone = PaperTone.WARM_IVORY,
    val strokes: List<Stroke> = emptyList(),
    val textAnnotations: List<TextAnnotation> = emptyList()
)

@Serializable
data class Folder(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class Notebook(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val folderId: String? = null,
    val cover: NotebookCover = NotebookCover.TERRACOTTA,
    val defaultTemplate: PaperTemplate = PaperTemplate.RULED,
    val defaultPaperTone: PaperTone = PaperTone.WARM_IVORY,
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val pages: List<NotePage> = listOf(NotePage())
)

@Serializable
data class LibrarySnapshot(
    val version: Int = 1,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val stylusOnlyMode: Boolean = false,
    val folders: List<Folder> = emptyList(),
    val notebooks: List<Notebook> = emptyList()
)

object InkPalettes {
    val penColors: List<Long> = listOf(
        0xFF2C2621, // Warm Sepia Charcoal
        0xFF1A1A1A, // Carbon Black
        0xFF6B5D52, // Stone Brown
        0xFFB5623E, // Terracotta
        0xFFA83E3B, // Crimson Ink
        0xFF3B6E5C, // Forest Sage
        0xFF2F557F, // Fountain Blue
        0xFF6E4E82, // Plum Ink
        0xFFC88A2E, // Ochre Gold
        0xFFF2ECE2  // Chalk Ivory (for Dark Paper)
    )

    val highlighterColors: List<Long> = listOf(
        0xFFF4D35E, // Warm Lemon
        0xFFF2A679, // Soft Apricot
        0xFFA8D5BA, // Sage Mint
        0xFFA3C9E2, // Misty Sky
        0xFFDDB6D8, // Soft Lavender
        0xFFEFA9AE  // Blush Rose
    )
}
