package app.homemanager.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.homemanager.R
import app.homemanager.ui.theme.HomeTheme
import app.homemanager.ui.theme.Radius
import kotlin.math.roundToInt

/** Signatures are SVG path data on a 300×120 box, exactly as the web app stores them. */
const val SIG_W = 300f
const val SIG_H = 120f

/** Draw a signature with a finger (port of components/SignaturePad.tsx). [value] is the SVG path data. */
@Composable
fun SignaturePad(label: String, value: String?, onChange: (String?) -> Unit) {
    var path by remember { mutableStateOf(value.orEmpty()) }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = HomeTheme.colors.muted, modifier = Modifier.weight(1f))
            TextButton(onClick = {
                path = ""
                onChange(null)
            }) { Text(stringResource(R.string.clearSignature)) }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(RoundedCornerShape(Radius.card))
                .border(1.dp, HomeTheme.colors.lineStrong, RoundedCornerShape(Radius.card))
                .background(Color.White)
                .pointerInput(Unit) {
                    fun box(o: Offset): String {
                        val x = (o.x / size.width * SIG_W * 10).roundToInt() / 10.0
                        val y = (o.y / size.height * SIG_H * 10).roundToInt() / 10.0
                        return "${trim(x)} ${trim(y)}"
                    }
                    detectDragGestures(
                        onDragStart = { o -> path = "$path M${box(o)}".trim() },
                        onDragEnd = { onChange(path.trim().ifEmpty { null }) },
                        onDragCancel = { onChange(path.trim().ifEmpty { null }) },
                    ) { change, _ ->
                        change.consume()
                        path = "$path L${box(change.position)}"
                    }
                },
        ) {
            SignatureDrawing(path, Modifier.fillMaxSize())
            if (path.isEmpty()) {
                Text(
                    stringResource(R.string.signHere),
                    color = Color(0xFF8A8A8A),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp),
                )
            }
        }
    }
}

/** Renders stored signature path data scaled to the available box. */
@Composable
fun SignatureDrawing(path: String, modifier: Modifier = Modifier) {
    val parsed = remember(path) {
        try {
            if (path.isBlank()) null else PathParser().parsePathString(path).toPath()
        } catch (_: Exception) {
            null
        }
    }
    Canvas(modifier) {
        val p = parsed ?: return@Canvas
        scale(size.width / SIG_W, size.height / SIG_H, pivot = Offset.Zero) {
            drawPath(p, Color(0xFF111111), style = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** 12.0 → "12", 12.5 → "12.5" (JavaScript number formatting). */
private fun trim(v: Double): String = if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()
