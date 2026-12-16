package com.velo.spend.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CallReceived
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.AttachMoney
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.CreditScore
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.FamilyRestroom
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalAtm
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.ui.graphics.lerp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.velo.spend.R
import com.velo.spend.data.util.CurrencyRegistry
import com.velo.spend.ui.theme.LocalVeloTheme
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.roundToLong

fun formatMoney(amount: Long, currency: String = "VND", hide: Boolean = false, showSign: Boolean = false): String {
    if (hide) return "••••••"
    val spec = CurrencyRegistry.get(currency)
    val sign = when {
        amount < 0L -> "-"
        showSign && amount > 0L -> "+"
        else -> ""
    }
    val numStr = formatNumberOnly(abs(amount), currency = currency, hide = false, showSign = false)
    return if (spec.symbolAfter) {
        "$sign$numStr ${spec.symbol}"
    } else {
        "$sign${spec.symbol}$numStr"
    }
}

fun currencySymbol(currency: String): String = CurrencyRegistry.get(currency).symbol

fun formatNumberOnly(
    amount: Long,
    hide: Boolean = false,
    showSign: Boolean = false,
    currency: String = "VND"
): String {
    if (hide) return "••••••"
    val spec = CurrencyRegistry.get(currency)
    val nf = NumberFormat.getNumberInstance(Locale.US)
    val sign = when {
        amount < 0L -> "-"
        showSign && amount > 0L -> "+"
        else -> ""
    }
    val absVal = abs(amount)
    return if (spec.decimals == 2) {
        val whole = absVal / 100L
        val frac = absVal % 100L
        "$sign${nf.format(whole)}.${frac.toString().padStart(2, '0')}"
    } else {
        "$sign${nf.format(absVal)}"
    }
}

fun formatCompactMoney(amount: Long, currency: String = "VND"): String {
    val spec = CurrencyRegistry.get(currency)
    val sign = if (amount < 0L) "-" else ""
    val prefix = if (spec.code == "VND" || spec.symbolAfter) "" else spec.symbol
    val major = abs(amount).toDouble() / spec.scale.toDouble()
    return when {
        major >= 1_000_000_000.0 -> "${sign}${prefix}${String.format(Locale.US, "%.1fB", major / 1_000_000_000.0)}"
        major >= 1_000_000.0 -> "${sign}${prefix}${String.format(Locale.US, "%.1fM", major / 1_000_000.0)}"
        major >= 1_000.0 -> {
            if (spec.decimals == 0) {
                "${sign}${prefix}${(major / 1_000.0).toLong()}k"
            } else {
                val kStr = String.format(Locale.US, "%.1f", major / 1_000.0).removeSuffix(".0")
                "${sign}${prefix}${kStr}k"
            }
        }
        else -> {
            if (spec.decimals == 2 && abs(amount) % 100L != 0L) {
                "${sign}${prefix}${String.format(Locale.US, "%.2f", major)}"
            } else {
                "${sign}${prefix}${major.toLong()}"
            }
        }
    }
}

fun formatCompactVnd(amount: Long): String = formatCompactMoney(amount, "VND")

/** Crisp thin-stroke outlined category glyphs (ditching generic filled Material icons). */
fun iconForKey(key: String): ImageVector = when (key.lowercase()) {
    "restaurant" -> Icons.Outlined.Restaurant
    "bolt" -> Icons.Outlined.Bolt
    "shopping_bag" -> Icons.Outlined.ShoppingBag
    "sports_esports" -> Icons.Outlined.SportsEsports
    "send" -> Icons.AutoMirrored.Outlined.Send
    "phone_android" -> Icons.Outlined.PhoneAndroid
    "card_giftcard" -> Icons.Outlined.CardGiftcard
    "directions_car" -> Icons.Outlined.DirectionsCar
    "home" -> Icons.Outlined.Home
    "more_horiz" -> Icons.Outlined.MoreHoriz
    "wifi" -> Icons.Outlined.Wifi
    "family_restroom" -> Icons.Outlined.FamilyRestroom
    "subscriptions" -> Icons.Outlined.Autorenew
    "streaming" -> Icons.Outlined.Subscriptions
    "apartment" -> Icons.Outlined.Apartment
    "credit_score" -> Icons.Outlined.CreditScore
    "build" -> Icons.Outlined.Build
    "celebration" -> Icons.Outlined.Celebration
    "face", "spa", "personal_care" -> Icons.Outlined.Spa
    "receipt_long" -> Icons.AutoMirrored.Outlined.ReceiptLong
    "atm", "fee" -> Icons.Outlined.LocalAtm
    "checkroom" -> Icons.Outlined.Checkroom
    "fitness_center" -> Icons.Outlined.FitnessCenter
    "school" -> Icons.Outlined.School
    "flight" -> Icons.Outlined.Flight
    "payments" -> Icons.Outlined.Payments
    "call_received" -> Icons.AutoMirrored.Outlined.CallReceived
    "attach_money" -> Icons.Outlined.AttachMoney
    "emoji_events" -> Icons.Outlined.EmojiEvents
    "trending_up" -> Icons.AutoMirrored.Outlined.TrendingUp
    "bank" -> Icons.Outlined.AccountBalance
    "card" -> Icons.Outlined.CreditCard
    "savings" -> Icons.Outlined.Savings
    "reserve", "shield" -> Icons.Outlined.Shield
    "term", "lock" -> Icons.Outlined.Lock
    "transfer" -> Icons.Outlined.SwapHoriz
    "wallet" -> Icons.Outlined.AccountBalanceWallet
    else -> Icons.Outlined.Receipt
}

