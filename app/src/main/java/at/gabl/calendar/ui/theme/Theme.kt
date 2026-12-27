package at.gabl.calendar.ui.theme

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import at.gabl.calendar.data.model.AppLanguage
import at.gabl.calendar.data.model.AppThemeMode
import java.util.Locale

private val GablLightColorScheme = lightColorScheme(
    primary = Color(0xFF2E5A36),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD9EEDB),
    onPrimaryContainer = Color(0xFF0B2010),
    secondary = Color(0xFF4F6352),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD2E8D3),
    onSecondaryContainer = Color(0xFF0D1F12),
    background = Color(0xFFF7F8F6),
    onBackground = Color(0xFF181D18),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF181D18),
    surfaceVariant = Color(0xFFEEF2EC),
    onSurfaceVariant = Color(0xFF566158),
    surfaceContainer = Color(0xFFF2F5F0),
    surfaceContainerHigh = Color(0xFFECEFE9),
    outline = Color(0xFFDCE2DA),
    outlineVariant = Color(0xFFE6EBE4),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val GablDarkColorScheme = darkColorScheme(
    primary = Color(0xFF94D39E),
    onPrimary = Color(0xFF003914),
    primaryContainer = Color(0xFF1E4D28),
    onPrimaryContainer = Color(0xFFB1F0BA),
    secondary = Color(0xFFB6CCB8),
    onSecondary = Color(0xFF223526),
    secondaryContainer = Color(0xFF384B3B),
    onSecondaryContainer = Color(0xFFD2E8D3),
    background = Color(0xFF101411),
    onBackground = Color(0xFFE1E4DF),
    surface = Color(0xFF181D19),
    onSurface = Color(0xFFE1E4DF),
    surfaceVariant = Color(0xFF232A24),
    onSurfaceVariant = Color(0xFFBEC9BE),
    surfaceContainer = Color(0xFF1D221E),
    surfaceContainerHigh = Color(0xFF262C27),
    outline = Color(0xFF38423A),
    outlineVariant = Color(0xFF2A322B),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

// Leave colors Unspecified so Text inherits MaterialTheme.colorScheme.onSurface / onBackground in both Light & Dark themes
private val GablTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 28.sp
    ),
    titleLarge = TextStyle(
        fontSize = 19.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 25.sp
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 21.sp
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 19.sp
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 14.sp
    )
)

val LocalAppLanguageCode = staticCompositionLocalOf { "de" }
val LocalAppLocale = staticCompositionLocalOf { Locale.forLanguageTag("de-AT") }
val LocalAppResources = staticCompositionLocalOf<Resources?> { null }
val LocalIsDarkTheme = staticCompositionLocalOf { false }

@Composable
@ReadOnlyComposable
fun appString(@StringRes id: Int): String {
    val res = LocalAppResources.current ?: LocalContext.current.resources
    return res.getString(id)
}

@Composable
@ReadOnlyComposable
fun appString(@StringRes id: Int, vararg formatArgs: Any): String {
    val res = LocalAppResources.current ?: LocalContext.current.resources
    val locale = LocalAppLocale.current
    val raw = res.getString(id)
    return String.format(locale, raw, *formatArgs)
}

@Composable
@ReadOnlyComposable
fun categoryAccentColor(hex: String?, categoryId: String): Color {
    val isDark = LocalIsDarkTheme.current
    if (categoryId == "PLASTIC") {
        return if (isDark) Color(0xFFFACC15) else Color(0xFFD9A300)
    }
    if (isDark) {
        return when (categoryId) {
            "RM" -> Color(0xFFF6B851)
            "BIO" -> Color(0xFFD48C8E)
            "P" -> Color(0xFFFF6B6B)
            "CH" -> Color(0xFF5AD47D)
            "WSZ" -> Color(0xFFF49AC2)
            else -> parseRawHex(hex) ?: GablDarkColorScheme.primary
        }
    }
    return parseRawHex(hex) ?: when (categoryId) {
        "RM" -> Color(0xFF4A5568)
        "BIO" -> Color(0xFF8C4F50)
        "P" -> Color(0xFFE03131)
        "CH" -> Color(0xFF2F9E44)
        "WSZ" -> Color(0xFFD6336C)
        else -> GablLightColorScheme.primary
    }
}

private fun parseRawHex(hex: String?): Color? {
    if (hex.isNullOrBlank()) return null
    val cleaned = hex.removePrefix("#")
    if (cleaned.length != 6) return null
    val rgb = cleaned.toLongOrNull(16) ?: return null
    return Color(0xFF000000 or rgb)
}

private tailrec fun Context.findComponentActivity(): ComponentActivity? {
    return when (this) {
        is ComponentActivity -> this
        is ContextWrapper -> baseContext.findComponentActivity()
        else -> null
    }
}

private class LocalizedActivityContextWrapper(
    base: Context,
    private val localizedConfigContext: Context
) : ContextWrapper(base) {
    override fun getResources(): Resources = localizedConfigContext.resources
}

@Composable
fun GablCalendarTheme(
    appLanguage: AppLanguage,
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val baseContext = LocalContext.current
    val baseConfig = LocalConfiguration.current
    val activityResultOwner = LocalActivityResultRegistryOwner.current

    val systemDark = isSystemInDarkTheme()
    val useDarkTheme = when (themeMode) {
        AppThemeMode.SYSTEM -> systemDark
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    val colorScheme = if (useDarkTheme) GablDarkColorScheme else GablLightColorScheme

    val activity = remember(baseContext) { baseContext.findComponentActivity() }
    SideEffect {
        activity?.enableEdgeToEdge(
            statusBarStyle = if (useDarkTheme) {
                SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.Color.TRANSPARENT
                )
            },
            navigationBarStyle = if (useDarkTheme) {
                SystemBarStyle.dark(colorScheme.surface.toArgb())
            } else {
                SystemBarStyle.light(
                    colorScheme.surface.toArgb(),
                    android.graphics.Color.TRANSPARENT
                )
            }
        )
    }

    val systemLocale = baseConfig.locales[0] ?: Locale.getDefault()
    val resolvedCode = appLanguage.resolveLanguageCode(systemLocale)
    val resolvedLocale = appLanguage.toLocale(systemLocale)

    val localizedContext = remember(baseContext, resolvedLocale, useDarkTheme) {
        val uiNightBits = if (useDarkTheme) {
            Configuration.UI_MODE_NIGHT_YES
        } else {
            Configuration.UI_MODE_NIGHT_NO
        }
        val config = Configuration(baseContext.resources.configuration).apply {
            setLocales(LocaleList(resolvedLocale))
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or uiNightBits
        }
        val configCtx = baseContext.createConfigurationContext(config)
        LocalizedActivityContextWrapper(baseContext, configCtx)
    }

    val providedValues = buildList<ProvidedValue<*>> {
        add(LocalContext provides localizedContext)
        add(LocalConfiguration provides localizedContext.resources.configuration)
        add(LocalAppResources provides localizedContext.resources)
        add(LocalAppLanguageCode provides resolvedCode)
        add(LocalAppLocale provides resolvedLocale)
        add(LocalIsDarkTheme provides useDarkTheme)
        if (activityResultOwner != null) {
            add(LocalActivityResultRegistryOwner provides activityResultOwner)
        }
    }.toTypedArray()

    CompositionLocalProvider(*providedValues) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = GablTypography,
            content = content
        )
    }
}
