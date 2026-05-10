package io.nekohasekai.sfa.compose.theme

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.compose.ui.graphics.vector.ImageVector
import kotlin.math.min

private val SimplePremiumColorScheme = darkColorScheme(
    primary = SimplePremiumDefaults.Emerald,
    onPrimary = Color(0xFF05110C),
    primaryContainer = Color(0xFF0A2C20),
    onPrimaryContainer = Color(0xFFD5FFEC),
    secondary = Color(0xFFB8C7D9),
    onSecondary = Color(0xFF0B111B),
    secondaryContainer = Color(0xFF111A26),
    onSecondaryContainer = Color(0xFFE3ECF7),
    tertiary = Color(0xFF7EE7FF),
    onTertiary = Color(0xFF05131A),
    tertiaryContainer = Color(0xFF122432),
    onTertiaryContainer = Color(0xFFD8F9FF),
    background = SimplePremiumDefaults.Background,
    onBackground = SimplePremiumDefaults.TextPrimary,
    surface = SimplePremiumDefaults.Background,
    onSurface = SimplePremiumDefaults.TextPrimary,
    surfaceVariant = SimplePremiumDefaults.GlassSurface,
    onSurfaceVariant = SimplePremiumDefaults.TextMuted,
    surfaceContainerLowest = SimplePremiumDefaults.Background,
    surfaceContainerLow = SimplePremiumDefaults.GlassSurface,
    surfaceContainer = SimplePremiumDefaults.GlassSurfaceRaised,
    surfaceContainerHigh = SimplePremiumDefaults.GlassSurfaceRaised,
    surfaceContainerHighest = SimplePremiumDefaults.GlassSurfaceHighlight,
    outline = SimplePremiumDefaults.GlassBorder,
    outlineVariant = SimplePremiumDefaults.GlassBorderSoft,
    inverseSurface = Color(0xFFF0F5FB),
    inverseOnSurface = Color(0xFF0A1018),
    error = Color(0xFFFF6F7F),
    onError = Color.White,
    errorContainer = Color(0xFF4A1620),
    onErrorContainer = Color(0xFFFFD9DE),
)

private val SimplePremiumTypography = androidx.compose.material3.Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 54.sp,
        lineHeight = 60.sp,
        letterSpacing = (-1.4).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 42.sp,
        lineHeight = 48.sp,
        letterSpacing = (-1.0).sp,
    ),
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.8).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.4).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.2).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.1).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 23.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.12.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.15.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.8.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.7.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.6.sp,
    ),
)

private val SimplePremiumShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp),
)

object SimplePremiumDefaults {
    val Background = Color(0xFF080A0F)
    val BackgroundTop = Color(0xFF151E31)
    val GlassSurface = Color(0xFF131A28).copy(alpha = 0.78f)
    val GlassSurfaceRaised = Color(0xFF171F2F).copy(alpha = 0.86f)
    val GlassSurfaceHighlight = Color(0xFF1E2536).copy(alpha = 0.92f)
    val GlassBorder = Color(0xFFFFFFFF).copy(alpha = 0.09f)
    val GlassBorderSoft = Color(0xFFFFFFFF).copy(alpha = 0.05f)
    val TextPrimary = Color(0xFFF4F7FB)
    val TextMuted = Color(0xFFACB7C7)
    val TextSoft = Color(0xFF7C8797)
    val Emerald = Color(0xFF00FFA3)
    val EmeraldSoft = Color(0x3300FFA3)
    val EmeraldGlow = Color(0x6600FFA3)
    val GlassNoiseTint = Color(0x14FFFFFF)

    fun backgroundBrush(): Brush = Brush.radialGradient(
        colors = listOf(
            BackgroundTop,
            Background,
            Color(0xFF05070B),
        ),
    )

    fun glassBrush(): Brush = Brush.verticalGradient(
        colors = listOf(
            Color(0x1AFFFFFF),
            Color(0x0FFFFFFF),
        ),
    )

    fun glassHighlight(active: Boolean = false): Brush = Brush.radialGradient(
        colors = listOf(
            if (active) Emerald.copy(alpha = 0.10f) else Color(0x18FFFFFF),
            Color.Transparent,
        ),
    )
}

@Composable
fun SimplePremiumTheme(content: @Composable () -> Unit) {
    val baseDensity = LocalDensity.current
    val windowInfo = LocalWindowInfo.current
    val contentScale = simplePremiumContentScale(
        screenWidthDp = with(baseDensity) { windowInfo.containerSize.width.toDp().value },
        screenHeightDp = with(baseDensity) { windowInfo.containerSize.height.toDp().value },
    )
    val scaledDensity = remember(baseDensity.density, baseDensity.fontScale, contentScale) {
        Density(
            density = baseDensity.density * contentScale,
            fontScale = baseDensity.fontScale,
        )
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.statusBarColor = SimplePremiumDefaults.Background.toArgb()
            window.navigationBarColor = SimplePremiumDefaults.Background.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }
    }

    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        MaterialTheme(
            colorScheme = SimplePremiumColorScheme,
            typography = SimplePremiumTypography,
            shapes = SimplePremiumShapes,
            content = content,
        )
    }
}