/**
 * Signature 2D Velo brand mark.
 * - When [useAppTheme] is false (default, used in Preferences -> App Icon picker), renders the
 *   exact literal launcher icon palette for [iconKey].
 * - When [useAppTheme] is true (used in the Home tab header), adapts the palette cleanly to the
 *   active in-app Velo theme while keeping the chosen mark geometry.
 */
@Composable
fun VeloBrandMark(
    size: Dp = 28.dp,
    iconKey: String = "wallet",
    useAppTheme: Boolean = false,
    modifier: Modifier = Modifier
) {
    val theme = LocalVeloTheme.current
    val isIvoryLiteral = iconKey == "wallet_ivory" || iconKey == "velo_v_ivory"
    val bgColor = if (useAppTheme) {
        if (theme.isDark) theme.elevatedSurface else MaterialTheme.colorScheme.surface
    } else {
        if (isIvoryLiteral) Color(0xFFF4EFE6) else Color(0xFF16181D)
    }
    val fgColor = if (useAppTheme) {
        MaterialTheme.colorScheme.onSurface
    } else {
        if (isIvoryLiteral) Color(0xFF17181C) else Color(0xFFF6F4EF)
    }
    val accentColor = if (useAppTheme) {
        if (theme.isDark) MaterialTheme.colorScheme.primary else theme.incomeColor
    } else {
        if (isIvoryLiteral) Color(0xFF1F8A5B) else Color(0xFF2BB67D)
    }
    val borderColor = if (useAppTheme) {
        theme.hairline
    } else if (isIvoryLiteral) {
        Color(0xFFD6CEC2)
    } else {
        null
    }
    val shape = RoundedCornerShape(size * 0.28f)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(bgColor)
            .then(
                if (borderColor != null) Modifier.border(0.75.dp, borderColor, shape)
                else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val s = w / 108f // 108-unit adaptive icon coordinate space
            when (iconKey) {
                "velo_v", "velo_v_ivory" -> {
                    // Ascending emerald wing
                    val rightWing = Path().apply {
                        moveTo(54.5f * s, 80f * s)
                        lineTo(82f * s, 28f * s)
                        lineTo(68f * s, 28f * s)
                        lineTo(48f * s, 63f * s)
                        close()
                    }
                    drawPath(rightWing, color = accentColor)
                    // Descending primary wing
                    val leftWing = Path().apply {
                        moveTo(26f * s, 28f * s)
                        lineTo(52.5f * s, 80f * s)
                        lineTo(61f * s, 68f * s)
                        lineTo(41f * s, 28f * s)
                        close()
                    }
                    drawPath(leftWing, color = fgColor)
                }
                "velo_2d" -> {
                    val stroke = (7.4f * s).coerceAtLeast(1.8f)
                    val r = 26f * s
                    val topLeft = Offset(54f * s - r, 54f * s - r)
                    val arcSize = Size(r * 2f, r * 2f)
                    drawArc(
                        color = fgColor,
                        startAngle = 178f,
                        sweepAngle = 148f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = fgColor.copy(alpha = 0.58f),
                        startAngle = -2f,
                        sweepAngle = 148f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                    drawCircle(
                        color = fgColor,
                        radius = 5.4f * s,
                        center = Offset(54f * s, 54f * s)
                    )
                }
                else -> {
                    // Minimal Wallet ("wallet" & "wallet_ivory") — optically centered
                    val bodyStroke = (6.0f * s).coerceAtLeast(1.6f)
                    val bodyLeft = 23f * s
                    val bodyTop = 32f * s
                    val bodyW = 58f * s
                    val bodyH = 44f * s
                    val bodyR = 10.5f * s
                    drawRoundRect(
                        color = fgColor,
                        topLeft = Offset(bodyLeft, bodyTop),
                        size = Size(bodyW, bodyH),
                        cornerRadius = CornerRadius(bodyR, bodyR),
                        style = Stroke(width = bodyStroke)
                    )
                    // Subtle card-slot seam
                    drawLine(
                        color = fgColor.copy(alpha = 0.28f),
                        start = Offset(26f * s, 44f * s),
                        end = Offset(78f * s, 44f * s),
                        strokeWidth = (4.0f * s).coerceAtLeast(1.1f),
                        cap = StrokeCap.Round
                    )
                    // Emerald clasp pill
                    val claspLeft = 58f * s
                    val claspTop = 50.5f * s
                    val claspW = 26f * s
                    val claspH = 16f * s
                    val claspR = claspH / 2f
                    drawRoundRect(
                        color = bgColor,
                        topLeft = Offset(claspLeft, claspTop),
                        size = Size(claspW, claspH),
                        cornerRadius = CornerRadius(claspR, claspR)
                    )
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(claspLeft, claspTop),
                        size = Size(claspW, claspH),
                        cornerRadius = CornerRadius(claspR, claspR),
                        style = Stroke(width = (5.4f * s).coerceAtLeast(1.4f))
                    )
                    drawCircle(
                        color = accentColor,
                        radius = (2.9f * s).coerceAtLeast(1.0f),
                        center = Offset(66.5f * s, claspTop + claspH / 2f)
                    )
                }
            }
        }
    }
}

