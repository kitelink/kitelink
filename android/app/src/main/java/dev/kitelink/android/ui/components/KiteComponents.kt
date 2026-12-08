package dev.kitelink.android.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Icon

// Canonical KiteLink Brand VI Tokens — Light (A3 · Solar Sweep) & Dark (B3 · Graphite Spectrum)
val KiteLightTileBg = Color(0xFFFAF8F6)
val KiteLightCyan = Color(0xFF00B8FF)
val KiteLightViolet = Color(0xFF6A42FF)
val KiteLightRose = Color(0xFFEE3F98)
val KiteLightAmber = Color(0xFFFFB02E)

val KiteDarkTileBg = Color(0xFF1C1E26)
val KiteDarkCyan = Color(0xFF2CE4FF)
val KiteDarkViolet = Color(0xFF7E5CFF)
val KiteDarkRose = Color(0xFFFF5CA8)
val KiteDarkGold = Color(0xFFFFD257)

/**
 * Native Compose Canvas rendering of the KiteLink "Option G" swallowtail kite mark:
 * - active=true, monochrome=false: canonical VI spectrum (A3 Light / B3 Dark)
 * - active=true, monochrome=true:  solid [color] two-wing swallowtail
 * - active=false:                  clean single-spine hollow outline ("Menubar off")
 */