internal fun simplePremiumContentScale(
    screenWidthDp: Float,
    screenHeightDp: Float,
): Float {
    val widthRoom = ((screenWidthDp - 360) / 60f).coerceIn(0f, 1f)
    val heightRoom = ((screenHeightDp - 720) / 160f).coerceIn(0f, 1f)
    return 1f + 0.08f * min(widthRoom, heightRoom)
}

@Composable
fun SimplePremiumScreenBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SimplePremiumDefaults.backgroundBrush()),
        content = content,
    )
}

@Composable
fun SimpleGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    active: Boolean = false,
    containerColor: Color = SimplePremiumDefaults.GlassSurface,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, SimplePremiumDefaults.GlassBorder),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Box(
            modifier = Modifier
                .background(SimplePremiumDefaults.glassBrush())
                .background(SimplePremiumDefaults.glassHighlight(active)),
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }
}

@Composable
fun SimpleStatusPill(
    text: String,
    modifier: Modifier = Modifier,
    active: Boolean = true,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = if (active) SimplePremiumDefaults.EmeraldSoft else SimplePremiumDefaults.GlassSurfaceRaised,
        border = BorderStroke(
            1.dp,
            if (active) SimplePremiumDefaults.Emerald.copy(alpha = 0.24f) else SimplePremiumDefaults.GlassBorder,
        ),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelMedium,
            color = if (active) SimplePremiumDefaults.Emerald else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun SimpleGlassIconButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    Surface(
        modifier = modifier
            .graphicsLayer {
                val scale = if (pressed) 0.96f else 1f
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        shape = RoundedCornerShape(18.dp),
        color = SimplePremiumDefaults.GlassSurfaceRaised,
        border = BorderStroke(1.dp, SimplePremiumDefaults.GlassBorder),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(SimplePremiumDefaults.glassBrush()),
            contentAlignment = Alignment.Center,
            content = content,
        )
    }
}

@Composable
fun SimplePremiumPrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(
        containerColor = SimplePremiumDefaults.Emerald,
        contentColor = Color(0xFF06110D),
        disabledContainerColor = SimplePremiumDefaults.GlassSurfaceHighlight,
        disabledContentColor = SimplePremiumDefaults.TextSoft,
    ),
    leading: (@Composable RowScope.() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        colors = colors,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
    ) {
        if (leading != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                leading()
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun SimpleGlassActionButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    Surface(
        modifier = modifier
            .graphicsLayer {
                val scale = if (pressed && enabled) 0.98f else 1f
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(20.dp))
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        shape = RoundedCornerShape(20.dp),
        color = SimplePremiumDefaults.GlassSurfaceRaised,
        border = BorderStroke(1.dp, SimplePremiumDefaults.GlassBorder),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SimplePremiumDefaults.glassBrush())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp),
                )
                Box(modifier = Modifier.size(10.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleSmall,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else SimplePremiumDefaults.TextSoft,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun SimpleGlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    placeholder: (@Composable () -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    label: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    colors: TextFieldColors = TextFieldDefaults.colors(
        focusedContainerColor = SimplePremiumDefaults.GlassSurfaceRaised,
        unfocusedContainerColor = SimplePremiumDefaults.GlassSurface,
        disabledContainerColor = SimplePremiumDefaults.GlassSurface,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        disabledIndicatorColor = Color.Transparent,
        focusedTextColor = SimplePremiumDefaults.TextPrimary,
        unfocusedTextColor = SimplePremiumDefaults.TextPrimary,
        disabledTextColor = SimplePremiumDefaults.TextMuted,
        cursorColor = SimplePremiumDefaults.Emerald,
        focusedPlaceholderColor = SimplePremiumDefaults.TextSoft,
        unfocusedPlaceholderColor = SimplePremiumDefaults.TextSoft,
        focusedLabelColor = SimplePremiumDefaults.TextMuted,
        unfocusedLabelColor = SimplePremiumDefaults.TextMuted,
        focusedLeadingIconColor = SimplePremiumDefaults.TextMuted,
        unfocusedLeadingIconColor = SimplePremiumDefaults.TextSoft,
    ),
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        singleLine = singleLine,
        placeholder = placeholder,
        leadingIcon = leading,
        enabled = enabled,
        label = label,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        shape = RoundedCornerShape(20.dp),
        colors = colors,
        textStyle = MaterialTheme.typography.bodyLarge,
    )
}

@Composable
fun SimpleSectionEyebrow(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier.alpha(0.92f),
        style = MaterialTheme.typography.labelMedium,
        color = SimplePremiumDefaults.TextSoft,
        fontWeight = FontWeight.Medium,
    )
}

@Composable
fun SimpleHeroLabel(
    text: String,
    modifier: Modifier = Modifier,
    active: Boolean = false,
) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.labelLarge.copy(
            shadow = if (active) {
                Shadow(
                    color = SimplePremiumDefaults.EmeraldGlow,
                    offset = androidx.compose.ui.geometry.Offset.Zero,
                    blurRadius = 16f,
                )
            } else {
                null
            },
        ),
        color = if (active) SimplePremiumDefaults.Emerald else SimplePremiumDefaults.TextMuted,
        fontWeight = FontWeight.SemiBold,
    )
}
