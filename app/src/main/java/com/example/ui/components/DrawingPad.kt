package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import org.json.JSONArray
import org.json.JSONObject

data class DrawingLine(
    val points: List<Offset>,
    val color: Color,
    val strokeWidth: Float = 8f
)

object DrawingSerializer {
    fun serialize(lines: List<DrawingLine>): String {
        val jsonArray = JSONArray()
        for (line in lines) {
            val lineObj = JSONObject()
            // Convert Color to Long to preserve unsigned values
            lineObj.put("color", line.color.value.toLong())
            lineObj.put("width", line.strokeWidth)
            val pointsStr = java.lang.StringBuilder()
            for (p in line.points) {
                pointsStr.append(p.x).append(",").append(p.y).append(";")
            }
            if (pointsStr.isNotEmpty()) {
                pointsStr.setLength(pointsStr.length - 1) // trim trailing semicolon
            }
            lineObj.put("points", pointsStr.toString())
            jsonArray.put(lineObj)
        }
        return jsonArray.toString()
    }

    fun deserialize(content: String): List<DrawingLine> {
        val result = mutableListOf<DrawingLine>()
        try {
            val jsonArray = JSONArray(content)
            for (i in 0 until jsonArray.length()) {
                val lineObj = jsonArray.getJSONObject(i)
                val colorVal = lineObj.getLong("color")
                val strokeW = lineObj.optDouble("width", 8.0).toFloat()
                val pointsStr = lineObj.getString("points")
                val points = mutableListOf<Offset>()
                if (pointsStr.isNotEmpty()) {
                    val split = pointsStr.split(";")
                    for (pts in split) {
                        val coords = pts.split(",")
                        if (coords.size == 2) {
                            val x = coords[0].toFloatOrNull() ?: 0f
                            val y = coords[1].toFloatOrNull() ?: 0f
                            points.add(Offset(x, y))
                        }
                    }
                }
                result.add(DrawingLine(points, Color(colorVal.toULong()), strokeW))
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return result
    }
}

@Composable
fun DrawingPadDialog(
    onDismissRequest: () -> Unit,
    onSendDrawing: (String) -> Unit
) {
    var lines by remember { mutableStateOf(emptyList<DrawingLine>()) }
    var currentLinePoints by remember { mutableStateOf(emptyList<Offset>()) }
    var selectedColor by remember { mutableStateOf(Color.Black) }
    var selectedStrokeWidth by remember { mutableStateOf(8f) }

    val colors = listOf(
        Color.Black,
        Color(0xFFE53935), // Red
        Color(0xFF1E88E5), // Blue
        Color(0xFF43A047), // Green
        Color(0xFFFDD835), // Yellow
        Color(0xFF8E24AA)  // Purple
    )

    Dialog(onDismissRequest = onDismissRequest) {
        Card(
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("drawing_pad_dialog"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Sketch a Message",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(onClick = onDismissRequest) {
                        Icon(Icons.Default.Clear, contentDescription = "Close Drawing Pad")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Drawing Canvas container
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFFFAFAFA))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    currentLinePoints = listOf(offset)
                                },
                                onDragEnd = {
                                    if (currentLinePoints.isNotEmpty()) {
                                        lines = lines + DrawingLine(currentLinePoints, selectedColor, selectedStrokeWidth)
                                        currentLinePoints = emptyList()
                                    }
                                },
                                onDragCancel = {
                                    currentLinePoints = emptyList()
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    currentLinePoints = currentLinePoints + change.position
                                }
                            )
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Draw historic permanent paths
                        for (line in lines) {
                            for (i in 0 until line.points.size - 1) {
                                drawLine(
                                    color = line.color,
                                    start = line.points[i],
                                    end = line.points[i + 1],
                                    strokeWidth = line.strokeWidth,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                        // Draw current active line path
                        for (i in 0 until currentLinePoints.size - 1) {
                            drawLine(
                                color = selectedColor,
                                start = currentLinePoints[i],
                                end = currentLinePoints[i + 1],
                                strokeWidth = selectedStrokeWidth,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Brush Tools Palette & Settings
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Color Palette
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        colors.forEach { color ->
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(
                                        width = if (selectedColor == color) 2.dp else 0.dp,
                                        color = if (selectedColor == color) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .pointerInput(color) {
                                        detectDragGestures(onDrag = { _, _ -> }) // Dummy for gestures if needed, actually standard clickable is clean
                                    }
                                    .aspectRatio(1f)
                            ) {
                                Button(
                                    onClick = { selectedColor = color },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                                    contentPadding = PaddingValues(0.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {}
                            }
                        }
                    }

                    // Undo & Clear
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = {
                                if (lines.isNotEmpty()) {
                                    lines = lines.dropLast(1)
                                }
                            },
                            enabled = lines.isNotEmpty()
                        ) {
                            Icon(Icons.Default.Undo, contentDescription = "Undo stroke")
                        }
                        IconButton(
                            onClick = {
                                lines = emptyList()
                                currentLinePoints = emptyList()
                            },
                            enabled = lines.isNotEmpty()
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Clear all strokes")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Sending control buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismissRequest,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            if (lines.isNotEmpty()) {
                                val payload = DrawingSerializer.serialize(lines)
                                onSendDrawing(payload)
                            }
                        },
                        enabled = lines.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("send_drawing_button")
                    ) {
                        Text("Send Sketch")
                    }
                }
            }
        }
    }
}

// Compact scale preview inside the chat message list
@Composable
fun DrawingPreview(
    serializedData: String,
    modifier: Modifier = Modifier,
    height: androidx.compose.ui.unit.Dp = 160.dp,
    strokeColorOverride: Color? = null
) {
    val lines = remember(serializedData) { DrawingSerializer.deserialize(serializedData) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFFFDFCFA))
            .border(1.dp, Color(0xFFEEEAE0), RoundedCornerShape(8.dp))
            .padding(4.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (lines.isEmpty()) return@Canvas

            // Find bounds of sketch lines to dynamically center and scale the preview
            var minX = Float.MAX_VALUE
            var maxX = Float.MIN_VALUE
            var minY = Float.MAX_VALUE
            var maxY = Float.MIN_VALUE

            for (line in lines) {
                for (p in line.points) {
                    if (p.x < minX) minX = p.x
                    if (p.x > maxX) maxX = p.x
                    if (p.y < minY) minY = p.y
                    if (p.y > maxY) maxY = p.y
                }
            }

            val padding = 16f
            val contentWidth = maxX - minX
            val contentHeight = maxY - minY

            val scale = if (contentWidth > 0 && contentHeight > 0) {
                val scaleX = (size.width - padding * 2) / contentWidth
                val scaleY = (size.height - padding * 2) / contentHeight
                Math.min(scaleX, scaleY)
            } else {
                1f
            }

            val dx = padding + (size.width - padding * 2 - contentWidth * scale) / 2f - minX * scale
            val dy = padding + (size.height - padding * 2 - contentHeight * scale) / 2f - minY * scale

            for (line in lines) {
                if (line.points.size < 2) continue
                for (i in 0 until line.points.size - 1) {
                    val p1 = line.points[i]
                    val p2 = line.points[i + 1]

                    drawLine(
                        color = strokeColorOverride ?: line.color,
                        start = Offset(p1.x * scale + dx, p1.y * scale + dy),
                        end = Offset(p2.x * scale + dx, p2.y * scale + dy),
                        strokeWidth = line.strokeWidth * Math.max(0.5f, scale * 0.7f),
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}
