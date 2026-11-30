package ir.hozoor.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.hozoor.app.ui.components.ClassCategorySelector
import ir.hozoor.app.ui.components.ExportAndReportSheet
import ir.hozoor.app.ui.components.ExpressiveAttendanceToolbar
import ir.hozoor.app.ui.components.JalaliDatePickerDialog
import ir.hozoor.app.ui.components.PeriodSelector
import ir.hozoor.app.ui.components.QuickGradeDialog
import ir.hozoor.app.ui.components.SessionNoteDialog
import ir.hozoor.app.ui.components.SettingsSheet
import ir.hozoor.app.ui.components.StudentAttendanceCard
import ir.hozoor.app.ui.components.StudentEditDialog
import ir.hozoor.app.ui.components.TimeWheelDialog
import ir.hozoor.app.ui.components.toPersianDigits
import ir.hozoor.app.ui.state.AttendanceViewModel
import ir.hozoor.app.ui.theme.StatusColors
import ir.hozoor.app.util.FileShareHelper
import uniffi.hozoor_core.AttendanceStatus
import uniffi.hozoor_core.Period
import uniffi.hozoor_core.PeriodSummary
import uniffi.hozoor_core.StudentAttendanceRow

private val IMPORT_MIMES = arrayOf(
    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
    "application/vnd.ms-excel", "text/csv", "text/comma-separated-values", "application/csv", "text/plain"
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AttendanceScreen(viewModel: AttendanceViewModel, isDarkTheme: Boolean) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    var showExportSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showSessionNoteDialog by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingStudent by remember { mutableStateOf<StudentAttendanceRow?>(null) }
    var timedStatusTarget by remember { mutableStateOf<Pair<StudentAttendanceRow, AttendanceStatus>?>(null) }
    var gradingStudent by remember { mutableStateOf<StudentAttendanceRow?>(null) }
    var deletingStudent by remember { mutableStateOf<StudentAttendanceRow?>(null) }
    var showDeleteClassDialog by remember { mutableStateOf(false) }
    var pendingBackupBytes by remember { mutableStateOf<ByteArray?>(null) }

    // مخفی شدن نرم نوار ابزار پایین هنگام اسکرول به پایین و ظاهر شدن دوباره هنگام اسکرول به بالا
    var toolbarVisible by remember { mutableStateOf(true) }
    val dailyListState = rememberLazyListState()
    val toolbarScrollConn = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -8f) toolbarVisible = false
                else if (available.y > 8f) toolbarVisible = true
                return Offset.Zero
            }
        }
    }
    LaunchedEffect(state.selectedClass, state.selectedPeriod, state.activeTab) { toolbarVisible = true }

    val flaggedCount = state.summary.absent + state.summary.late + state.summary.excused + state.summary.leftClass
    val displayedStudents = remember(state.students, state.filterOnlyFlagged) {
        if (!state.filterOnlyFlagged) state.students
        else state.students.filter { it.currentStatus != AttendanceStatus.PRESENT && it.currentStatus != AttendanceStatus.UNMARKED }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        val name = FileShareHelper.resolveFileName(context, uri)
        context.contentResolver.openInputStream(uri)?.use { s -> viewModel.importFileBytes(name, s.readBytes(), true) }
    }

    val contactPicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val uri = res.data?.data ?: return@rememberLauncherForActivityResult
        val picked = FileShareHelper.extractPhoneContact(context, uri)
        if (picked != null) viewModel.saveContact(picked.first, "مخاطب", picked.second)
        else viewModel.setSheetFeedback("شماره معتبری برای این مخاطب پیدا نشد")
    }

    val saveBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val b = pendingBackupBytes; pendingBackupBytes = null
        if (uri != null && b != null) {
            runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(b) }; viewModel.showMessage("پشتیبان کامل در گوشی ذخیره شد") }
                .onFailure { viewModel.showMessage("خطا در ذخیره فایل") }
        }
    }

    val restorePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        context.contentResolver.openInputStream(uri)?.use { s -> viewModel.restoreBackupJson(s.bufferedReader(Charsets.UTF_8).readText()) }
    }

    fun periodLabelFa(p: Period) = when (p) { Period.FIRST -> "زنگ اول"; Period.SECOND -> "زنگ دوم"; Period.THIRD -> "زنگ سوم"; Period.FOURTH -> "زنگ چهارم" }

    fun currentClassTitle(): String = buildString {
        if (state.selectedMajor.isNotBlank()) append("${state.selectedMajor} - ")
        append("پایه ${state.selectedGrade}")
        if (state.sectionsForSelection.size > 1) append(" شعبه ${toPersianDigits(state.selectedSection.toString())}")
    }

    fun buildStudentNotice(s: StudentAttendanceRow, st: AttendanceStatus): String {
        val nPart = if (s.note.isNotBlank()) " (${s.note})" else ""
        val statusText = when (st) {
            AttendanceStatus.LATE -> {
                val tStr = when { s.eventTime.isBlank() -> "با تأخیر"; s.eventTime.contains(":") -> "با تأخیر (ساعت ${toPersianDigits(s.eventTime)})"; else -> "با ${toPersianDigits(s.eventTime)} دقیقه تأخیر" }
                "$tStr$nPart حاضر شده است"
            }
            AttendanceStatus.LEFT_CLASS -> {
                val tStr = if (s.eventTime.isNotBlank()) " ساعت ${toPersianDigits(s.eventTime)}" else ""
                "از کلاس خارج شده$tStr$nPart"
            }
            AttendanceStatus.EXCUSED -> "دارای غیبت موجه بوده است"
            else -> "غایب بوده است"
        }
        val les = if (state.lessonName.isNotBlank()) "در درس ${state.lessonName} " else ""
        val tch = if (state.teacherName.isNotBlank()) " با دبیر ${state.teacherName}" else ""
        return "سلام علیکم، دانش‌آموز ${s.firstName} ${s.lastName}، فرزند ${s.fatherName.ifBlank { "ثبت نشده" }}، ${currentClassTitle()}، ${les}مورخه ${state.jalaliDate} (${periodLabelFa(state.selectedPeriod)})$tch $statusText."
    }

    LaunchedEffect(state.snackbarMessage) {
        state.snackbarMessage?.let { snackbar.showSnackbar(it); viewModel.clearSnackbar() }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }, containerColor = MaterialTheme.colorScheme.background) { pad ->
        Box(modifier = Modifier.fillMaxSize().padding(pad)) {
            Column(modifier = Modifier.fillMaxSize()) {
                // هدر تمیز با کپسول 38dp خوش‌دست و کمی پایین‌تر
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(state.selectedClass?.schoolName?.ifBlank { "سامانه حضور و غیاب" } ?: "سامانه حضور و غیاب", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(state.jalaliDate, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                        tonalElevation = 2.dp,
                        modifier = Modifier.padding(top = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Box(modifier = Modifier.size(38.dp).clip(CircleShape).clickable { viewModel.toggleDarkMode(isDarkTheme) }, contentAlignment = Alignment.Center) {
                                Icon(if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode, "حالت تاریک یا روشن", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
                            }
                            Box(modifier = Modifier.width(1.dp).height(18.dp).background(MaterialTheme.colorScheme.outlineVariant))
                            Box(modifier = Modifier.size(38.dp).clip(CircleShape).clickable { showSettingsSheet = true }, contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Settings, "تنظیمات", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilledTonalButton(onClick = { showDatePicker = true }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.CalendarMonth, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(5.dp)); Text("تقویم شمسی", maxLines = 1)
                    }
                    IconButton(onClick = { viewModel.shiftDate(-1) }) { Icon(Icons.Rounded.ChevronRight, "روز قبل") }
                    IconButton(onClick = { viewModel.shiftDate(1) }) { Icon(Icons.Rounded.ChevronLeft, "روز بعد") }
                    val hasNoteToday = state.sessionTopic.isNotBlank() || state.sessionHomework.isNotBlank()
                    if (state.classes.isNotEmpty()) {
                        OutlinedButton(onClick = { showSessionNoteDialog = true }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                            Icon(Icons.Rounded.EventNote, null, modifier = Modifier.size(16.dp), tint = if (hasNoteToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(4.dp))
                            Text(if (hasNoteToday) "یادداشت ✓" else "یادداشت جلسه", maxLines = 1)
                        }
                    }
                }

                AnimatedVisibility(visible = state.autoScheduleBanner.isNotBlank()) {
                    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 3.dp)) {
                        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(state.autoScheduleBanner, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            IconButton(onClick = viewModel::dismissAutoBanner, modifier = Modifier.size(28.dp)) { Icon(Icons.Rounded.Close, "بستن", modifier = Modifier.size(16.dp)) }
                        }
                    }
                }

                if (state.classes.isNotEmpty()) {
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = state.activeTab == 0, onClick = { viewModel.switchTab(0) }, label = { Text("حضور روزانه", maxLines = 1) }, modifier = Modifier.weight(1f))
                        FilterChip(selected = state.activeTab == 1, onClick = { viewModel.switchTab(1) }, label = { Text("دفتر نمره", maxLines = 1) }, modifier = Modifier.weight(1f))
                        FilterChip(selected = state.activeTab == 2, onClick = { viewModel.switchTab(2) }, label = { Text("آمار و ماهانه", maxLines = 1) }, modifier = Modifier.weight(1f))
                    }
                }

                when {
                    state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator() }
                    state.classes.isEmpty() -> EmptyImportState(
                        onImportClick = { filePicker.launch(IMPORT_MIMES) },
                        onLoadSampleClick = { runCatching { context.assets.open("sample_school.csv").use { s -> viewModel.importFileBytes("sample_school.csv", s.readBytes(), true) } } },
                        onDownloadTemplate = { viewModel.exportTemplateExcel { n, b -> FileShareHelper.shareBytesAsFile(context, n, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", b, "نمونه Excel") } },
                        onRestoreBackup = { restorePicker.launch(arrayOf("application/json", "text/plain", "*/*")) }
                    )
                    else -> {
                        AnimatedContent(state.activeTab, transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) }, label = "tabs") { tab ->
                            when (tab) {
                                1 -> GradebookContent(
                                    majors = state.majors, selectedMajor = state.selectedMajor, grades = state.gradesForSelection, selectedGrade = state.selectedGrade,
                                    sections = state.sectionsForSelection, selectedSection = state.selectedSection,
                                    onSelectMajor = viewModel::selectMajor, onSelectGrade = viewModel::selectGrade, onSelectSection = viewModel::selectSection,
                                    categories = state.gradeCategories, selectedCategoryId = state.selectedGradeCategoryId, studentGrades = state.classGrades,
                                    searchQuery = state.gradebookSearchQuery, onSearchChange = viewModel::updateGradebookSearch,
                                    onSelectCategory = viewModel::selectGradeCategory, onAddCategory = viewModel::addGradeCategory,
                                    onDeleteCategory = viewModel::deleteGradeCategory, onSaveGrade = viewModel::setStudentGrade,
                                    onExportGradebookByCategory = { catId -> viewModel.exportGradebookExcel(catId) { n, b -> FileShareHelper.shareBytesAsFile(context, n, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", b, "اکسل دفتر نمره") } }
                                )
                                2 -> MonthlyReportContent(
                                    majors = state.majors, selectedMajor = state.selectedMajor, grades = state.gradesForSelection, selectedGrade = state.selectedGrade,
                                    sections = state.sectionsForSelection, selectedSection = state.selectedSection,
                                    onSelectMajor = viewModel::selectMajor, onSelectGrade = viewModel::selectGrade, onSelectSection = viewModel::selectSection,
                                    analytics = state.classAnalytics, report = state.monthlyReport, searchQuery = state.monthlySearchQuery, onSearchChange = viewModel::updateMonthlySearch,
                                    sortByAbsence = state.sortMonthlyByAbsence, onShiftMonth = viewModel::shiftJalaliMonth, onToggleSort = viewModel::toggleMonthlySort,
                                    onInspectStudent = viewModel::openStudentMonthlyDetails, inspectingStudent = state.inspectingMonthlyStudent, inspectingEvents = state.inspectingMonthlyEvents,
                                    onDismissInspect = viewModel::closeStudentMonthlyDetails,
                                    onExportExcel = { viewModel.exportMonthlyExcel { n, b -> FileShareHelper.shareBytesAsFile(context, n, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", b, "اکسل ماهانه") } },
                                    onExportCsv = { viewModel.exportMonthlyCsv { n, b -> FileShareHelper.shareBytesAsFile(context, n, "text/csv", b, "CSV ماهانه") } },
                                    onRequestDeleteClass = { showDeleteClassDialog = true }
                                )
                                else -> LazyColumn(
                                    state = dailyListState,
                                    modifier = Modifier.fillMaxSize().nestedScroll(toolbarScrollConn),
                                    contentPadding = PaddingValues(bottom = 112.dp, top = 2.dp)
                                ) {
                                    item(key = "cat_grid") {
                                        ClassCategorySelector(state.majors, state.selectedMajor, state.gradesForSelection, state.selectedGrade, state.sectionsForSelection, state.selectedSection, viewModel::selectMajor, viewModel::selectGrade, viewModel::selectSection)
                                    }
                                    item(key = "p_bar") {
                                        Spacer(Modifier.height(6.dp))
                                        PeriodSelector(state.selectedPeriod, viewModel::selectPeriod)
                                        SummaryHeaderCard(state.summary)

                                        val noteBanner = when {
                                            state.sessionTopic.isNotBlank() || state.sessionHomework.isNotBlank() ->
                                                buildString { append("تدریس امروز: ${state.sessionTopic.ifBlank { "—" }}"); if (state.sessionHomework.isNotBlank()) append(" | تکلیف: ${state.sessionHomework}") }
                                            state.lastSessionHint.isNotBlank() -> state.lastSessionHint
                                            else -> ""
                                        }
                                        if (noteBanner.isNotBlank()) {
                                            Surface(onClick = { showSessionNoteDialog = true }, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 3.dp)) {
                                                Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(if (state.sessionTopic.isNotBlank()) Icons.Rounded.EventNote else Icons.Rounded.History, null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(7.dp))
                                                    Text(noteBanner, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                        }

                                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedTextField(
                                                value = state.searchQuery, onValueChange = viewModel::updateSearch,
                                                placeholder = { Text("جستجو...") }, leadingIcon = { Icon(Icons.Rounded.Search, null) },
                                                trailingIcon = { if (state.searchQuery.isNotEmpty()) IconButton(onClick = { viewModel.updateSearch("") }) { Icon(Icons.Rounded.Close, "پاک") } },
                                                singleLine = true, shape = RoundedCornerShape(20.dp), modifier = Modifier.weight(1f)
                                            )
                                            FilterChip(
                                                selected = state.filterOnlyFlagged, onClick = viewModel::toggleFilterOnlyFlagged,
                                                leadingIcon = { Icon(Icons.Rounded.FilterList, null, modifier = Modifier.size(16.dp)) },
                                                label = { Text("غایب/تأخیر (${toPersianDigits(flaggedCount.toString())})", maxLines = 1) }
                                            )
                                        }
                                    }

                                    if (displayedStudents.isEmpty() && state.filterOnlyFlagged) {
                                        item(key = "all_present_empty") {
                                            Surface(shape = RoundedCornerShape(20.dp), color = StatusColors.Present.copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                                                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(Icons.Rounded.CheckCircle, null, tint = StatusColors.Present); Spacer(Modifier.width(10.dp))
                                                    Text("در این زنگ همه دانش‌آموزان حاضر هستند!", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }

                                    itemsIndexed(displayedStudents, key = { _, s -> s.studentId }, contentType = { _, _ -> "stu" }) { idx, stu ->
                                        StudentAttendanceCard(
                                            indexInClass = idx + 1, student = stu, selectedPeriod = state.selectedPeriod,
                                            onStatusChange = { viewModel.setStudentStatus(stu.studentId, it) },
                                            onRequestTimedStatus = { st -> timedStatusTarget = stu to st },
                                            onSendIndividualNotice = { s, st ->
                                                val phone = state.principalPhone.ifBlank { s.mobile }
                                                FileShareHelper.openSmsApp(context, phone, buildStudentNotice(s, st))
                                            },
                                            onCallParent = { ph -> context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$ph"))) },
                                            onQuickGrade = { gradingStudent = it },
                                            onEditStudent = { editingStudent = it },
                                            onDeleteStudent = { deletingStudent = it }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // نوار شناور پایین با انیمیشن مخفی‌شدن هنگام اسکرول به پایین و برگشتن هنگام اسکرول به بالا
            AnimatedVisibility(
                visible = state.activeTab == 0 && state.classes.isNotEmpty() && toolbarVisible,
                enter = slideInVertically(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium)) { it * 2 } + fadeIn(tween(180)),
                exit = slideOutVertically(tween(200)) { it * 2 } + fadeOut(tween(140)),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp)
            ) {
                ExpressiveAttendanceToolbar(
                    selectedPeriod = state.selectedPeriod,
                    onResetAllPresent = viewModel::resetAllToPresent,
                    onCopyFromPrevious = viewModel::copyFromPreviousPeriod,
                    onAddStudent = { showAddDialog = true },
                    onOpenExportSheet = { viewModel.prepareExportSheet(false); showExportSheet = true },
                    onImportFile = { filePicker.launch(IMPORT_MIMES) }
                )
            }
        }
    }

    if (showSettingsSheet) {
        SettingsSheet(
            teacherName = state.teacherName, lessonName = state.lessonName,
            dynamicColorEnabled = state.dynamicColorEnabled, autoScheduleEnabled = state.autoScheduleEnabled,
            classes = state.classes, bellTimes = state.bellTimes, weeklySchedule = state.weeklySchedule,
            onTeacherNameChange = viewModel::updateTeacherName, onLessonNameChange = viewModel::updateLessonName,
            onToggleDynamicColor = viewModel::toggleDynamicColor, onToggleAutoSchedule = viewModel::toggleAutoSchedule,
            onApplyScheduleNow = { viewModel.applySmartScheduleNow(); showSettingsSheet = false },
            onSaveBellTime = viewModel::setBellTime, onSetScheduleSlot = viewModel::setScheduleSlot,
            onClearScheduleSlot = viewModel::clearScheduleSlot, onDismiss = { showSettingsSheet = false }
        )
    }

    if (showSessionNoteDialog) {
        SessionNoteDialog(currentClassTitle(), "${state.jalaliDate} • ${periodLabelFa(state.selectedPeriod)}", state.lastSessionHint, state.sessionTopic, state.sessionHomework, viewModel::saveSessionNote) { showSessionNoteDialog = false }
    }
    if (showDatePicker) {
        val ym = remember(state.selectedDate) { viewModel.currentDateJalaliYearMonth() }
        JalaliDatePickerDialog(ym.year, ym.month, state.selectedDate.toString(), viewModel::getJalaliCalendarGrid, viewModel::selectDateIso) { showDatePicker = false }
    }
    timedStatusTarget?.let { (stu, targetStatus) ->
        TimeWheelDialog(stu, targetStatus, { v, r -> viewModel.setStudentStatus(stu.studentId, targetStatus, v, r) }) { timedStatusTarget = null }
    }
    gradingStudent?.let { stu ->
        QuickGradeDialog("${stu.firstName} ${stu.lastName}", state.gradeCategories, state.selectedGradeCategoryId, stu.latestGrade, "", { cid, sc, nt -> viewModel.setStudentGrade(stu.studentId, cid, sc, nt) }) { gradingStudent = null }
    }
    if (showAddDialog) StudentEditDialog(null, { f, l, fa, nid, mob -> viewModel.addStudentToCurrentClass(f, l, fa, nid, mob) }) { showAddDialog = false }
    editingStudent?.let { st -> StudentEditDialog(st, { f, l, fa, nid, mob -> viewModel.updateStudent(st.studentId, f, l, fa, nid, mob) }) { editingStudent = null } }
    deletingStudent?.let { st ->
        AlertDialog(
            onDismissRequest = { deletingStudent = null }, title = { Text("حذف دانش‌آموز") },
            text = { Text("آیا «${st.firstName} ${st.lastName}» و سوابقش حذف شوند؟") },
            confirmButton = { TextButton(onClick = { viewModel.deleteStudent(st.studentId); deletingStudent = null }) { Text("حذف", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { deletingStudent = null }) { Text("انصراف") } }
        )
    }
    if (showDeleteClassDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteClassDialog = false }, title = { Text("حذف کامل کلاس") },
            text = { Text("تمام دانش‌آموزان و سوابق این کلاس حذف می‌شوند. ادامه می‌دهید؟") },
            confirmButton = { TextButton(onClick = { viewModel.deleteCurrentClass(); showDeleteClassDialog = false }) { Text("حذف کلاس", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { showDeleteClassDialog = false }) { Text("انصراف") } }
        )
    }

    if (showExportSheet) {
        ExportAndReportSheet(
            report = state.principalReport, summary = state.summary, students = state.students, savedContacts = state.savedContacts,
            backupStats = state.backupStats, gradeCategories = state.gradeCategories, wholeSchool = state.reportWholeSchool,
            recipientName = state.recipientName, recipientPhone = state.principalPhone, feedbackMessage = state.sheetFeedback,
            onToggleWholeSchool = { viewModel.prepareExportSheet(it) }, onRecipientPhoneChange = viewModel::updatePrincipalPhone,
            onPickPhoneContact = {
                runCatching { contactPicker.launch(FileShareHelper.createPickPhoneContactIntent(context)) }
                    .onFailure {
                        runCatching { contactPicker.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)) }
                            .onFailure { viewModel.setSheetFeedback("اپلیکیشن مخاطبین پیدا نشد؛ شماره را دستی وارد کنید.") }
                    }
            },
            onSelectSavedContact = { c -> viewModel.updateRecipient(c.name, c.phone) }, onSaveCurrentContact = { n, p -> viewModel.saveContact(n, "", p) },
            onDeleteSavedContact = viewModel::deleteContact, onLoadPeriodGroupMessage = viewModel::generatePeriodGroupMessage,
            onSendSms = { ph, txt -> if (!FileShareHelper.openSmsApp(context, ph, txt)) viewModel.setSheetFeedback("برنامه پیامک باز نشد") },
            onSendWhatsApp = { ph, txt -> FileShareHelper.openWhatsApp(context, ph, txt) },
            onShareText = { txt -> FileShareHelper.shareText(context, txt, "ارسال گزارش") },
            onCopyText = { txt -> FileShareHelper.copyToClipboard(context, "گزارش", txt); viewModel.showMessage("متن کپی شد"); showExportSheet = false },
            onNotifyParentSms = { st -> FileShareHelper.openSmsApp(context, st.mobile, buildStudentNotice(st, st.currentStatus)) },
            onNotifyParentWhatsApp = { st -> FileShareHelper.openWhatsApp(context, st.mobile, buildStudentNotice(st, st.currentStatus)) },
            onExportDailyExcel = { viewModel.exportDailyExcel(state.reportWholeSchool) { n, b -> FileShareHelper.shareBytesAsFile(context, n, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", b, "اکسل حضور") } },
            onExportGradebookByCategory = { catId -> viewModel.exportGradebookExcel(catId) { n, b -> FileShareHelper.shareBytesAsFile(context, n, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", b, "اکسل نمرات") } },
            onExportCsv = { viewModel.exportCurrentClassCsv { n, b -> FileShareHelper.shareBytesAsFile(context, n, "text/csv", b, "فایل CSV") } },
            onExportTemplateExcel = { viewModel.exportTemplateExcel { n, b -> FileShareHelper.shareBytesAsFile(context, n, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", b, "نمونه Excel") } },
            onSaveBackupToDevice = { viewModel.exportBackupJson { n, b -> pendingBackupBytes = b; saveBackupLauncher.launch(n) } },
            onShareBackupJson = { viewModel.exportBackupJson { n, b -> FileShareHelper.shareBytesAsFile(context, n, "application/json", b, "پشتیبان کامل") } },
            onRestoreBackupJson = { showExportSheet = false; restorePicker.launch(arrayOf("application/json", "text/plain", "*/*")) },
            onDismiss = { showExportSheet = false }
        )
    }
}

@Composable
private fun SummaryHeaderCard(summary: PeriodSummary) {
    Surface(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp, horizontal = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            MetricPill("حاضر", summary.present, StatusColors.Present)
            MetricPill("غایب", summary.absent, StatusColors.Absent)
            MetricPill("تأخیر", summary.late, StatusColors.Late)
            MetricPill("غیبت موجه", summary.excused, StatusColors.Excused)
            MetricPill("خروج", summary.leftClass, StatusColors.LeftClass)
        }
    }
}

@Composable
private fun MetricPill(label: String, count: Int, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(toPersianDigits(count.toString()), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun EmptyImportState(onImportClick: () -> Unit, onLoadSampleClick: () -> Unit, onDownloadTemplate: () -> Unit, onRestoreBackup: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("سامانه حضور و غیاب آماده است", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(8.dp))
        Text("فایل اکسل (.xlsx) یا CSV را وارد کنید تا کلاس‌ها بر اساس رشته، پایه و شعبه دسته‌بندی شوند.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(20.dp))
        Button(onClick = onImportClick, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Rounded.UploadFile, null); Spacer(Modifier.width(8.dp)); Text("انتخاب فایل اکسل یا CSV") }
        Spacer(Modifier.height(8.dp))
        FilledTonalButton(onClick = onLoadSampleClick, modifier = Modifier.fillMaxWidth()) { Text("تست سریع با داده‌های نمونه") }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onDownloadTemplate, modifier = Modifier.fillMaxWidth()) { Text("دریافت فایل نمونه Excel (XLSX)") }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onRestoreBackup, modifier = Modifier.fillMaxWidth()) { Text("بازیابی از پشتیبان قبلی (JSON)") }
    }
}
