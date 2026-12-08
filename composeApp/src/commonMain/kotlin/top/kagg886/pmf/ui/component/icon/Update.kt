package top.kagg886.pmf.ui.component.icon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** An arrow rising from a bar: "get the newer version". */
val UpdateIcon: ImageVector by lazy {
    ImageVector.Builder("Update", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(16f, 18f)
            verticalLineToRelative(2f)
            horizontalLineTo(8f)
            verticalLineToRelative(-2f)
            close()
            moveTo(11f, 7.99f)
            verticalLineTo(16f)
            horizontalLineToRelative(2f)
            verticalLineTo(7.99f)
            horizontalLineToRelative(3f)
            lineTo(12f, 4f)
            lineTo(8f, 7.99f)
            close()
        }
    }.build()
}
