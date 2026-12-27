package at.gabl.calendar.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import at.gabl.calendar.ui.theme.LocalIsDarkTheme
import at.gabl.calendar.ui.theme.categoryAccentColor

object WasteIcons {

    val ResidualBin: ImageVector by lazy {
        ImageVector.Builder(
            name = "ResidualBin",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero) {
                moveTo(9f, 3f)
                horizontalLineTo(15f)
                lineTo(15.5f, 4.5f)
                horizontalLineTo(19f)
                verticalLineTo(6.5f)
                horizontalLineTo(5f)
                verticalLineTo(4.5f)
                horizontalLineTo(8.5f)
                close()
                moveTo(6.5f, 8f)
                horizontalLineTo(17.5f)
                lineTo(16.5f, 20f)
                curveTo(16.4f, 20.6f, 15.9f, 21f, 15.3f, 21f)
                horizontalLineTo(8.7f)
                curveTo(8.1f, 21f, 7.6f, 20.6f, 7.5f, 20f)
                close()
                moveTo(10f, 10.5f)
                verticalLineTo(18f)
                horizontalLineTo(11.5f)
                verticalLineTo(10.5f)
                close()
                moveTo(12.5f, 10.5f)
                verticalLineTo(18f)
                horizontalLineTo(14f)
                verticalLineTo(10.5f)
                close()
            }
        }.build()
    }

    val BioLeaf: ImageVector by lazy {
        ImageVector.Builder(
            name = "BioLeaf",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(17.5f, 3.5f)
                curveTo(12f, 3.5f, 7f, 6.8f, 5.5f, 12.2f)
                curveTo(4.8f, 14.8f, 5.5f, 17.2f, 6.8f, 18.8f)
                lineTo(4.5f, 21f)
                lineTo(5.9f, 22.4f)
                lineTo(8.3f, 20f)
                curveTo(9.8f, 20.8f, 11.8f, 21.1f, 14f, 20.4f)
                curveTo(19f, 18.8f, 21f, 13.2f, 20.5f, 5.5f)
                curveTo(20.4f, 4.3f, 19.2f, 3.5f, 17.5f, 3.5f)
                close()
                moveTo(9.2f, 17.2f)
                lineTo(15.8f, 10.2f)
                lineTo(17.1f, 11.5f)
                lineTo(10.5f, 18.5f)
                close()
            }
        }.build()
    }

    val PaperStack: ImageVector by lazy {
        ImageVector.Builder(
            name = "PaperStack",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(6f, 3f)
                horizontalLineTo(14.5f)
                lineTo(19f, 7.5f)
                verticalLineTo(19.5f)
                curveTo(19f, 20.3f, 18.3f, 21f, 17.5f, 21f)
                horizontalLineTo(6f)
                curveTo(5.2f, 21f, 4.5f, 20.3f, 4.5f, 19.5f)
                verticalLineTo(4.5f)
                curveTo(4.5f, 3.7f, 5.2f, 3f, 6f, 3f)
                close()
                moveTo(14f, 4.8f)
                verticalLineTo(8f)
                horizontalLineTo(17.2f)
                close()
                moveTo(7.5f, 11f)
                verticalLineTo(12.6f)
                horizontalLineTo(16f)
                verticalLineTo(11f)
                close()
                moveTo(7.5f, 14.5f)
                verticalLineTo(16.1f)
                horizontalLineTo(16f)
                verticalLineTo(14.5f)
                close()
            }
        }.build()
    }

    val YellowBag: ImageVector by lazy {
        ImageVector.Builder(
            name = "YellowBag",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(9.5f, 2.5f)
                horizontalLineTo(14.5f)
                lineTo(13.5f, 5.5f)
                horizontalLineTo(10.5f)
                close()
                moveTo(9.5f, 6.5f)
                horizontalLineTo(14.5f)
                curveTo(17.5f, 8.2f, 19f, 11.5f, 19f, 15.8f)
                curveTo(19f, 19f, 16.8f, 21f, 12f, 21f)
                curveTo(7.2f, 21f, 5f, 19f, 5f, 15.8f)
                curveTo(5f, 11.5f, 6.5f, 8.2f, 9.5f, 6.5f)
                close()
                moveTo(12f, 10.5f)
                lineTo(9.5f, 14.5f)
                horizontalLineTo(14.5f)
                close()
            }
        }.build()
    }

    val ChristmasTree: ImageVector by lazy {
        ImageVector.Builder(
            name = "ChristmasTree",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 2.5f)
                lineTo(7f, 9.5f)
                horizontalLineTo(9.8f)
                lineTo(5.8f, 15f)
                horizontalLineTo(9f)
                lineTo(5f, 19f)
                horizontalLineTo(10.8f)
                verticalLineTo(21.5f)
                horizontalLineTo(13.2f)
                verticalLineTo(19f)
                horizontalLineTo(19f)
                lineTo(15f, 15f)
                horizontalLineTo(18.2f)
                lineTo(14.2f, 9.5f)
                horizontalLineTo(17f)
                close()
            }
        }.build()
    }

    val RecyclingCentre: ImageVector by lazy {
        ImageVector.Builder(
            name = "RecyclingCentre",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 3f)
                lineTo(3f, 9.5f)
                verticalLineTo(20.5f)
                horizontalLineTo(9.5f)
                verticalLineTo(14f)
                horizontalLineTo(14.5f)
                verticalLineTo(20.5f)
                horizontalLineTo(21f)
                verticalLineTo(9.5f)
                close()
            }
        }.build()
    }

    val Globe: ImageVector by lazy {
        ImageVector.Builder(
            name = "Globe",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // Outer circle
                moveTo(12f, 3f)
                curveTo(16.97f, 3f, 21f, 7.03f, 21f, 12f)
                curveTo(21f, 16.97f, 16.97f, 21f, 12f, 21f)
                curveTo(7.03f, 21f, 3f, 16.97f, 3f, 12f)
                curveTo(3f, 7.03f, 7.03f, 3f, 12f, 3f)
                close()
                // Equator
                moveTo(3.5f, 12f)
                horizontalLineTo(20.5f)
                // Vertical meridian ellipse
                moveTo(12f, 3f)
                curveTo(14.8f, 5.8f, 14.8f, 18.2f, 12f, 21f)
                moveTo(12f, 3f)
                curveTo(9.2f, 5.8f, 9.2f, 18.2f, 12f, 21f)
            }
        }.build()
    }

    fun forCategory(categoryId: String): ImageVector {
        return when (categoryId) {
            "RM" -> ResidualBin
            "BIO" -> BioLeaf
            "P" -> PaperStack
            "PLASTIC" -> YellowBag
            "CH" -> ChristmasTree
            "WSZ" -> RecyclingCentre
            else -> ResidualBin
        }
    }
}

@Composable
fun CategoryIconBadge(
    categoryId: String,
    colorHex: String?,
    modifier: Modifier = Modifier,
    boxSize: Dp = 38.dp,
    iconSize: Dp = 20.dp
) {
    val accent = categoryAccentColor(colorHex, categoryId)
    val bgAlpha = if (LocalIsDarkTheme.current) 0.20f else 0.14f
    Box(
        modifier = modifier
            .size(boxSize)
            .clip(RoundedCornerShape(10.dp))
            .background(accent.copy(alpha = bgAlpha)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = WasteIcons.forCategory(categoryId),
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(iconSize)
        )
    }
}
