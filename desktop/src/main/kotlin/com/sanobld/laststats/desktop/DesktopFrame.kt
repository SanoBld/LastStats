package com.sanobld.laststats.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.FilterNone
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.awt.Cursor
import java.awt.Frame
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.awt.event.WindowStateListener
import java.awt.MouseInfo
import java.awt.Point
import java.awt.Rectangle
import java.awt.Toolkit
import kotlin.math.max

/**
 * Linux gets a title bar drawn with the app theme (window managers differ too much to colour theirs).
 * Windows keeps its native frame, painted with the theme (see [WindowsChrome]); macOS keeps its own.
 */
internal val isFramelessOs: Boolean = System.getProperty("os.name").lowercase().contains("linux")

/**
 * Title bar and resize edges for a window without the system frame.
 * Put it inside the app theme so the colours follow Material You, Nothing OS and the OLED theme.
 */
@Composable
internal fun FrameWindowScope.DesktopFrame(state: WindowState, onClose: () -> Unit, content: @Composable () -> Unit) {
    // Maximized as Compose sees it, or as the window manager made it (keyboard shortcut, snap, double click
    // handled by the system): either way the resize edges must go, or the cursor offers to resize a full window
    var awtMaximized by remember { mutableStateOf(false) }
    val floating = remember { Rectangle() }
    DisposableEffect(window) {
        val w = window
        fun check() {
            val ext = (w.extendedState and Frame.MAXIMIZED_BOTH) == Frame.MAXIMIZED_BOTH
            val mb = w.maximizedBounds
            val fills = mb != null && w.bounds == mb
            awtMaximized = ext || fills
            if (!awtMaximized) floating.bounds = w.bounds
        }
        val stateListener = WindowStateListener { check() }
        val sizeListener = object : ComponentAdapter() {
            override fun componentResized(e: ComponentEvent?) = check()
            override fun componentMoved(e: ComponentEvent?) = check()
        }
        w.addWindowStateListener(stateListener)
        w.addComponentListener(sizeListener)
        check()
        onDispose {
            w.removeWindowStateListener(stateListener)
            w.removeComponentListener(sizeListener)
        }
    }
    val maximized = state.placement == WindowPlacement.Maximized || awtMaximized

    // A window without frame would cover the taskbar when maximized: limit it to the usable screen area
    LaunchedEffect(Unit) {
        try {
            val gc = window.graphicsConfiguration
            if (gc != null) {
                val screen = gc.bounds
                val insets = Toolkit.getDefaultToolkit().getScreenInsets(gc)
                window.maximizedBounds = Rectangle(
                    screen.x + insets.left,
                    screen.y + insets.top,
                    screen.width - insets.left - insets.right,
                    screen.height - insets.top - insets.bottom,
                )
            }
        } catch (_: Exception) {
        }
    }

    val toggleMaximize = {
        if (maximized) {
            state.placement = WindowPlacement.Floating
            window.extendedState = Frame.NORMAL
        } else {
            state.placement = WindowPlacement.Maximized
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            TitleBar(
                maximized, toggleMaximize, { state.isMinimized = true }, onClose,
                onRestoreForDrag = {
                    // Dragging a maximized window restores it under the pointer, as on every desktop
                    state.placement = WindowPlacement.Floating
                    window.extendedState = Frame.NORMAL
                    floating.width.takeIf { it > 0 }?.let { fw -> floating.height to fw }
                },
            )
            Box(Modifier.weight(1f).fillMaxWidth()) { content() }
        }
        if (!maximized) ResizeEdges()
    }
}

