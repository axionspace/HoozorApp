package ir.hozoor.app.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import uniffi.hozoor_core.Period

/** ابعاد رسمی Material 3 Expressive FloatingToolbarTokens: ارتفاع قرص 64dp، پدینگ افقی 8dp، فاصله 4dp، FAB گرد 56dp با فاصله 8dp */
@Composable
fun ExpressiveAttendanceToolbar(
    selectedPeriod: Period, onResetAllPresent: () -> Unit, onCopyFromPrevious: () -> Unit,
    onAddStudent: () -> Unit, onOpenExportSheet: () -> Unit, onImportFile: () -> Unit, modifier: Modifier = Modifier
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer, shadowElevation = 6.dp, tonalElevation = 4.dp, modifier = Modifier.height(64.dp)) {
            Row(modifier = Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = onResetAllPresent) { Icon(Icons.Rounded.DoneAll, "همه حاضر") }
                IconButton(onClick = onCopyFromPrevious, enabled = selectedPeriod != Period.FIRST) { Icon(Icons.Rounded.ContentCopy, "کپی زنگ قبل") }
                IconButton(onClick = onAddStudent) { Icon(Icons.Rounded.PersonAdd, "افزودن دانش‌آموز") }
                IconButton(onClick = onOpenExportSheet) { Icon(Icons.Rounded.Share, "مرکز ارسال، مخاطبین و پشتیبان") }
            }
        }
        FloatingActionButton(onClick = onImportFile, shape = CircleShape, containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Rounded.UploadFile, "ورود اکسل یا CSV")
        }
    }
}