@Composable
fun KiteMark(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    active: Boolean = true,
    monochrome: Boolean = false,
    darkTheme: Boolean = isSystemInDarkTheme(),
) {
    Canvas(modifier = modifier) {
        val side = minOf(size.width, size.height)
        val k = side / 24f
        val ox = (size.width - side) / 2f
        val oy = (size.height - side) / 2f

        translate(left = ox, top = oy) {
            scale(scaleX = k, scaleY = k, pivot = Offset.Zero) {
                if (active) {
                    val leftWing = Path().apply {
                        moveTo(18.44f, 3.95f)
                        cubicTo(13.03f, 4.44f, 7.70f, 6.45f, 3.27f, 9.94f)
                        cubicTo(6.92f, 10.06f, 9.27f, 11.37f, 9.27f, 13.01f)
                        cubicTo(9.27f, 14.57f, 4.95f, 16.70f, 1.36f, 20.39f)
                        cubicTo(3.81f, 18.67f, 5.77f, 17.93f, 6.88f, 18.46f)
                        cubicTo(7.41f, 18.75f, 6.59f, 21.13f, 5.31f, 23.51f)
                        cubicTo(7.46f, 21.79f, 8.36f, 19.98f, 8.93f, 17.85f)
                        cubicTo(10.16f, 13.83f, 13.52f, 8.83f, 18.44f, 3.95f)
                        close()
                    }
                    val rightWing = Path().apply {
                        moveTo(18.93f, 4.20f)
                        quadraticTo(19.48f, 9.65f, 19.70f, 15.27f)
                        cubicTo(15.94f, 13.67f, 12.42f, 15.23f, 9.42f, 19.04f)
                        cubicTo(11.72f, 14.37f, 15.08f, 9.20f, 18.93f, 4.20f)
                        close()
                    }

                    if (monochrome) {
                        drawPath(leftWing, color = color)
                        drawPath(rightWing, color = color)
                    } else {
                        val sweep = if (darkTheme) {
                            Brush.linearGradient(
                                0.00f to KiteDarkCyan,
                                0.34f to KiteDarkViolet,
                                0.70f to KiteDarkRose,
                                1.00f to KiteDarkGold,
                                start = Offset(2.33f, 22.77f),
                                end = Offset(18.73f, 4.73f),
                            )
                        } else {
                            Brush.linearGradient(
                                0.00f to KiteLightCyan,
                                0.32f to KiteLightViolet,
                                0.68f to KiteLightRose,
                                1.00f to KiteLightAmber,
                                start = Offset(2.33f, 22.77f),
                                end = Offset(18.73f, 4.73f),
                            )
                        }
                        drawPath(leftWing, brush = sweep)
                        drawPath(rightWing, brush = sweep)
                    }
                } else {
                    val outer = Path().apply {
                        moveTo(18.52f, 4.61f)
                        cubicTo(13.15f, 5.02f, 7.87f, 6.86f, 3.52f, 10.06f)
                        cubicTo(7.00f, 10.22f, 9.18f, 11.45f, 9.18f, 13.01f)
                        cubicTo(9.18f, 14.53f, 5.08f, 16.58f, 1.80f, 20.02f)
                        cubicTo(3.97f, 18.59f, 5.77f, 17.93f, 6.80f, 18.46f)
                        cubicTo(7.29f, 18.75f, 6.55f, 20.93f, 5.49f, 22.89f)
                        cubicTo(7.50f, 21.29f, 8.52f, 19.70f, 9.42f, 18.26f)
                        cubicTo(12.46f, 15.02f, 15.98f, 13.63f, 19.51f, 15.10f)
                        quadraticTo(19.34f, 9.86f, 18.52f, 4.61f)
                        close()
                    }
                    val spine = Path().apply {
                        moveTo(18.52f, 4.61f)
                        cubicTo(14.18f, 9.08f, 11.06f, 13.96f, 9.42f, 18.26f)
                    }
                    drawPath(
                        outer,
                        color = color.copy(alpha = 0.84f),
                        style = Stroke(width = 1.27f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                    drawPath(
                        spine,
                        color = color.copy(alpha = 0.84f),
                        style = Stroke(width = 1.19f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
            }
        }
    }
}

/**
 * Canonical KiteLink VI App Badge:
 * - Light mode (A3): Warm Porcelain #FAF8F6 tile + Solar Sweep kite
 * - Dark mode  (B3): Matte Graphite #1C1E26 tile + Graphite Spectrum kite
 */
@Composable
fun KiteAppBadge(
    modifier: Modifier = Modifier,
    darkTheme: Boolean = isSystemInDarkTheme(),
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawRect(color = if (darkTheme) KiteDarkTileBg else KiteLightTileBg)

        val side = minOf(w, h) * 0.74f
        val k = side / 24f
        translate(left = (w - side) / 2f, top = (h - side) / 2f) {
            scale(scaleX = k, scaleY = k, pivot = Offset.Zero) {
                val leftWing = Path().apply {
                    moveTo(18.44f, 3.95f)
                    cubicTo(13.03f, 4.44f, 7.70f, 6.45f, 3.27f, 9.94f)
                    cubicTo(6.92f, 10.06f, 9.27f, 11.37f, 9.27f, 13.01f)
                    cubicTo(9.27f, 14.57f, 4.95f, 16.70f, 1.36f, 20.39f)
                    cubicTo(3.81f, 18.67f, 5.77f, 17.93f, 6.88f, 18.46f)
                    cubicTo(7.41f, 18.75f, 6.59f, 21.13f, 5.31f, 23.51f)
                    cubicTo(7.46f, 21.79f, 8.36f, 19.98f, 8.93f, 17.85f)
                    cubicTo(10.16f, 13.83f, 13.52f, 8.83f, 18.44f, 3.95f)
                    close()
                }
                val rightWing = Path().apply {
                    moveTo(18.93f, 4.20f)
                    quadraticTo(19.48f, 9.65f, 19.70f, 15.27f)
                    cubicTo(15.94f, 13.67f, 12.42f, 15.23f, 9.42f, 19.04f)
                    cubicTo(11.72f, 14.37f, 15.08f, 9.20f, 18.93f, 4.20f)
                    close()
                }
                val sweep = if (darkTheme) {
                    Brush.linearGradient(
                        0.00f to KiteDarkCyan,
                        0.34f to KiteDarkViolet,
                        0.70f to KiteDarkRose,
                        1.00f to KiteDarkGold,
                        start = Offset(2.33f, 22.77f),
                        end = Offset(18.73f, 4.73f),
                    )
                } else {
                    Brush.linearGradient(
                        0.00f to KiteLightCyan,
                        0.32f to KiteLightViolet,
                        0.68f to KiteLightRose,
                        1.00f to KiteLightAmber,
                        start = Offset(2.33f, 22.77f),
                        end = Offset(18.73f, 4.73f),
                    )
                }
                drawPath(leftWing, brush = sweep)
                drawPath(rightWing, brush = sweep)
            }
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