/** Displays formatted currency with subdued, optically scaled currency symbol. */
@Composable
fun VeloMoneyText(
    amount: Long,
    currency: String = "VND",
    hide: Boolean = false,
    showSign: Boolean = false,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    color: Color = MaterialTheme.colorScheme.onSurface,
    symbolAlpha: Float = 0.62f,
    modifier: Modifier = Modifier
) {
    if (hide) {
        Text(
            text = "••••••",
            style = style,
            color = color,
            maxLines = 1,
            modifier = modifier
        )
        return
    }
    val spec = CurrencyRegistry.get(currency)
    val sign = when {
        amount < 0L -> "-"
        showSign && amount > 0L -> "+"
        else -> ""
    }
    val absNum = formatNumberOnly(abs(amount), hide = false, showSign = false, currency = currency)
    val sym = spec.symbol
    val isPrefix = !spec.symbolAfter
    val symSize = (style.fontSize.value * 0.78f).sp
    val annotated = buildAnnotatedString {
        append(sign)
        if (isPrefix) {
            withStyle(SpanStyle(fontSize = symSize, fontWeight = FontWeight.Normal, color = color.copy(alpha = symbolAlpha))) {
                append(sym)
            }
            append(absNum)
        } else {
            append(absNum)
            withStyle(SpanStyle(fontSize = symSize, fontWeight = FontWeight.Normal, color = color.copy(alpha = symbolAlpha))) {
                append(" $sym")
            }
        }
    }
    Text(
        text = annotated,
        style = style,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

/** Quiet-luxury container with top-edge specular rim on dark & soft elevation on light. */
@Composable
fun VeloCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val theme = LocalVeloTheme.current
    val shape = RoundedCornerShape(cornerRadius)
    if (theme.isDark) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            theme.elevatedSurface.copy(alpha = 0.48f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .border(
                    width = 0.75.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(theme.specularTop, theme.specularBottom)
                    ),
                    shape = shape
                ),
            color = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = shape
        ) {
            Column(content = content)
        }
    } else {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .border(0.75.dp, theme.hairline, shape),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = shape,
            shadowElevation = 0.dp
        ) {
            Column(content = content)
        }
    }
}

/** Tactile borderless tonal action button replacing heavy Material3 OutlinedButtons. */
@Composable
fun VeloTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit
) {
    val theme = LocalVeloTheme.current
    val shape = RoundedCornerShape(12.dp)
    val bg = when {
        !enabled -> theme.recessedSurface
        accent -> MaterialTheme.colorScheme.primaryContainer
        else -> theme.elevatedSurface
    }
    val fg = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
        accent -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    Surface(
        modifier = modifier
            .clip(shape)
            .then(
                if (theme.isDark && enabled) {
                    Modifier.border(
                        0.75.dp,
                        Brush.verticalGradient(listOf(theme.specularTop, theme.specularBottom)),
                        shape
                    )
                } else {
                    Modifier
                }
            )
            .clickable(enabled = enabled, onClick = onClick),
        color = bg,
        contentColor = fg,
        shape = shape
    ) {
        Row(
            modifier = Modifier.padding(contentPadding),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

@Composable
fun VeloHairline(insetStart: Dp = 0.dp) {
    val theme = LocalVeloTheme.current
    HorizontalDivider(
        modifier = Modifier.padding(start = insetStart),
        thickness = 0.6.dp,
        color = theme.hairline.copy(alpha = 0.82f)
    )
}

@Composable
fun VeloVerticalHairline(height: Dp = 24.dp) {
    val theme = LocalVeloTheme.current
    Box(
        modifier = Modifier
            .width(0.75.dp)
            .height(height)
            .background(theme.hairline.copy(alpha = 0.85f))
    )
}

/** Custom spring-animated capsule progress bar with optional cycle-elapsed tick marker. */
@Composable
fun VeloProgressBar(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 4.dp,
    trackColor: Color = LocalVeloTheme.current.hairline,
    markerProgress: Float? = null
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "bar_progress"
    )
    val markerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.48f)
    if (markerProgress == null) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(height)
                .clip(CircleShape)
                .background(trackColor)
        ) {
            if (animatedProgress > 0.005f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(color.copy(alpha = 0.78f), color)
                            )
                        )
                )
            }
        }
    } else {
        val clampedMarker = markerProgress.coerceIn(0.02f, 0.98f)
        BoxWithConstraints(
            modifier = modifier
                .fillMaxWidth()
                .height(height + 6.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(height)
                    .clip(CircleShape)
                    .background(trackColor)
            ) {
                if (animatedProgress > 0.005f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(color.copy(alpha = 0.78f), color)
                                )
                            )
                    )
                }
            }
            Box(
                modifier = Modifier
                    .offset(x = (maxWidth * clampedMarker) - 1.dp)
                    .width(2.dp)
                    .height(height + 5.dp)
                    .clip(CircleShape)
                    .background(markerColor)
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
    }
}