@Composable
private fun FrameWindowScope.TitleBar(
    maximized: Boolean,
    onToggle: () -> Unit,
    onMinimize: () -> Unit,
    onClose: () -> Unit,
    /** Restores a maximized window; gives back its (height, width) before maximizing, if known. */
    onRestoreForDrag: () -> Pair<Int, Int>?,
) {
    val win = window
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().height(36.dp).background(scheme.surfaceContainer),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Drag region and app name. A double click maximizes or restores
        // Own drag instead of WindowDraggableArea: a maximized window is restored first, under the pointer
        val grab = remember { Point() }
        Box(
            Modifier.weight(1f).fillMaxHeight().pointerInput(maximized) {
                detectDragGestures(
                    onDragStart = {
                        val p = MouseInfo.getPointerInfo().location
                        if (maximized) {
                            val relX = (p.x - win.x).toFloat() / win.width.coerceAtLeast(1)
                            val size = onRestoreForDrag()
                            val w = size?.second ?: (win.width * 0.7f).toInt()
                            val h = size?.first ?: (win.height * 0.8f).toInt()
                            val x = p.x - (w * relX).toInt()
                            val y = p.y - 18
                            win.setBounds(x, y, w, h)
                        }
                        grab.setLocation(p.x - win.x, p.y - win.y)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val p = MouseInfo.getPointerInfo().location
                        win.setLocation(p.x - grab.x, p.y - grab.y)
                    },
                )
            },
        ) {
            Row(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) { detectTapGestures(onDoubleTap = { onToggle() }) }
                    .padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                com.sanobld.laststats.ui.components.AppMark(18.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    "LastStats",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        CaptionButton(Icons.Rounded.Remove, 15.dp, false, onMinimize)
        CaptionButton(
            if (maximized) Icons.Rounded.FilterNone else Icons.Rounded.CropSquare,
            if (maximized) 13.dp else 14.dp,
            false,
            onToggle,
        )
        CaptionButton(Icons.Rounded.Close, 15.dp, true, onClose)
    }
}

@Composable
private fun CaptionButton(icon: ImageVector, iconSize: Dp, isClose: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val hover by source.collectIsHoveredAsState()
    val bg = when {
        !hover -> Color.Transparent
        isClose -> Color(0xFFE81123)
        else -> scheme.onSurface.copy(alpha = 0.08f)
    }
    val tint = if (hover && isClose) Color.White else scheme.onSurfaceVariant
    Box(
        Modifier
            .width(46.dp)
            .height(36.dp)
            .background(bg)
            .hoverable(source)
            .clickable(interactionSource = source, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
    }
}

/** Invisible handles on the four edges and four corners, because a window without frame cannot be resized by default. */
@Composable
private fun FrameWindowScope.ResizeEdges() {
    val edge = 5.dp
    val corner = 10.dp
    Box(Modifier.fillMaxSize()) {
        Handle(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(edge), Cursor.N_RESIZE_CURSOR, top = true)
        Handle(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(edge), Cursor.S_RESIZE_CURSOR, bottom = true)
        Handle(Modifier.align(Alignment.CenterStart).fillMaxHeight().width(edge), Cursor.W_RESIZE_CURSOR, left = true)
        Handle(Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(edge), Cursor.E_RESIZE_CURSOR, right = true)
        Handle(Modifier.align(Alignment.TopStart).size(corner), Cursor.NW_RESIZE_CURSOR, top = true, left = true)
        Handle(Modifier.align(Alignment.TopEnd).size(corner), Cursor.NE_RESIZE_CURSOR, top = true, right = true)
        Handle(Modifier.align(Alignment.BottomStart).size(corner), Cursor.SW_RESIZE_CURSOR, bottom = true, left = true)
        Handle(Modifier.align(Alignment.BottomEnd).size(corner), Cursor.SE_RESIZE_CURSOR, bottom = true, right = true)
    }
}

@Composable
private fun FrameWindowScope.Handle(
    modifier: Modifier,
    cursor: Int,
    left: Boolean = false,
    right: Boolean = false,
    top: Boolean = false,
    bottom: Boolean = false,
) {
    val win = window
    val drag = remember { DragStart() }
    Box(
        modifier
            .pointerHoverIcon(PointerIcon(Cursor.getPredefinedCursor(cursor)))
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = {
                        drag.mouse = MouseInfo.getPointerInfo().location
                        drag.bounds = win.bounds
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        // Screen position is used so the window moving under the pointer does not shake the drag
                        val p = MouseInfo.getPointerInfo().location
                        val dx = p.x - drag.mouse.x
                        val dy = p.y - drag.mouse.y
                        val min = win.minimumSize
                        var x = drag.bounds.x
                        var y = drag.bounds.y
                        var w = drag.bounds.width
                        var h = drag.bounds.height
                        if (right) w = max(min.width, drag.bounds.width + dx)
                        if (bottom) h = max(min.height, drag.bounds.height + dy)
                        if (left) {
                            w = max(min.width, drag.bounds.width - dx)
                            x = drag.bounds.x + drag.bounds.width - w
                        }
                        if (top) {
                            h = max(min.height, drag.bounds.height - dy)
                            y = drag.bounds.y + drag.bounds.height - h
                        }
                        win.setBounds(x, y, w, h)
                    },
                )
            },
    )
}

/** Where the pointer and the window were when a resize drag began. */
private class DragStart {
    var mouse: Point = Point(0, 0)
    var bounds: Rectangle = Rectangle()
}
