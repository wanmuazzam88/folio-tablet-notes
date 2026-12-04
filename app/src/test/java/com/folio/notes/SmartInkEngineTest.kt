package com.folio.notes

import com.folio.notes.canvas.SmartInkEngine
import com.folio.notes.canvas.StrokeStabilizer
import com.folio.notes.model.DrawingTool
import com.folio.notes.model.LineStyle
import com.folio.notes.model.ShapeType
import com.folio.notes.model.Stroke
import com.folio.notes.model.StrokePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class SmartInkEngineTest {

    @Test
    fun stabilizationReducesJitterAndMovesTowardTarget() {
        val prev = StrokePoint(100f, 100f, 0.5f, 0L)
        val stabilized = StrokeStabilizer.stabilizePoint(
            previous = prev,
            rawX = 140f,
            rawY = 100f,
            pressure = 0.8f,
            timestamp = 16L,
            stabilization = 0.5f
        )

        assertTrue("Expected stabilized X between 100 and 140, got ${stabilized.x}", stabilized.x > 100f && stabilized.x < 140f)
        assertEquals(100f, stabilized.y, 0.001f)
    }

    @Test
    fun scribbleGestureTriggersOnBackAndForthZigZag() {
        val scribble = (0..18).map { i ->
            val x = if (i % 2 == 0) 100f else 220f
            val y = 100f + i * 6f
            StrokePoint(x = x, y = y, timestamp = i * 20L)
        }
        assertTrue(SmartInkEngine.detectScribbleGesture(scribble))
    }

    @Test
    fun scribbleGestureDoesNotTriggerOnNormalLineOrWave() {
        val line = (0..15).map { i ->
            StrokePoint(x = 50f + i * 20f, y = 120f + sin(i * 0.25) .toFloat() * 4f, timestamp = i * 20L)
        }
        assertFalse(SmartInkEngine.detectScribbleGesture(line))
    }

    @Test
    fun holdToDrawRecognizesHorizontalLineAndSnapsAxis() {
        val pts = (0..12).map { i ->
            StrokePoint(x = 100f + i * 25f, y = 200f + (if (i % 2 == 0) 2f else -2f))
        }
        val shape = SmartInkEngine.recognizeHoldShape(pts, 0xFF2C2621, 4f, LineStyle.SOLID)
        assertNotNull(shape)
        assertEquals(ShapeType.LINE, shape!!.type)
        assertEquals(shape.startY, shape.endY, 0.01f)
    }

    @Test
    fun holdToDrawRecognizesSingleStrokeArrow() {
        val stem = (0..10).map { i -> StrokePoint(100f + i * 25f, 200f) }
        val barb = listOf(
            StrokePoint(335f, 185f),
            StrokePoint(320f, 172f)
        )
        val shape = SmartInkEngine.recognizeHoldShape(stem + barb, 0xFFB5623E, 4f, LineStyle.SOLID)
        assertNotNull(shape)
        assertEquals(ShapeType.ARROW, shape!!.type)
        assertEquals(350f, shape.endX, 1f)
    }

    @Test
    fun holdToDrawRecognizesCircle() {
        val pts = (0..36).map { i ->
            val a = (i / 36.0) * 2.0 * PI
            StrokePoint(
                x = 300f + (cos(a) * 80.0).toFloat(),
                y = 300f + (sin(a) * 80.0).toFloat()
            )
        }
        val shape = SmartInkEngine.recognizeHoldShape(pts, 0xFF2C2621, 4f, LineStyle.SOLID)
        assertNotNull(shape)
        assertEquals(ShapeType.ELLIPSE, shape!!.type)
        assertEquals(shape.width, shape.height, 2f)
    }

    @Test
    fun holdToDrawRecognizesRectangleAndTriangle() {
        val rectPts = listOf(
            StrokePoint(100f, 100f), StrokePoint(200f, 102f), StrokePoint(300f, 100f),
            StrokePoint(300f, 180f), StrokePoint(298f, 260f),
            StrokePoint(200f, 260f), StrokePoint(100f, 258f),
            StrokePoint(102f, 180f), StrokePoint(100f, 104f)
        )
        val rectShape = SmartInkEngine.recognizeHoldShape(rectPts, 0xFF2C2621, 4f, LineStyle.SOLID)
        assertEquals(ShapeType.RECTANGLE, rectShape?.type)

        val triPts = listOf(
            StrokePoint(200f, 100f), StrokePoint(250f, 180f), StrokePoint(300f, 260f),
            StrokePoint(200f, 260f), StrokePoint(100f, 260f),
            StrokePoint(150f, 180f), StrokePoint(200f, 102f)
        )
        val triShape = SmartInkEngine.recognizeHoldShape(triPts, 0xFF2C2621, 4f, LineStyle.SOLID)
        assertEquals(ShapeType.TRIANGLE, triShape?.type)
    }

    @Test
    fun highlighterStraighteningProducesTwoAxisAlignedPoints() {
        val wavy = Stroke(
            tool = DrawingTool.HIGHLIGHTER,
            baseWidth = 28f,
            alpha = 0.34f,
            points = listOf(
                StrokePoint(50f, 120f),
                StrokePoint(120f, 124f),
                StrokePoint(200f, 118f),
                StrokePoint(300f, 123f)
            )
        )
        val straight = SmartInkEngine.straightenHighlighterStroke(wavy)
        assertEquals(2, straight.points.size)
        assertEquals(50f, straight.points[0].x, 0.01f)
        assertEquals(300f, straight.points[1].x, 0.01f)
        assertEquals(straight.points[0].y, straight.points[1].y, 0.01f)
    }
}