/** Spring-gliding borderless recessed segmented control with specular thumb. */
@Composable
fun VeloSegmentedControl(
    options: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalVeloTheme.current
    val haptic = LocalHapticFeedback.current
    val selectedIndex = options.indexOfFirst { it.first == selectedKey }.coerceAtLeast(0)
    val thumbShape = RoundedCornerShape(10.dp)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(theme.recessedSurface)
            .padding(3.dp)
    ) {
        val segmentWidth = maxWidth / options.size.coerceAtLeast(1)
        val indicatorOffset by animateDpAsState(
            targetValue = segmentWidth * selectedIndex,
            animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMedium),
            label = "seg_slide"
        )

        // Gliding active pill (specular rim on dark, crisp white on light — zero double border)
        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .clip(thumbShape)
                .background(if (theme.isDark) theme.elevatedSurface else MaterialTheme.colorScheme.surface)
                .then(
                    if (theme.isDark) {
                        Modifier.border(
                            0.75.dp,
                            Brush.verticalGradient(listOf(theme.specularTop, Color.Transparent)),
                            thumbShape
                        )
                    } else {
                        Modifier
                    }
                )
        )

        Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            options.forEach { (key, label) ->
                val selected = key == selectedKey
                val txtColor by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "seg_txt"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                if (!selected) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelect(key)
                                }
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = txtColor
                    )
                }
            }
        }
    }
}

/** Refined dark-obsidian badge with muted-mineral tint & crisp thin-stroke outlined icon. */
@Composable
fun CategoryBadge(
    iconKey: String,
    colorHex: Long,
    size: Dp = 40.dp
) {
    val theme = LocalVeloTheme.current
    val rawTint = Color(colorHex)
    val mineralTint = if (theme.isDark) {
        lerp(rawTint, Color(0xFFE4E4EC), 0.34f)
    } else {
        lerp(rawTint, Color(0xFF1C1C20), 0.24f)
    }
    val shape = RoundedCornerShape(11.dp)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(if (theme.isDark) theme.elevatedSurface else theme.recessedSurface)
            .background(rawTint.copy(alpha = if (theme.isDark) 0.09f else 0.08f))
            .border(
                0.6.dp,
                if (theme.isDark) Brush.verticalGradient(listOf(mineralTint.copy(alpha = 0.20f), Color.Transparent))
                else Brush.verticalGradient(listOf(mineralTint.copy(alpha = 0.18f), mineralTint.copy(alpha = 0.08f))),
                shape
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = iconForKey(iconKey),
            contentDescription = null,
            tint = mineralTint,
            modifier = Modifier.size(size * 0.48f)
        )
    }
}

@Immutable
data class DonutSlice(
    val label: String,
    val value: Long,
    val color: Color
)

