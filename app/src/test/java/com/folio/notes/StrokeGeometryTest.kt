package com.folio.notes

import com.folio.notes.canvas.HitTester
import com.folio.notes.canvas.StrokeSmoother
import com.folio.notes.model.DrawingTool
import com.folio.notes.model.Stroke
import com.folio.notes.model.StrokePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StrokeGeometryTest {

    @Test
    fun fountainPenWidthIncreasesWithHigherPressure() {
        val lightStart = StrokePoint(0f, 0f, pressure = 0.2f, timestamp = 0L)
        val lightEnd = StrokePoint(10f, 0f, pressure = 0.2f, timestamp = 20L)

        val heavyStart = StrokePoint(0f, 0f, pressure = 0.9f, timestamp = 0L)
        val heavyEnd = StrokePoint(10f, 0f, pressure = 0.9f, timestamp = 20L)

        val lightWidth = StrokeSmoother.computeSegmentWidth(
            DrawingTool.FOUNTAIN_PEN, 5f, lightStart, lightEnd
        )
        val heavyWidth = StrokeSmoother.computeSegmentWidth(
            DrawingTool.FOUNTAIN_PEN, 5f, heavyStart, heavyEnd
        )

        assertTrue("Expected heavier pressure ($heavyWidth) > lighter pressure ($lightWidth)", heavyWidth > lightWidth)
    }

    @Test
    fun ballpointPenMaintainsConstantWidth() {
        val p0 = StrokePoint(0f, 0f, pressure = 0.1f, timestamp = 0L)
        val p1 = StrokePoint(50f, 0f, pressure = 1.0f, timestamp = 10L)

        val width = StrokeSmoother.computeSegmentWidth(DrawingTool.BALLPOINT_PEN, 6f, p0, p1)
        assertEquals(6f, width, 0.001f)
    }

    @Test
    fun smoothedSegmentsCountMatchesPointCountMinusOne() {
        val stroke = Stroke(
            tool = DrawingTool.FOUNTAIN_PEN,
            baseWidth = 4f,
            points = listOf(
                StrokePoint(0f, 0f, 0.5f, 0L),
                StrokePoint(20f, 10f, 0.6f, 16L),
                StrokePoint(40f, 5f, 0.7f, 32L),
                StrokePoint(60f, 20f, 0.5f, 48L)
            )
        )
        val segments = StrokeSmoother.buildSmoothedSegments(stroke)
        assertEquals(3, segments.size)
        assertEquals(0f, segments.first().startX, 0.001f)
        assertEquals(60f, segments.last().endX, 0.001f)
    }

    @Test
    fun hitTestStrokeDetectsPointNearSegment() {
        val stroke = Stroke(
            baseWidth = 4f,
            points = listOf(
                StrokePoint(100f, 100f),
                StrokePoint(200f, 100f)
            )
        )
        assertTrue(HitTester.hitTestStroke(stroke, 150f, 105f, eraserRadius = 10f))
        assertFalse(HitTester.hitTestStroke(stroke, 150f, 140f, eraserRadius = 10f))
    }

    @Test
    fun precisionEraserSplitsStrokeIntoTwoFragments() {
        val points = (0..10).map { i -> StrokePoint(x = i * 20f, y = 100f) }
        val stroke = Stroke(id = "orig", baseWidth = 4f, points = points)

        // Erase near x = 100 (point index 5) with radius 25
        val fragments = HitTester.splitStrokeByEraser(stroke, x = 100f, y = 100f, eraserRadius = 25f)

        assertEquals(2, fragments.size)
        assertTrue(fragments[0].points.all { it.x < 75f })
        assertTrue(fragments[1].points.all { it.x > 125f })
    }

    @Test
    fun lassoSelectsOnlyStrokesInsidePolygon() {
        val squareLasso = listOf(
            StrokePoint(0f, 0f),
            StrokePoint(100f, 0f),
            StrokePoint(100f, 100f),
            StrokePoint(0f, 100f)
        )
        val insideStroke = Stroke(
            id = "inside",
            points = listOf(StrokePoint(20f, 20f), StrokePoint(80f, 80f))
        )
        val outsideStroke = Stroke(
            id = "outside",
            points = listOf(StrokePoint(200f, 200f), StrokePoint(250f, 250f))
        )

        val selected = HitTester.selectStrokesInLasso(listOf(insideStroke, outsideStroke), squareLasso)
        assertEquals(setOf("inside"), selected)
    }

    @Test
    fun translateStrokeShiftsAllPoints() {
        val stroke = Stroke(points = listOf(StrokePoint(10f, 20f), StrokePoint(30f, 40f)))
        val moved = HitTester.translateStroke(stroke, dx = 15f, dy = -5f)
        assertEquals(25f, moved.points[0].x, 0.001f)
        assertEquals(15f, moved.points[0].y, 0.001f)
        assertEquals(45f, moved.points[1].x, 0.001f)
        assertEquals(35f, moved.points[1].y, 0.001f)
    }
}
