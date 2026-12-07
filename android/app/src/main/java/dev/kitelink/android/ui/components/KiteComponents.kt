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
        val side = minOf(size.width, size.height) * 0.94f
        val k = side / 24f
        val ox = (size.width - side) / 2f
        val oy = (size.height - side) / 2f

        translate(left = ox, top = oy) {
            scale(scaleX = k, scaleY = k, pivot = Offset.Zero) {
                if (active) {
                    val leftWing = Path().apply {
                        moveTo(21.65f, 0.05f)
                        cubicTo(15.05f, 0.65f, 8.55f, 3.10f, 3.15f, 7.35f)
                        cubicTo(7.60f, 7.50f, 10.46f, 9.10f, 10.46f, 11.10f)
                        cubicTo(10.46f, 13.00f, 5.20f, 15.60f, 0.82f, 20.10f)
                        cubicTo(3.80f, 18.00f, 6.20f, 17.10f, 7.55f, 17.75f)
                        cubicTo(8.20f, 18.10f, 7.20f, 21.00f, 5.64f, 23.90f)
                        cubicTo(8.25f, 21.80f, 9.35f, 19.60f, 10.05f, 17.00f)
                        cubicTo(11.55f, 12.10f, 15.65f, 6.00f, 21.65f, 0.05f)
                        close()
                    }
                    val rightWing = Path().apply {
                        moveTo(22.25f, 0.35f)
                        quadraticTo(22.92f, 7.00f, 23.18f, 13.85f)
                        cubicTo(18.60f, 11.90f, 14.30f, 13.80f, 10.65f, 18.45f)
                        cubicTo(13.45f, 12.75f, 17.55f, 6.45f, 22.25f, 0.35f)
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
                                start = Offset(2f, 23f),
                                end = Offset(22f, 1f),
                            )
                        } else {
                            Brush.linearGradient(
                                0.00f to KiteLightCyan,
                                0.32f to KiteLightViolet,
                                0.68f to KiteLightRose,
                                1.00f to KiteLightAmber,
                                start = Offset(2f, 23f),
                                end = Offset(22f, 1f),
                            )
                        }
                        drawPath(leftWing, brush = sweep)
                        drawPath(rightWing, brush = sweep)
                    }
                } else {
                    val outer = Path().apply {
                        moveTo(21.75f, 0.85f)
                        cubicTo(15.20f, 1.35f, 8.75f, 3.60f, 3.45f, 7.50f)
                        cubicTo(7.70f, 7.70f, 10.35f, 9.20f, 10.35f, 11.10f)
                        cubicTo(10.35f, 12.95f, 5.35f, 15.45f, 1.35f, 19.65f)
                        cubicTo(4.00f, 17.90f, 6.20f, 17.10f, 7.45f, 17.75f)
                        cubicTo(8.05f, 18.10f, 7.15f, 20.75f, 5.85f, 23.15f)
                        cubicTo(8.30f, 21.20f, 9.55f, 19.25f, 10.65f, 17.50f)
                        cubicTo(14.35f, 13.55f, 18.65f, 11.85f, 22.95f, 13.65f)
                        quadraticTo(22.75f, 7.25f, 21.75f, 0.85f)
                        close()
                    }
                    val spine = Path().apply {
                        moveTo(21.75f, 0.85f)
                        cubicTo(16.45f, 6.30f, 12.65f, 12.25f, 10.65f, 17.50f)
                    }
                    drawPath(
                        outer,
                        color = color.copy(alpha = 0.84f),
                        style = Stroke(width = 1.55f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                    drawPath(
                        spine,
                        color = color.copy(alpha = 0.84f),
                        style = Stroke(width = 1.45f, cap = StrokeCap.Round, join = StrokeJoin.Round),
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

        val side = minOf(w, h) * 0.60f
        val k = side / 24f
        translate(left = (w - side) / 2f - w * 0.015f, top = (h - side) / 2f + h * 0.02f) {
            scale(scaleX = k, scaleY = k, pivot = Offset.Zero) {
                val leftWing = Path().apply {
                    moveTo(21.65f, 0.05f)
                    cubicTo(15.05f, 0.65f, 8.55f, 3.10f, 3.15f, 7.35f)
                    cubicTo(7.60f, 7.50f, 10.46f, 9.10f, 10.46f, 11.10f)
                    cubicTo(10.46f, 13.00f, 5.20f, 15.60f, 0.82f, 20.10f)
                    cubicTo(3.80f, 18.00f, 6.20f, 17.10f, 7.55f, 17.75f)
                    cubicTo(8.20f, 18.10f, 7.20f, 21.00f, 5.64f, 23.90f)
                    cubicTo(8.25f, 21.80f, 9.35f, 19.60f, 10.05f, 17.00f)
                    cubicTo(11.55f, 12.10f, 15.65f, 6.00f, 21.65f, 0.05f)
                    close()
                }
                val rightWing = Path().apply {
                    moveTo(22.25f, 0.35f)
                    quadraticTo(22.92f, 7.00f, 23.18f, 13.85f)
                    cubicTo(18.60f, 11.90f, 14.30f, 13.80f, 10.65f, 18.45f)
                    cubicTo(13.45f, 12.75f, 17.55f, 6.45f, 22.25f, 0.35f)
                    close()
                }
                val sweep = if (darkTheme) {
                    Brush.linearGradient(
                        0.00f to KiteDarkCyan,
                        0.34f to KiteDarkViolet,
                        0.70f to KiteDarkRose,
                        1.00f to KiteDarkGold,
                        start = Offset(2f, 23f),
                        end = Offset(22f, 1f),
                    )
                } else {
                    Brush.linearGradient(
                        0.00f to KiteLightCyan,
                        0.32f to KiteLightViolet,
                        0.68f to KiteLightRose,
                        1.00f to KiteLightAmber,
                        start = Offset(2f, 23f),
                        end = Offset(22f, 1f),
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
