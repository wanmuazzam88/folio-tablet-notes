package com.folio.notes

import com.folio.notes.canvas.ShapeGeometry
import com.folio.notes.canvas.ShapeHandleKind
import com.folio.notes.model.ShapeAnnotation
import com.folio.notes.model.ShapeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShapeGeometryTest {

    @Test
    fun linearShapeProvidesStartEndAndOrangeControlHandle() {
        val line = ShapeAnnotation(
            type = ShapeType.ARROW,
            startX = 100f,
            startY = 200f,
            endX = 300f,
            endY = 200f,
            controlParam = 0.5f
        )
        val handles = ShapeGeometry.handlesFor(line)
        assertEquals(3, handles.size)
        val ctrl = handles.first { it.kind == ShapeHandleKind.CONTROL }
        assertTrue(ctrl.isControlHandle)
        assertEquals(200f, ctrl.x, 0.01f)
        assertEquals(200f, ctrl.y, 0.01f)

        // Dragging control handle up bows the line/arrow
        val bowed = ShapeGeometry.applyHandleDrag(line, ShapeHandleKind.CONTROL, 200f, 280f)
        assertTrue(bowed.controlParam > 0.7f)
    }

    @Test
    fun parabolaControlHandleFlipsVertexUpAndDown() {
        val parabola = ShapeAnnotation(
            type = ShapeType.PARABOLA,
            startX = 100f,
            startY = 100f,
            endX = 300f,
            endY = 300f,
            controlParam = 0.85f
        )
        val ctrl = ShapeGeometry.handlesFor(parabola).first { it.kind == ShapeHandleKind.CONTROL }
        assertEquals(200f, ctrl.x, 0.01f)
        assertEquals(270f, ctrl.y, 0.01f)

        val inverted = ShapeGeometry.applyHandleDrag(parabola, ShapeHandleKind.CONTROL, 200f, 120f)
        assertTrue(inverted.controlParam < 0.2f)
    }

    @Test
    fun cornerDragResizesWithMinimumSizeGuard() {
        val cube = ShapeAnnotation(
            type = ShapeType.CUBE,
            startX = 100f,
            startY = 100f,
            endX = 240f,
            endY = 240f
        )
        val resized = ShapeGeometry.applyHandleDrag(cube, ShapeHandleKind.BOTTOM_RIGHT, 105f, 105f)
        assertTrue(resized.width >= 24f)
        assertTrue(resized.height >= 24f)
    }

    @Test
    fun hitTestAndTranslateWorkAccurately() {
        val axes = ShapeAnnotation(
            type = ShapeType.AXES_2D,
            startX = 100f,
            startY = 100f,
            endX = 300f,
            endY = 300f
        )
        assertTrue(ShapeGeometry.hitTestShape(axes, 200f, 200f, tolerance = 10f))
        assertFalse(ShapeGeometry.hitTestShape(axes, 450f, 450f, tolerance = 10f))

        val moved = ShapeGeometry.translateShape(axes, 40f, -20f)
        assertEquals(140f, moved.startX, 0.01f)
        assertEquals(80f, moved.startY, 0.01f)
        assertNotNull(ShapeGeometry.hitTestHandle(moved, 140f, 80f, hitRadius = 15f))
    }
}