/** Interactive Donut Chart: razor-sharp Butt-cap arcs with crisp 2.2° gaps (no overlapping bulge). */
@Composable
fun DonutChart(
    slices: List<DonutSlice>,
    selectedIndex: Int?,
    onSelectSlice: (Int?) -> Unit,
    centerTitle: String,
    centerSubtitle: String,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 13.dp
) {
    val haptic = LocalHapticFeedback.current
    val total = slices.sumOf { it.value }.coerceAtLeast(1L)

    Box(
        modifier = modifier.size(204.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .size(204.dp)
                .pointerInput(slices, selectedIndex) {
                    detectTapGestures { offset ->
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val dx = offset.x - cx
                        val dy = offset.y - cy
                        val dist = hypot(dx, dy)
                        if (dist < size.width * 0.24f) {
                            onSelectSlice(null)
                            return@detectTapGestures
                        }
                        var angle = (atan2(dy, dx) * 180.0 / PI).toFloat() + 90f
                        if (angle < 0f) angle += 360f
                        var acc = 0f
                        slices.forEachIndexed { idx, s ->
                            val sweep = (s.value.toFloat() / total.toFloat()) * 360f
                            if (angle in acc..(acc + sweep)) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectSlice(if (selectedIndex == idx) null else idx)
                                return@detectTapGestures
                            }
                            acc += sweep
                        }
                    }
                }
        ) {
            val baseStrokePx = strokeWidth.toPx()
            val inset = baseStrokePx + 12f
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)

            if (slices.isEmpty() || slices.sumOf { it.value } == 0L) {
                drawArc(
                    color = Color.Gray.copy(alpha = 0.14f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = baseStrokePx, cap = StrokeCap.Butt)
                )
            } else {
                var startAngle = -90f
                val gapDeg = if (slices.size > 1) 2.2f else 0f
                slices.forEachIndexed { idx, slice ->
                    val sweep = (slice.value.toFloat() / total.toFloat()) * 360f
                    val isSelected = selectedIndex == idx
                    val alpha = if (selectedIndex == null || isSelected) 1f else 0.24f
                    val w = if (isSelected) baseStrokePx * 1.32f else baseStrokePx
                    if (sweep > 1.2f) {
                        val drawSweep = (sweep - gapDeg).coerceAtLeast(1.2f)
                        drawArc(
                            color = slice.color.copy(alpha = alpha),
                            startAngle = startAngle + gapDeg / 2f,
                            sweepAngle = drawSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = w, cap = StrokeCap.Butt)
                        )
                    }
                    startAngle += sweep
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerSubtitle.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = centerTitle,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.5).sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Immutable
data class MonthlyBarPoint(
    val label: String,
    val income: Long,
    val expense: Long
)

/** Interactive Bar Chart with subtle vertical gradients, anchored baseline & quiet scale hint. */
@Composable
fun CashflowBarChart(
    points: List<MonthlyBarPoint>,
    selectedIndex: Int?,
    onSelectIndex: (Int?) -> Unit,
    incomeColor: Color,
    expenseColor: Color,
    modifier: Modifier = Modifier,
    currency: String = "VND"
) {
    val haptic = LocalHapticFeedback.current
    val maxVal = points.maxOfOrNull { maxOf(it.income, it.expense) }?.coerceAtLeast(1L) ?: 1L

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(incomeColor))
                    Spacer(Modifier.width(5.dp))
                    Text(stringResource(R.string.reports_inflow), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(expenseColor))
                    Spacer(Modifier.width(5.dp))
                    Text(stringResource(R.string.reports_outflow), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f))
                }
            }
            Text(
                text = stringResource(R.string.reports_bar_peak, formatCompactMoney(maxVal, currency)),
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
            )
        }
        Spacer(Modifier.height(6.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .pointerInput(points, selectedIndex) {
                    detectTapGestures { offset ->
                        if (points.isEmpty()) return@detectTapGestures
                        val idx = ((offset.x / size.width) * points.size).toInt().coerceIn(0, points.lastIndex)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectIndex(if (selectedIndex == idx) null else idx)
                    }
                }
        ) {
            if (points.isEmpty()) return@Canvas
            val count = points.size
            val groupW = size.width / count
            val barW = (groupW * 0.23f).coerceAtMost(24f)
            val gap = 6f
            val chartH = size.height - 2f

            // Quiet dashed mid-line + crisp baseline rule
            drawLine(
                color = Color.Gray.copy(alpha = 0.12f),
                start = Offset(0f, chartH * 0.5f),
                end = Offset(size.width, chartH * 0.5f),
                strokeWidth = 1f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            )
            drawLine(
                color = Color.Gray.copy(alpha = 0.22f),
                start = Offset(0f, chartH),
                end = Offset(size.width, chartH),
                strokeWidth = 1f
            )

            points.forEachIndexed { idx, p ->
                val centerX = groupW * idx + groupW / 2f
                val isSelected = selectedIndex == idx
                val alpha = if (selectedIndex == null || isSelected) 1f else 0.26f

                if (isSelected) {
                    drawRoundRect(
                        color = Color.Gray.copy(alpha = 0.10f),
                        topLeft = Offset(groupW * idx + 4f, 0f),
                        size = Size(groupW - 8f, chartH),
                        cornerRadius = CornerRadius(12f, 12f)
                    )
                }

                val rawIncH = (p.income.toFloat() / maxVal.toFloat()) * (chartH - 4f)
                val rawExpH = (p.expense.toFloat() / maxVal.toFloat()) * (chartH - 4f)
                val incH = if (p.income > 0L) rawIncH.coerceAtLeast(8f) else 0f
                val expH = if (p.expense > 0L) rawExpH.coerceAtLeast(8f) else 0f
                if (incH > 0f) {
                    val topY = chartH - incH
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(incomeColor.copy(alpha = alpha), incomeColor.copy(alpha = alpha * 0.52f)),
                            startY = topY,
                            endY = chartH
                        ),
                        topLeft = Offset(centerX - barW - gap / 2f, topY),
                        size = Size(barW, incH),
                        cornerRadius = CornerRadius(7f, 7f)
                    )
                }
                if (expH > 0f) {
                    val topY = chartH - expH
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(expenseColor.copy(alpha = alpha), expenseColor.copy(alpha = alpha * 0.52f)),
                            startY = topY,
                            endY = chartH
                        ),
                        topLeft = Offset(centerX + gap / 2f, topY),
                        size = Size(barW, expH),
                        cornerRadius = CornerRadius(7f, 7f)
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            points.forEachIndexed { idx, p ->
                val active = selectedIndex == idx
                Text(
                    text = p.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Immutable
data class LineChartPoint(
    val label: String,
    val value: Long
)

/** Interactive Scrubbable Bezier Line Chart with crosshair + haptic ticks. */
@Composable
fun TrendLineChart(
    points: List<LineChartPoint>,
    selectedIndex: Int?,
    onSelectIndex: (Int?) -> Unit,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        if (points.size < 2) return@detectTapGestures
                        val idx = ((offset.x / size.width) * (points.size - 1)).roundToInt().coerceIn(0, points.lastIndex)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectIndex(idx)
                    }
                }
                .pointerInput(points) {
                    var lastIdx = -1
                    detectHorizontalDragGestures(
                        onDragEnd = { lastIdx = -1 }
                    ) { change, _ ->
                        if (points.size < 2) return@detectHorizontalDragGestures
                        val idx = ((change.position.x / size.width) * (points.size - 1)).roundToInt().coerceIn(0, points.lastIndex)
                        if (idx != lastIdx) {
                            lastIdx = idx
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectIndex(idx)
                        }
                    }
                }
        ) {
            if (points.size < 2) return@Canvas
            val minV = points.minOf { it.value }.toFloat()
            val maxV = points.maxOf { it.value }.toFloat()
            val range = (maxV - minV).takeIf { it > 1f } ?: 1f
            val padY = 18f
            val usableH = size.height - padY * 2
            val stepX = size.width / (points.size - 1)

            val coords = points.mapIndexed { idx, pt ->
                val x = idx * stepX
                val y = padY + usableH - ((pt.value - minV) / range) * usableH
                Offset(x, y)
            }

            val strokePath = Path().apply {
                moveTo(coords.first().x, coords.first().y)
                for (i in 0 until coords.lastIndex) {
                    val p0 = coords[i]
                    val p1 = coords[i + 1]
                    val midX = (p0.x + p1.x) / 2f
                    cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                }
            }

            val fillPath = Path().apply {
                addPath(strokePath)
                lineTo(coords.last().x, size.height)
                lineTo(coords.first().x, size.height)
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.18f), Color.Transparent)
                )
            )
            // Soft luminous ambient halo behind curve
            drawPath(
                path = strokePath,
                color = lineColor.copy(alpha = 0.15f),
                style = Stroke(width = 10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = strokePath,
                color = lineColor,
                style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            val activeIdx = (selectedIndex ?: coords.lastIndex).coerceIn(0, coords.lastIndex)
            val focusPt = coords[activeIdx]
            drawLine(
                color = lineColor.copy(alpha = 0.35f),
                start = Offset(focusPt.x, 4f),
                end = Offset(focusPt.x, size.height),
                strokeWidth = 1.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            )
            drawCircle(color = lineColor.copy(alpha = 0.25f), radius = 14f, center = focusPt)
            drawCircle(color = lineColor, radius = 5.5f, center = focusPt)
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            val activeIdx = selectedIndex ?: points.lastIndex
            points.forEachIndexed { idx, pt ->
                Text(
                    text = pt.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (idx == activeIdx) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (idx == activeIdx) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

fun evalSimpleMath(expr: String): Long = evalSimpleMathToMinor(expr, decimals = 0)

fun evalSimpleMathToMinor(expr: String, decimals: Int = 0): Long {
    val clean = expr.replace("×", "*").replace("÷", "/").replace(",", "").trim()
    if (clean.isBlank()) return 0L
    val scale = if (decimals == 2) 100.0 else 1.0
    return runCatching {
        val nums = mutableListOf<Double>()
        val ops = mutableListOf<Char>()
        var i = 0
        while (i < clean.length) {
            val ch = clean[i]
            if (ch.isDigit() || ch == '.') {
                val start = i
                while (i < clean.length && (clean[i].isDigit() || clean[i] == '.')) i++
                val token = clean.substring(start, i)
                nums.add(token.toDoubleOrNull() ?: 0.0)
            } else if (ch in listOf('+', '-', '*', '/')) {
                ops.add(ch)
                i++
            } else {
                i++
            }
        }
        if (nums.isEmpty()) return 0L
        var idx = 0
        while (idx < ops.size && idx + 1 < nums.size) {
            when (ops[idx]) {
                '*' -> {
                    nums[idx] = nums[idx] * nums[idx + 1]
                    nums.removeAt(idx + 1)
                    ops.removeAt(idx)
                }
                '/' -> {
                    nums[idx] = if (nums[idx + 1] != 0.0) nums[idx] / nums[idx + 1] else nums[idx]
                    nums.removeAt(idx + 1)
                    ops.removeAt(idx)
                }
                else -> idx++
            }
        }
        var res = nums[0]
        for (j in ops.indices) {
            if (j + 1 >= nums.size) break
            res = if (ops[j] == '+') res + nums[j + 1] else res - nums[j + 1]
        }
        if (!res.isFinite()) return 0L
        (res * scale).roundToLong().coerceIn(0L, 999_999_999_999L)
    }.getOrDefault(0L)
}

/** Minimalist borderless tactile calculator keypad with press-scale physics & haptics. */
@Composable
fun CalculatorNumpad(
    expression: String,
    onExpressionChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    allowDecimal: Boolean = false
) {
    val theme = LocalVeloTheme.current
    val haptic = LocalHapticFeedback.current
    val bottomLeftKey = if (allowDecimal) "." else "000"
    val rows = listOf(
        listOf("7", "8", "9", "÷"),
        listOf("4", "5", "6", "×"),
        listOf("1", "2", "3", "-"),
        listOf(bottomLeftKey, "0", "DEL", "+")
    )
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                row.forEach { key ->
                    val isOp = key in listOf("+", "-", "×", "÷")
                    val interactionSource = remember { MutableInteractionSource() }
                    val pressed by interactionSource.collectIsPressedAsState()
                    val scale by animateFloatAsState(
                        targetValue = if (pressed) 0.90f else 1f,
                        animationSpec = spring(stiffness = Spring.StiffnessHigh),
                        label = "key_scale"
                    )
                    val keyBg = when {
                        pressed -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f)
                        isOp -> theme.elevatedSurface
                        else -> Color.Transparent
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                            }
                            .clip(RoundedCornerShape(14.dp))
                            .background(keyBg)
                            .then(
                                if (isOp && theme.isDark) {
                                    Modifier.border(
                                        0.75.dp,
                                        Brush.verticalGradient(listOf(theme.specularTop, theme.specularBottom)),
                                        RoundedCornerShape(14.dp)
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null
                            ) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                when (key) {
                                    "DEL" -> if (expression.isNotEmpty()) onExpressionChange(expression.dropLast(1))
                                    "+", "-", "×", "÷" -> {
                                        if (expression.isNotEmpty() && expression.last() !in listOf('+', '-', '×', '÷', '.')) {
                                            onExpressionChange(expression + key)
                                        }
                                    }
                                    "." -> {
                                        val currentOperand = expression.takeLastWhile { it.isDigit() || it == '.' }
                                        if (!currentOperand.contains('.') && expression.length < 36) {
                                            val prefix = if (currentOperand.isEmpty()) "0." else "."
                                            onExpressionChange(expression + prefix)
                                        }
                                    }
                                    else -> {
                                        val currentOperand = expression.takeLastWhile { it.isDigit() || it == '.' }
                                        val dotIdx = currentOperand.indexOf('.')
                                        if (dotIdx >= 0) {
                                            val fracLen = currentOperand.length - dotIdx - 1
                                            if (fracLen + key.length <= 2 && expression.length + key.length <= 36) {
                                                onExpressionChange(expression + key)
                                            }
                                        } else {
                                            val nextOperand = currentOperand + key
                                            if (nextOperand.length <= 12 && expression.length + key.length <= 36) {
                                                onExpressionChange(expression + key)
                                            }
                                        }
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        when (key) {
                            "DEL" -> Icon(
                                Icons.AutoMirrored.Rounded.Backspace,
                                contentDescription = stringResource(R.string.cd_backspace),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                            else -> Text(
                                text = key,
                                fontSize = if (key == "000") 15.sp else 21.sp,
                                fontWeight = if (isOp) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (isOp) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Formats a raw integer or decimal string (with optional leading '-') using US-style thousands commas on the integer part. */
fun formatRawIntegerWithCommas(raw: String): String {
    if (raw.isEmpty()) return ""
    val dotIdx = raw.indexOf('.')
    val intPartRaw = if (dotIdx >= 0) raw.substring(0, dotIdx) else raw
    val fracPart = if (dotIdx >= 0) raw.substring(dotIdx) else ""
    val negative = intPartRaw.startsWith("-")
    val digits = if (negative) intPartRaw.substring(1) else intPartRaw
    if (digits.length <= 3) return raw
    val sb = StringBuilder(raw.length + digits.length / 3)
    if (negative) sb.append('-')
    val firstGroup = ((digits.length - 1) % 3) + 1
    for (i in digits.indices) {
        if (i >= firstGroup && (i - firstGroup) % 3 == 0) {
            sb.append(',')
        }
        sb.append(digits[i])
    }
    sb.append(fracPart)
    return sb.toString()
}

/** Strips non-digits (preserving optional leading '-' and optional decimal '.XX'), removes redundant leading zeros, and caps digit count. */
fun sanitizeMoneyInput(
    raw: String,
    maxDigits: Int = 12,
    allowNegative: Boolean = false,
    allowDecimal: Boolean = false
): String {
    val isNeg = allowNegative && raw.trimStart().startsWith("-")
    if (!allowDecimal) {
        val digitsOnly = raw.filter(Char::isDigit).take(maxDigits)
        val normalizedDigits = if (digitsOnly.length > 1) {
            digitsOnly.trimStart('0').ifEmpty { "0" }
        } else {
            digitsOnly
        }
        return if (isNeg) "-$normalizedDigits" else normalizedDigits
    }
    val cleaned = raw.replace(",", "")
    val dotIdx = cleaned.indexOf('.')
    val intRaw = (if (dotIdx >= 0) cleaned.substring(0, dotIdx) else cleaned).filter(Char::isDigit).take(maxDigits)
    val fracRaw = if (dotIdx >= 0) cleaned.substring(dotIdx + 1).filter(Char::isDigit).take(2) else ""
    val normInt = if (intRaw.length > 1) {
        intRaw.trimStart('0').ifEmpty { "0" }
    } else if (intRaw.isEmpty() && dotIdx >= 0) {
        "0"
    } else {
        intRaw
    }
    val combined = if (dotIdx >= 0) "$normInt.$fracRaw" else normInt
    return if (isNeg) "-$combined" else combined
}

/**
 * Live thousands-separator visual transformation for raw integer or decimal strings (with optional leading '-').
 * Keeps cursor placement and backspacing exact across inserted commas.
 */
object ThousandsSeparatorVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val original = text.text
        val formatted = formatRawIntegerWithCommas(original)
        if (formatted == original) {
            return TransformedText(AnnotatedString(formatted), OffsetMapping.Identity)
        }
        val dotIdx = original.indexOf('.')
        val intPartEnd = if (dotIdx >= 0) dotIdx else original.length
        val negative = original.startsWith("-")
        val signOffset = if (negative) 1 else 0
        val intDigitCount = (intPartEnd - signOffset).coerceAtLeast(0)
        val firstGroup = if (intDigitCount > 0) ((intDigitCount - 1) % 3) + 1 else 0
        val totalCommas = if (intDigitCount > 3) (intDigitCount - 1) / 3 else 0

        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                val clamped = offset.coerceIn(0, original.length)
                if (clamped <= signOffset) return clamped
                if (clamped > intPartEnd) {
                    return (clamped + totalCommas).coerceIn(0, formatted.length)
                }
                val d = clamped - signOffset
                val prevDigitIdx = d - 1
                val commasBefore = if (prevDigitIdx < firstGroup) 0 else 1 + (prevDigitIdx - firstGroup) / 3
                return (signOffset + d + commasBefore).coerceIn(0, formatted.length)
            }

            override fun transformedToOriginal(offset: Int): Int {
                val clamped = offset.coerceIn(0, formatted.length)
                var count = 0
                for (i in 0 until clamped) {
                    if (formatted[i] != ',') count++
                }
                return count.coerceIn(0, original.length)
            }
        }
        return TransformedText(AnnotatedString(formatted), mapping)
    }
}

/**
 * Outlined numeric input with live thousands commas, currency prefix/suffix, decimal support for cent-based
 * currencies, and a '+000' shortcut for zero-decimal currencies (VND, JPY, KRW, IDR).
 */
@Composable
fun VeloMoneyOutlinedField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    currency: String = "VND",
    maxDigits: Int = 12,
    allowNegative: Boolean = false,
    isError: Boolean = false,
    showTripleZeroShortcut: Boolean = true,
    shape: Shape = OutlinedTextFieldDefaults.shape
) {
    val haptic = LocalHapticFeedback.current
    val theme = LocalVeloTheme.current
    val spec = CurrencyRegistry.get(currency)
    val allowDecimal = spec.decimals > 0
    val supportsTripleZero = showTripleZeroShortcut && spec.supportsTripleZero
    val digitsOnly = value.filter(Char::isDigit)
    val canAppendTripleZero = supportsTripleZero &&
        digitsOnly.isNotEmpty() &&
        digitsOnly != "0" &&
        digitsOnly.length + 3 <= maxDigits

    OutlinedTextField(
        value = value,
        onValueChange = { raw ->
            onValueChange(
                sanitizeMoneyInput(
                    raw = raw,
                    maxDigits = maxDigits,
                    allowNegative = allowNegative,
                    allowDecimal = allowDecimal
                )
            )
        },
        label = { Text(label) },
        placeholder = { Text(if (allowDecimal) "0.00" else "0") },
        prefix = if (!spec.symbolAfter) {
            {
                Text(
                    text = "${spec.symbol} ",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else null,
        suffix = if (spec.symbolAfter) {
            {
                Text(
                    text = spec.symbol,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else null,
        trailingIcon = if (supportsTripleZero) {
            {
                Surface(
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = canAppendTripleZero) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onValueChange(
                                sanitizeMoneyInput(
                                    value + "000",
                                    maxDigits = maxDigits,
                                    allowNegative = allowNegative,
                                    allowDecimal = false
                                )
                            )
                        },
                    color = if (canAppendTripleZero) MaterialTheme.colorScheme.primaryContainer else theme.recessedSurface,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "+000",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (canAppendTripleZero) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
                        },
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                    )
                }
            }
        } else null,
        visualTransformation = ThousandsSeparatorVisualTransformation,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (allowDecimal) KeyboardType.Decimal else KeyboardType.Number
        ),
        isError = isError,
        singleLine = true,
        shape = shape,
        modifier = modifier.fillMaxWidth()
    )
}

/**
 * Compact cycle switcher pill (`<  Cycle  >`).
 * Direction matches chronological timelines everywhere: left = older (-1), right = newer (+1).
 * Tapping the center label while on a non-current cycle jumps back to the current cycle.
 */
@Composable
fun VeloCycleArrowBar(
    title: String,
    isCurrentCycle: Boolean,
    onShiftMonth: (Long) -> Unit,
    onJumpCurrent: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalVeloTheme.current
    Surface(
        modifier = modifier,
        color = theme.recessedSurface,
        shape = CircleShape
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable { onShiftMonth(-1) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.ChevronLeft,
                    contentDescription = stringResource(R.string.cd_prev_cycle),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(enabled = !isCurrentCycle) { onJumpCurrent() }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (!isCurrentCycle) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isCurrentCycle) FontWeight.Medium else FontWeight.SemiBold,
                    color = if (isCurrentCycle) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable { onShiftMonth(1) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = stringResource(R.string.cd_next_cycle),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
