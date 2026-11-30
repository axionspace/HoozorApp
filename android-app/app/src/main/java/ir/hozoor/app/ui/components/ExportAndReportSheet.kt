package ir.hozoor.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.launch
import uniffi.hozoor_core.AttendanceStatus
import uniffi.hozoor_core.BackupStats
import uniffi.hozoor_core.GradeCategory
import uniffi.hozoor_core.PeriodSummary
import uniffi.hozoor_core.PrincipalReportBundle
import uniffi.hozoor_core.SavedContact
import uniffi.hozoor_core.StudentAttendanceRow

/**
 * پنل نیمه‌باز و قابل تمام‌صفحه‌شدن بدون گلیچ:
 * - ارتفاع ثابت fillMaxHeight(0.94f) از فریم صفر تا انیمیشن بازشدن و انکرها هرگز خراب نشوند
 * - استفاده از LazyColumn برای هماهنگی کامل با NestedScrollِ ModalBottomSheet (اسکرول روان و کشیدن نرم تا تمام‌صفحه)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportAndReportSheet(
    report: PrincipalReportBundle?, summary: PeriodSummary, students: List<StudentAttendanceRow>,
    savedContacts: List<SavedContact>, backupStats: BackupStats?, gradeCategories: List<GradeCategory>,
    wholeSchool: Boolean, recipientName: String, recipientPhone: String, feedbackMessage: String?,
    onToggleWholeSchool: (Boolean) -> Unit, onRecipientPhoneChange: (String) -> Unit, onPickPhoneContact: () -> Unit,
    onSelectSavedContact: (SavedContact) -> Unit, onSaveCurrentContact: (String, String) -> Unit, onDeleteSavedContact: (Long) -> Unit,
    onLoadPeriodGroupMessage: (AttendanceStatus, (String) -> Unit) -> Unit,
    onSendSms: (String, String) -> Unit, onSendWhatsApp: (String, String) -> Unit, onShareText: (String) -> Unit, onCopyText: (String) -> Unit,
    onNotifyParentSms: (StudentAttendanceRow) -> Unit, onNotifyParentWhatsApp: (StudentAttendanceRow) -> Unit,
    onExportDailyExcel: () -> Unit, onExportGradebookByCategory: (Long) -> Unit, onExportCsv: () -> Unit, onExportTemplateExcel: () -> Unit,
    onSaveBackupToDevice: () -> Unit, onShareBackupJson: () -> Unit, onRestoreBackupJson: () -> Unit, onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val scope = rememberCoroutineScope()
    var msgMode by remember { mutableIntStateOf(0) }
    var editableText by remember { mutableStateOf("") }
    var contactLabel by remember(recipientName) { mutableStateOf(recipientName.ifBlank { "مدیر" }) }
    var showGradeExportPicker by remember { mutableStateOf(false) }

    LaunchedEffect(report, msgMode) {
        when (msgMode) { 0 -> editableText = report?.fullText.orEmpty(); 1 -> editableText = report?.smsText.orEmpty() }
    }

    val flaggedStudents = remember(students) {
        students.filter { it.currentStatus in listOf(AttendanceStatus.ABSENT, AttendanceStatus.LATE, AttendanceStatus.LEFT_CLASS) && it.mobile.isNotBlank() }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.fillMaxWidth().fillMaxHeight(0.94f).imePadding().navigationBarsPadding()) {
            // هدر ثابت پنل با دکمه یک‌کلیکی تمام‌صفحه کردن در حالت نیمه‌باز
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("مرکز ارسال، مخاطبین و خروجی", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                if (sheetState.currentValue != SheetValue.Expanded) {
                    IconButton(onClick = { scope.launch { sheetState.expand() } }) {
                        Icon(Icons.Rounded.OpenInFull, "تمام‌صفحه", modifier = Modifier.size(19.dp))
                    }
                }
            }

            if (report == null) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 2.dp))
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!feedbackMessage.isNullOrBlank()) {
                    item(key = "fb") {
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                            Text(feedbackMessage, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(10.dp))
                        }
                    }
                }

                item(key = "recipient") {
                    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("گیرنده پیام", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                                FilledTonalButton(onClick = onPickPhoneContact, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                                    Icon(Icons.Rounded.Contacts, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(5.dp)); Text("از مخاطبین گوشی", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            if (savedContacts.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(savedContacts, key = { it.id }) { c ->
                                        InputChip(
                                            selected = c.phone == recipientPhone,
                                            onClick = { onSelectSavedContact(c) },
                                            label = { Text("${c.name} (${toPersianDigits(c.phone.takeLast(4))})") },
                                            trailingIcon = {
                                                IconButton(onClick = { onDeleteSavedContact(c.id) }, modifier = Modifier.size(32.dp)) {
                                                    Icon(Icons.Rounded.Close, "حذف مخاطب", modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(value = recipientPhone, onValueChange = onRecipientPhoneChange, label = { Text("شماره گیرنده") }, placeholder = { Text("0917xxxxxxx") }, leadingIcon = { Icon(Icons.Rounded.Phone, null) }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1.3f))
                                OutlinedTextField(value = contactLabel, onValueChange = { contactLabel = it }, label = { Text("نام") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(0.8f))
                                IconButton(onClick = { onSaveCurrentContact(contactLabel, recipientPhone) }) { Icon(Icons.Rounded.BookmarkAdd, "ذخیره مخاطب", tint = MaterialTheme.colorScheme.primary) }
                            }
                        }
                    }
                }

                item(key = "modes") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = !wholeSchool, onClick = { onToggleWholeSchool(false); msgMode = 0 }, label = { Text("کلاس فعلی") })
                            FilterChip(selected = wholeSchool, onClick = { onToggleWholeSchool(true); msgMode = 0 }, label = { Text("کل کلاس‌ها") })
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item { FilterChip(selected = msgMode == 0, onClick = { msgMode = 0 }, label = { Text("گزارش کامل روز") }) }
                            item { FilterChip(selected = msgMode == 1, onClick = { msgMode = 1 }, label = { Text("پیامک فشرده روز") }) }
                            item { FilterChip(selected = msgMode == 2, onClick = { onLoadPeriodGroupMessage(AttendanceStatus.ABSENT) { msgMode = 2; editableText = it } }, label = { Text("غیبت این زنگ (${toPersianDigits(summary.absent.toString())})") }) }
                            item { FilterChip(selected = msgMode == 3, onClick = { onLoadPeriodGroupMessage(AttendanceStatus.LATE) { msgMode = 3; editableText = it } }, label = { Text("تأخیر (${toPersianDigits(summary.late.toString())})") }) }
                            item { FilterChip(selected = msgMode == 4, onClick = { onLoadPeriodGroupMessage(AttendanceStatus.LEFT_CLASS) { msgMode = 4; editableText = it } }, label = { Text("خروج از کلاس (${toPersianDigits(summary.leftClass.toString())})") }) }
                        }
                    }
                }

                item(key = "msg_editor") {
                    // بدون maxLines محدود تا اسکرول داخلی کادر با اسکرول LazyColumn تداخل نکند
                    OutlinedTextField(
                        value = editableText, onValueChange = { editableText = it },
                        label = { Text("متن آماده ارسال (قابل ویرایش دستی)") },
                        minLines = 3, maxLines = 40,
                        shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()
                    )
                }

                item(key = "send_btns") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(onClick = { onSendSms(recipientPhone, editableText) }, enabled = editableText.isNotBlank(), modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)) { Icon(Icons.Rounded.Sms, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("پیامک عادی", maxLines = 1) }
                            Button(onClick = { onSendWhatsApp(recipientPhone, editableText) }, enabled = editableText.isNotBlank(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A), contentColor = Color.White), modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)) { Icon(Icons.Rounded.Chat, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("واتساپ", maxLines = 1) }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilledTonalButton(onClick = { onShareText(editableText) }, enabled = editableText.isNotBlank(), modifier = Modifier.weight(1.3f)) { Icon(Icons.Rounded.Send, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(5.dp)); Text("شاد / ایتا / بله / سایر") }
                            OutlinedButton(onClick = { onCopyText(editableText) }, enabled = editableText.isNotBlank(), modifier = Modifier.weight(0.7f)) { Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("کپی") }
                        }
                    }
                }

                if (flaggedStudents.isNotEmpty()) {
                    item(key = "parents_hdr") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            HorizontalDivider()
                            Text("اطلاع‌رسانی مستقیم به اولیا (${toPersianDigits(flaggedStudents.size.toString())} نفر)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    items(flaggedStudents, key = { "p_${it.studentId}" }) { st ->
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${st.firstName} ${st.lastName}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    val sub = when {
                                        st.currentStatus == AttendanceStatus.LEFT_CLASS && st.eventTime.isNotBlank() -> "خروج ساعت ${toPersianDigits(st.eventTime)}"
                                        st.currentStatus == AttendanceStatus.LATE && st.eventTime.contains(":") -> "تأخیر ساعت ${toPersianDigits(st.eventTime)}"
                                        st.currentStatus == AttendanceStatus.LATE && st.eventTime.isNotBlank() -> "تأخیر ${toPersianDigits(st.eventTime)} دقیقه"
                                        else -> statusLabelFa(st.currentStatus)
                                    }
                                    Text(sub, style = MaterialTheme.typography.labelSmall, color = statusPrimaryColor(st.currentStatus))
                                }
                                IconButton(onClick = { onNotifyParentSms(st) }) { Icon(Icons.Rounded.Sms, "پیامک ولی", tint = MaterialTheme.colorScheme.primary) }
                                IconButton(onClick = { onNotifyParentWhatsApp(st) }) { Icon(Icons.Rounded.Chat, "واتساپ ولی", tint = Color(0xFF16A34A)) }
                            }
                        }
                    }
                }

                item(key = "exports") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HorizontalDivider()
                        Text("خروجی اکسل و CSV", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = onExportDailyExcel, modifier = Modifier.weight(1f)) { Icon(Icons.Rounded.TableChart, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("اکسل حضور") }
                            FilledTonalButton(onClick = { showGradeExportPicker = true }, modifier = Modifier.weight(1f)) { Icon(Icons.Rounded.Grade, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("اکسل نمرات") }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onExportCsv, modifier = Modifier.weight(1f)) { Icon(Icons.Rounded.Description, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("فایل CSV") }
                            OutlinedButton(onClick = onExportTemplateExcel, modifier = Modifier.weight(1f)) { Icon(Icons.Rounded.Download, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("نمونه اکسل") }
                        }
                    }
                }

                item(key = "backup") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HorizontalDivider()
                        Text("پشتیبان‌گیری کلی (دانش‌آموزان، حضور، نمرات، یادداشت‌ها و برنامه)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        if (backupStats != null) {
                            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "${toPersianDigits(backupStats.studentsCount.toString())} دانش‌آموز • ${toPersianDigits(backupStats.attendanceCount.toString())} حضور • ${toPersianDigits(backupStats.gradesCount.toString())} نمره • ${toPersianDigits(backupStats.notesCount.toString())} یادداشت",
                                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = onSaveBackupToDevice, modifier = Modifier.weight(1f)) { Icon(Icons.Rounded.Save, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("ذخیره در گوشی") }
                            FilledTonalButton(onClick = onShareBackupJson, modifier = Modifier.weight(1f)) { Icon(Icons.Rounded.Backup, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("ارسال پشتیبان") }
                        }
                        OutlinedButton(onClick = onRestoreBackupJson, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Rounded.Restore, null); Spacer(Modifier.width(6.dp)); Text("بازیابی کامل از پشتیبان JSON") }
                    }
                }
            }
        }
    }

    if (showGradeExportPicker) {
        Dialog(onDismissRequest = { showGradeExportPicker = false }) {
            Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, tonalElevation = 8.dp) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Grade, null, tint = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(8.dp))
                        Column {
                            Text("خروجی اکسل نمرات", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                            Text("کل عناوین یا یک عنوان مشخص را انتخاب کنید", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Button(onClick = { showGradeExportPicker = false; onExportGradebookByCategory(0L) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                        Icon(Icons.Rounded.TableChart, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("اکسل کل (همه عناوین)", fontWeight = FontWeight.ExtraBold)
                    }
                    HorizontalDivider()
                    Text("خروجی بر اساس عنوان:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(gradeCategories, key = { it.id }) { cat ->
                            Surface(onClick = { showGradeExportPicker = false; onExportGradebookByCategory(cat.id) }, shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(cat.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    Icon(Icons.Rounded.ChevronLeft, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    OutlinedButton(onClick = { showGradeExportPicker = false }, modifier = Modifier.fillMaxWidth()) { Text("انصراف") }
                }
            }
        }
    }
}

fun statusLabelFa(st: AttendanceStatus): String = when (st) {
    AttendanceStatus.ABSENT -> "غایب"; AttendanceStatus.LATE -> "تأخیر"; AttendanceStatus.EXCUSED -> "غیبت موجه"; AttendanceStatus.LEFT_CLASS -> "خروج از کلاس"; else -> "حاضر"
}
