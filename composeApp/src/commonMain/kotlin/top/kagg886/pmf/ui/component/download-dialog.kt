package top.kagg886.pmf.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import top.kagg886.pmf.util.QuickSave

private val ZipPurple = Color(0xFF7B1FA2)
private val FolderBlue = Color(0xFF0D2C6B)

/** The download pop-up for galleries: save as one ZIP, or as a folder of pictures. */
@Composable
fun DownloadChoiceDialog() {
    val ask = QuickSave.ask ?: return
    val illust = ask.illust
    val base = "${illust.id}_${illust.title.take(30)}_${illust.pageCount}"
    AlertDialog(
        onDismissRequest = { QuickSave.ask = null },
        title = { Text("Download ${illust.pageCount} pictures") },
        text = {
            Column {
                Text(base, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SquareChoice(
                        label = "Download as ZIP",
                        icon = ZipIcon,
                        color = ZipPurple,
                        modifier = Modifier.weight(1f),
                    ) {
                        QuickSave.ask = null
                        QuickSave.launch(illust, null, ask.snack, QuickSave.GalleryMode.ZIP)
                    }
                    SquareChoice(
                        label = "Download gallery",
                        icon = FolderIcon,
                        color = FolderBlue,
                        modifier = Modifier.weight(1f),
                    ) {
                        QuickSave.ask = null
                        QuickSave.launch(illust, null, ask.snack, QuickSave.GalleryMode.FOLDER)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = { QuickSave.ask = null }) { Text("Cancel") } },
    )
}

@Composable
private fun SquareChoice(label: String, icon: ImageVector, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White),
        contentPadding = PaddingValues(8.dp),
        modifier = modifier.aspectRatio(1f),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(44.dp))
            Spacer(Modifier.height(8.dp))
            Text(
                label,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }
    }
}

/** A folder. */
val FolderIcon: ImageVector by lazy {
    ImageVector.Builder("Folder", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(10f, 4f)
            horizontalLineTo(4f)
            curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f)
            verticalLineToRelative(12f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            horizontalLineToRelative(16f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            verticalLineTo(8f)
            curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f)
            horizontalLineToRelative(-8f)
            close()
        }
    }.build()
}

/** A file with a zipper down its side. */
val ZipIcon: ImageVector by lazy {
    ImageVector.Builder("Zip", 24.dp, 24.dp, 24f, 24f).apply {
        // Page with a folded corner (outline).
        path(fill = SolidColor(Color.Black)) {
            moveTo(14f, 2f)
            horizontalLineTo(6f)
            curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f)
            verticalLineToRelative(16f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            horizontalLineToRelative(12f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            verticalLineTo(8f)
            close()
            moveTo(18f, 20f)
            horizontalLineTo(6f)
            verticalLineTo(4f)
            horizontalLineToRelative(7f)
            verticalLineToRelative(5f)
            horizontalLineToRelative(5f)
            close()
        }
        // Zipper teeth.
        path(fill = SolidColor(Color.Black)) {
            moveTo(9f, 4f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(2f)
            horizontalLineTo(9f)
            close()
            moveTo(11f, 6f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(-2f)
            close()
            moveTo(9f, 8f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(2f)
            horizontalLineTo(9f)
            close()
            moveTo(11f, 10f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(-2f)
            close()
            // Pull tab.
            moveTo(9f, 13f)
            horizontalLineToRelative(4f)
            verticalLineToRelative(5f)
            horizontalLineTo(9f)
            close()
        }
    }.build()
}
