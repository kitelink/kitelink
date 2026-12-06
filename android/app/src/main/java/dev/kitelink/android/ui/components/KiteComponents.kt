package dev.kitelink.android.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Icon

val DawnPeach = Color(0xFFFFC2B0)
val DawnRose = Color(0xFFFF8FA8)
val DawnLilac = Color(0xFFB79CFF)
val DawnSky = Color(0xFF6F94FF)
val DawnBgTop = Color(0xFFFFF8F3)
val DawnBgBottom = Color(0xFFFFE3EC)

/**
 * Native Compose Canvas rendering of the KiteLink kite mark matching the macOS Dawn brand
 * (peach -> rose -> lilac -> sky gradient sail with crisp white crossing spars and no center ring).
 */
@Composable
fun KiteMark(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    active: Boolean = true,
    crossed: Boolean = false,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = minOf(w, h) / 24f

        translate(left = w * 0.5f, top = h * 0.48f) {
            rotate(degrees = 16f, pivot = Offset.Zero) {
                val kite = Path().apply {
                    moveTo(0f, -10.4f * s)
                    quadraticTo(4.6f * s, -7.6f * s, 8.2f * s, -2.0f * s)
                    quadraticTo(4.6f * s, 5.1f * s, 0f, 11.4f * s)
                    quadraticTo(-4.6f * s, 5.1f * s, -8.2f * s, -2.0f * s)
                    quadraticTo(-4.6f * s, -7.6f * s, 0f, -10.4f * s)
                    close()
                }
                val spars = Path().apply {
                    moveTo(0f, -10.4f * s)
                    lineTo(0f, 11.4f * s)
                    moveTo(-8.2f * s, -2.0f * s)
                    quadraticTo(0f, -3.5f * s, 8.2f * s, -2.0f * s)
                }

                if (active) {
                    val dawnSweep = Brush.linearGradient(
                        0.0f to DawnPeach,
                        0.38f to DawnRose,
                        0.68f to DawnLilac,
                        1.0f to DawnSky,
                        start = Offset(-8.2f * s, -10.4f * s),
                        end = Offset(8.2f * s, 11.4f * s),
                    )
                    drawPath(kite, brush = dawnSweep)
                    drawPath(
                        spars,
                        color = Color.White.copy(alpha = 0.94f),
                        style = Stroke(width = maxOf(1.1f, 0.95f * s), cap = StrokeCap.Round),
                    )
                } else {
                    drawPath(kite, color = color.copy(alpha = 0.14f))
                    drawPath(
                        kite,
                        color = color.copy(alpha = 0.78f),
                        style = Stroke(width = maxOf(1.4f, 1.25f * s), cap = StrokeCap.Round),
                    )
                    drawPath(
                        spars,
                        color = color.copy(alpha = 0.55f),
                        style = Stroke(width = maxOf(1.0f, 0.85f * s), cap = StrokeCap.Round),
                    )
                }
            }
        }

        if (crossed) {
            val pad = w * 0.16f
            drawLine(
                color = color,
                start = Offset(pad, h - pad),
                end = Offset(w - pad, pad),
                strokeWidth = maxOf(1.8f, h * 0.085f),
                cap = StrokeCap.Round,
            )
        }
    }
}

/**
 * Minimalist 3x3 constellation mark for Tailscale / Tailnet mesh connectivity.
 * Top row muted, middle row + bottom-center active (forming the classic Tailscale T-grid).
 */
@Composable
fun TailscaleMark(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    active: Boolean = true,
) {
    Canvas(modifier = modifier) {
        val side = minOf(size.width, size.height)
        val ox = (size.width - side) / 2f
        val oy = (size.height - side) / 2f
        val step = side / 3f
        val radius = side * 0.115f

        for (row in 0 until 3) {
            for (col in 0 until 3) {
                val isLit = (row == 1) || (row == 2 && col == 1)
                val alpha = when {
                    active && isLit -> 1.0f
                    active -> 0.28f
                    isLit -> 0.62f
                    else -> 0.20f
                }
                drawCircle(
                    color = color.copy(alpha = alpha),
                    radius = radius,
                    center = Offset(
                        x = ox + step * (col + 0.5f),
                        y = oy + step * (row + 0.5f),
                    ),
                )
            }
        }
    }
}

/**
 * Official Material 3 Switch with a crisp checkmark icon inside the thumb when checked.
 */
@Composable
fun KiteSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        thumbContent = if (checked) {
            {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize),
                )
            }
        } else {
            null
        },
    )
}

/**
 * Pixel Android 16/17 Material 3 Expressive segmented settings card item shape:
 * outer corners are 24.dp, inner corners between grouped items are 4.dp.
 */
fun segmentedItemShape(index: Int, count: Int, outer: Dp = 24.dp, inner: Dp = 4.dp): RoundedCornerShape {
    return when {
        count <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
        index == count - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
        else -> RoundedCornerShape(inner)
    }
}

@Composable
fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 16.dp, top = 20.dp, bottom = 8.dp),
    )
}

@Composable
fun ExpressiveSettingsGroup(
    items: List<@Composable () -> Unit>,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        items.forEachIndexed { index, itemContent ->
            Surface(
                shape = segmentedItemShape(index, items.size),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                itemContent()
            }
        }
    }
}

/**
 * Material 3 ModalBottomSheet for editing global or per-profile YAML overrides with mihomo -t validation.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverrideEditorSheet(
    title: String,
    initialYaml: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val template = remember(initialYaml) {
        if (initialYaml.trim().isEmpty()) {
            "# KiteLink YAML override (Clash Verge Rev merge syntax)\n" +
                "# prepend-rules:\n" +
                "#   - DOMAIN-SUFFIX,example.com,DIRECT\n"
        } else {
            initialYaml
        }
    }
    var text by remember(template) { mutableStateOf(template) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            val hasContent = text.lineSequence()
                                .map { it.trim() }
                                .any { it.isNotEmpty() && !it.startsWith("#") }
                            onSave(if (hasContent) text else "")
                        },
                    ) {
                        Text("Validate & Save")
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp),
                textStyle = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                ),
                shape = MaterialTheme.shapes.medium,
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}
