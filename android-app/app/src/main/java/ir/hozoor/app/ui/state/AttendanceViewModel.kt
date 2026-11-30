package ir.hozoor.app.ui.state

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.hozoor_core.AttendanceEngine
import uniffi.hozoor_core.AttendanceStatus
import uniffi.hozoor_core.BackupStats
import uniffi.hozoor_core.BellTimeRange
import uniffi.hozoor_core.ClassAnalytics
import uniffi.hozoor_core.ClassGroup
import uniffi.hozoor_core.GradeCategory
import uniffi.hozoor_core.ImportReport
import uniffi.hozoor_core.JalaliMonthGrid
import uniffi.hozoor_core.MonthlyClassReport
import uniffi.hozoor_core.MonthlyStudentStat
import uniffi.hozoor_core.Period
import uniffi.hozoor_core.PeriodSummary
import uniffi.hozoor_core.PrincipalReportBundle
import uniffi.hozoor_core.ResolvedSchedule
import uniffi.hozoor_core.SavedContact
import uniffi.hozoor_core.ScheduleSlot
import uniffi.hozoor_core.StudentAttendanceRow
import uniffi.hozoor_core.StudentGradeRow
import uniffi.hozoor_core.StudentMonthlyEvent
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

private data class StartupData(
    val settings: Map<String, String>,
    val categories: List<GradeCategory>,
    val contacts: List<SavedContact>,
    val bells: List<BellTimeRange>,
    val schedule: List<ScheduleSlot>,
    val classes: List<ClassGroup>,
    val resolved: ResolvedSchedule?
)

private data class RestoreData(
    val report: ImportReport,
    val settings: Map<String, String>,
    val categories: List<GradeCategory>,
    val contacts: List<SavedContact>,
    val bells: List<BellTimeRange>,
    val schedule: List<ScheduleSlot>
)

@Immutable
data class AttendanceUiState(
    val isLoading: Boolean = true,
    val activeTab: Int = 0,
    val themeMode: String = "system",
    val dynamicColorEnabled: Boolean = true,
    val autoScheduleEnabled: Boolean = false,
    val autoScheduleBanner: String = "",
    val classes: List<ClassGroup> = emptyList(),
    val majors: List<String> = emptyList(),
    val selectedMajor: String = "",
    val gradesForSelection: List<String> = emptyList(),
    val selectedGrade: String = "",
    val sectionsForSelection: List<Int> = emptyList(),
    val selectedSection: Int = 1,
    val selectedClass: ClassGroup? = null,
    val selectedDate: LocalDate = LocalDate.now(),
    val jalaliDate: String = "",
    val selectedPeriod: Period = Period.FIRST,
    val teacherName: String = "",
    val lessonName: String = "",
    val principalPhone: String = "",
    val recipientName: String = "",
    val searchQuery: String = "",
    val filterOnlyFlagged: Boolean = false,
    val gradebookSearchQuery: String = "",
    val monthlySearchQuery: String = "",
    val isPeriodSaved: Boolean = false,
    val sessionTopic: String = "",
    val sessionHomework: String = "",
    val lastSessionHint: String = "",
    val students: List<StudentAttendanceRow> = emptyList(),
    val summary: PeriodSummary = PeriodSummary(0, 0, 0, 0, 0, 0),
    val bellTimes: List<BellTimeRange> = emptyList(),
    val weeklySchedule: List<ScheduleSlot> = emptyList(),
    val gradeCategories: List<GradeCategory> = emptyList(),
    val selectedGradeCategoryId: Long = 0L,
    val classGrades: List<StudentGradeRow> = emptyList(),
    val savedContacts: List<SavedContact> = emptyList(),
    val classAnalytics: ClassAnalytics? = null,
    val backupStats: BackupStats? = null,
    val principalReport: PrincipalReportBundle? = null,
    val reportWholeSchool: Boolean = false,
    val sheetFeedback: String? = null,
    val monthlyYear: Int = 1404,
    val monthlyMonth: Int = 7,
    val monthlyReport: MonthlyClassReport? = null,
    val sortMonthlyByAbsence: Boolean = false,
    val inspectingMonthlyStudent: MonthlyStudentStat? = null,
    val inspectingMonthlyEvents: List<StudentMonthlyEvent> = emptyList(),
    val snackbarMessage: String? = null
)

class AttendanceViewModel(private val engine: AttendanceEngine) : ViewModel() {

    private val _uiState = MutableStateFlow(AttendanceUiState())
    val uiState: StateFlow<AttendanceUiState> = _uiState.asStateFlow()

    // جلوگیری کامل از Race Condition هنگام لمس‌های سریع روی ARM32 و ARM64
    private var snapshotJob: Job? = null
    private var gradebookJob: Job? = null
    private var monthlyJob: Job? = null
    private var exportSheetJob: Job? = null

    init {
        viewModelScope.launch {
            val data = withContext(Dispatchers.IO) {
                val map = readAllSettings()
                val cats = engine.getGradeCategories()
                val contacts = engine.getSavedContacts()
                val bells = engine.getBellTimes()
                val sched = engine.getWeeklySchedule()
                val allClasses = engine.getClasses()
                val autoOn = map["auto_sched"] == "true"
                val nowTime = LocalTime.now()
                val hhmm = String.format(Locale.US, "%02d:%02d", nowTime.hour, nowTime.minute)
                val resolved = if (autoOn && allClasses.isNotEmpty()) engine.resolveCurrentSchedule(LocalDate.now().toString(), hhmm) else null
                StartupData(map, cats, contacts, bells, sched, allClasses, resolved)
            }

            val s = data.settings
            val res = data.resolved
            val ym = engine.getJalaliYearMonth(LocalDate.now().toString())
            _uiState.update {
                it.copy(
                    teacherName = s["teacher"].orEmpty(),
                    lessonName = if (res != null && res.matched && res.lessonName.isNotBlank()) res.lessonName else s["lesson"].orEmpty(),
                    principalPhone = s["phone"].orEmpty(),
                    themeMode = s["theme"] ?: "system",
                    dynamicColorEnabled = s["dynamic"] != "false",
                    autoScheduleEnabled = s["auto_sched"] == "true",
                    autoScheduleBanner = if (res != null && res.matched) res.label else "",
                    selectedPeriod = if (res != null && res.matched) res.period else it.selectedPeriod,
                    bellTimes = data.bells,
                    weeklySchedule = data.schedule,
                    gradeCategories = data.categories,
                    selectedGradeCategoryId = data.categories.firstOrNull()?.id ?: 0L,
                    savedContacts = data.contacts,
                    monthlyYear = ym.year,
                    monthlyMonth = ym.month
                )
            }
            if (res != null && res.matched) resolveCategories(data.classes, res.major, res.grade, res.section)
            else resolveCategories(data.classes, "", "", 1)
            loadAttendanceSnapshot()
        }
    }

    private fun readAllSettings(): Map<String, String> = mapOf(
        "teacher" to engine.getSetting("teacher_name"),
        "lesson" to engine.getSetting("lesson_name"),
        "phone" to engine.getSetting("principal_phone"),
        "theme" to engine.getSetting("theme_mode").ifBlank { "system" },
        "dynamic" to engine.getSetting("dynamic_color").ifBlank { "true" },
        "auto_sched" to engine.getSetting("auto_schedule_enabled").ifBlank { "false" }
    )

    /** ساخت نام تمیز فایل خروجی: اگر کلاس در رشته و پایه خودش تک‌شعبه‌ای است، عدد شعبه حذف می‌شود */
    private fun classFileTag(cls: ClassGroup): String {
        val hasMulti = _uiState.value.classes.count { it.major == cls.major && it.grade == cls.grade } > 1
        val cleanMajor = cls.major.trim().replace(" ", "_")
        val cleanGrade = cls.grade.trim().replace(" ", "_")
        return buildString {
            if (cleanMajor.isNotBlank()) append("${cleanMajor}_")
            append(cleanGrade)
            if (hasMulti) append("_شعبه_${cls.section}")
        }
    }

    fun toggleDarkMode(currentlyDark: Boolean) {
        val next = if (currentlyDark) "light" else "dark"
        _uiState.update { it.copy(themeMode = next) }
        viewModelScope.launch(Dispatchers.IO) { engine.setSetting("theme_mode", next) }
    }

    fun toggleDynamicColor() {
        val next = !_uiState.value.dynamicColorEnabled
        _uiState.update { it.copy(dynamicColorEnabled = next) }
        viewModelScope.launch(Dispatchers.IO) { engine.setSetting("dynamic_color", next.toString()) }
        showMessage(if (next) "رنگ پویا (Dynamic Color) فعال شد" else "تم استاندارد فعال شد")
    }

    fun toggleAutoSchedule() {
        val next = !_uiState.value.autoScheduleEnabled
        _uiState.update { it.copy(autoScheduleEnabled = next, autoScheduleBanner = if (!next) "" else it.autoScheduleBanner) }
        viewModelScope.launch(Dispatchers.IO) { engine.setSetting("auto_schedule_enabled", next.toString()) }
    }

    fun applySmartScheduleNow() {
        viewModelScope.launch {
            val nowIso = LocalDate.now().toString()
            val t = LocalTime.now()
            val hhmm = String.format(Locale.US, "%02d:%02d", t.hour, t.minute)
            val res = withContext(Dispatchers.IO) { engine.resolveCurrentSchedule(nowIso, hhmm) }
            if (res.matched) {
                _uiState.update { it.copy(selectedDate = LocalDate.now(), selectedPeriod = res.period, lessonName = res.lessonName.ifBlank { it.lessonName }, autoScheduleBanner = res.label) }
                resolveCategories(_uiState.value.classes, res.major, res.grade, res.section)
                loadAttendanceSnapshot()
                showMessage(res.label)
            } else showMessage("برای روز و ساعت فعلی گوشی برنامه‌ای تنظیم نشده است")
        }
    }

    fun setBellTime(period: Period, start: String, end: String) {
        viewModelScope.launch {
            try {
                val bells = withContext(Dispatchers.IO) { engine.setBellTime(period, start, end); engine.getBellTimes() }
                _uiState.update { it.copy(bellTimes = bells) }
                showMessage("ساعت زنگ ذخیره شد")
            } catch (e: Exception) { showMessage(e.message ?: "فرمت ساعت نامعتبر است") }
        }
    }

    fun setScheduleSlot(weekday: Int, period: Period, cls: ClassGroup, lessonName: String) {
        viewModelScope.launch {
            val sched = withContext(Dispatchers.IO) { engine.setScheduleSlot(weekday, period, cls.major, cls.grade, cls.section, lessonName); engine.getWeeklySchedule() }
            _uiState.update { it.copy(weeklySchedule = sched) }
        }
    }

    fun clearScheduleSlot(weekday: Int, period: Period) {
        viewModelScope.launch {
            val sched = withContext(Dispatchers.IO) { engine.clearScheduleSlot(weekday, period); engine.getWeeklySchedule() }
            _uiState.update { it.copy(weeklySchedule = sched) }
        }
    }

    fun saveSessionNote(topic: String, homework: String) {
        val st = _uiState.value; val cls = st.selectedClass ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { engine.saveSessionNote(cls.major, cls.grade, cls.section, st.selectedDate.toString(), st.selectedPeriod, topic, homework) }
            loadAttendanceSnapshot(); showMessage("یادداشت جلسه ذخیره شد")
        }
    }

    fun toggleFilterOnlyFlagged() { _uiState.update { it.copy(filterOnlyFlagged = !it.filterOnlyFlagged) } }
    fun dismissAutoBanner() { _uiState.update { it.copy(autoScheduleBanner = "") } }

    fun updateTeacherName(v: String) { _uiState.update { it.copy(teacherName = v) }; viewModelScope.launch(Dispatchers.IO) { engine.setSetting("teacher_name", v) } }
    fun updateLessonName(v: String) { _uiState.update { it.copy(lessonName = v) }; viewModelScope.launch(Dispatchers.IO) { engine.setSetting("lesson_name", v) } }
    fun updatePrincipalPhone(v: String) { _uiState.update { it.copy(principalPhone = v) }; viewModelScope.launch(Dispatchers.IO) { engine.setSetting("principal_phone", v) } }
    fun updateRecipient(name: String, phone: String) {
        _uiState.update { it.copy(recipientName = name, principalPhone = phone) }
        viewModelScope.launch(Dispatchers.IO) { engine.setSetting("principal_phone", phone) }
    }

    fun switchTab(tab: Int) {
        _uiState.update { it.copy(activeTab = tab) }
        if (tab == 1) loadGradebook()
        if (tab == 2) loadAnalyticsAndMonthly()
    }

    fun refreshClassesAndData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val all = withContext(Dispatchers.IO) { engine.getClasses() }
            resolveCategories(all, _uiState.value.selectedMajor, _uiState.value.selectedGrade, _uiState.value.selectedSection)
            loadAttendanceSnapshot()
            if (_uiState.value.activeTab == 1) loadGradebook()
            if (_uiState.value.activeTab == 2) loadAnalyticsAndMonthly()
        }
    }

    fun selectMajor(m: String) { resolveCategories(_uiState.value.classes, m, _uiState.value.selectedGrade, _uiState.value.selectedSection); reloadActiveTab() }
    fun selectGrade(g: String) { resolveCategories(_uiState.value.classes, _uiState.value.selectedMajor, g, _uiState.value.selectedSection); reloadActiveTab() }
    fun selectSection(s: Int) { resolveCategories(_uiState.value.classes, _uiState.value.selectedMajor, _uiState.value.selectedGrade, s); reloadActiveTab() }

    private fun reloadActiveTab() {
        loadAttendanceSnapshot()
        when (_uiState.value.activeTab) { 1 -> loadGradebook(); 2 -> loadAnalyticsAndMonthly() }
    }

    private fun resolveCategories(all: List<ClassGroup>, wm: String, wg: String, ws: Int) {
        if (all.isEmpty()) {
            _uiState.update { it.copy(classes = emptyList(), majors = emptyList(), selectedMajor = "", gradesForSelection = emptyList(), selectedGrade = "", sectionsForSelection = emptyList(), selectedSection = 1, selectedClass = null, jalaliDate = engine.formatJalaliDate(it.selectedDate.toString())) }
            return
        }
        val majors = all.map { it.major }.filter { it.isNotBlank() }.distinct()
        val major = when { majors.isEmpty() -> ""; wm in majors -> wm; else -> majors.first() }
        val inM = if (majors.isEmpty()) all else all.filter { it.major == major }
        val grades = inM.map { it.grade }.distinct()
        val grade = if (wg in grades) wg else grades.first()
        val inG = inM.filter { it.grade == grade }
        val sections = inG.map { it.section }.distinct().sorted()
        val section = if (ws in sections) ws else sections.first()
        _uiState.update { it.copy(classes = all, majors = majors, selectedMajor = major, gradesForSelection = grades, selectedGrade = grade, sectionsForSelection = sections, selectedSection = section, selectedClass = inG.find { c -> c.section == section } ?: inG.firstOrNull()) }
    }

    fun selectPeriod(p: Period) { _uiState.update { it.copy(selectedPeriod = p) }; loadAttendanceSnapshot() }
    fun selectDateIso(iso: String) { runCatching { LocalDate.parse(iso) }.onSuccess { d -> _uiState.update { it.copy(selectedDate = d) }; loadAttendanceSnapshot() } }
    fun shiftDate(days: Long) { _uiState.update { it.copy(selectedDate = it.selectedDate.plusDays(days)) }; loadAttendanceSnapshot() }
    fun getJalaliCalendarGrid(y: Int, m: Int): JalaliMonthGrid = engine.getJalaliMonthGrid(y, m)
    fun currentDateJalaliYearMonth() = engine.getJalaliYearMonth(_uiState.value.selectedDate.toString())

    fun shiftJalaliMonth(delta: Int) {
        val c = _uiState.value
        var y = c.monthlyYear; var m = c.monthlyMonth + delta
        if (m > 12) { m = 1; y += 1 }; if (m < 1) { m = 12; y -= 1 }
        _uiState.update { it.copy(monthlyYear = y, monthlyMonth = m) }
        loadAnalyticsAndMonthly()
    }

    fun toggleMonthlySort() { _uiState.update { it.copy(sortMonthlyByAbsence = !it.sortMonthlyByAbsence) } }
    fun updateSearch(q: String) { _uiState.update { it.copy(searchQuery = q) }; loadAttendanceSnapshot() }
    fun updateGradebookSearch(q: String) { _uiState.update { it.copy(gradebookSearchQuery = q) } }
    fun updateMonthlySearch(q: String) { _uiState.update { it.copy(monthlySearchQuery = q) } }

    fun openStudentMonthlyDetails(stat: MonthlyStudentStat) {
        val st = _uiState.value
        _uiState.update { it.copy(inspectingMonthlyStudent = stat, inspectingMonthlyEvents = emptyList()) }
        viewModelScope.launch {
            val events = withContext(Dispatchers.IO) { engine.getStudentMonthlyDetails(stat.studentId, st.monthlyYear, st.monthlyMonth) }
            _uiState.update { it.copy(inspectingMonthlyEvents = events) }
        }
    }

    fun closeStudentMonthlyDetails() { _uiState.update { it.copy(inspectingMonthlyStudent = null, inspectingMonthlyEvents = emptyList()) } }

    fun setStudentStatus(studentId: Long, status: AttendanceStatus, eventTime: String = "", note: String = "") {
        val st = _uiState.value
        viewModelScope.launch {
            withContext(Dispatchers.IO) { engine.setAttendance(studentId, st.selectedDate.toString(), st.selectedPeriod, status, eventTime, note, st.teacherName, st.lessonName) }
            loadAttendanceSnapshot()
        }
    }

    fun resetAllToPresent() {
        val st = _uiState.value; val cls = st.selectedClass ?: return
        viewModelScope.launch {
            val n = withContext(Dispatchers.IO) { engine.markClassStatus(cls.major, cls.grade, cls.section, st.selectedDate.toString(), st.selectedPeriod, AttendanceStatus.PRESENT, false, st.teacherName, st.lessonName) }
            loadAttendanceSnapshot(); showMessage("همه $n دانش‌آموز در حالت حاضر ثبت شدند")
        }
    }

    fun copyFromPreviousPeriod() {
        val st = _uiState.value; val cls = st.selectedClass ?: return
        if (st.selectedPeriod == Period.FIRST) { showMessage("زنگ اول، زنگ قبلی ندارد"); return }
        viewModelScope.launch {
            val n = withContext(Dispatchers.IO) { engine.copyFromPreviousPeriod(cls.major, cls.grade, cls.section, st.selectedDate.toString(), st.selectedPeriod) }
            loadAttendanceSnapshot()
            showMessage(if (n > 0) "وضعیت $n نفر از زنگ قبل کپی شد" else "در زنگ قبل موردی ثبت نشده است")
        }
    }

    fun selectGradeCategory(catId: Long) { _uiState.update { it.copy(selectedGradeCategoryId = catId) }; loadGradebook() }

    fun addGradeCategory(name: String) {
        viewModelScope.launch {
            try {
                val (newId, cats) = withContext(Dispatchers.IO) { engine.addGradeCategory(name) to engine.getGradeCategories() }
                _uiState.update { it.copy(gradeCategories = cats, selectedGradeCategoryId = newId) }
                loadGradebook(); showMessage("عنوان «$name» اضافه شد")
            } catch (e: Exception) { showMessage(e.message ?: "خطا") }
        }
    }

    fun deleteGradeCategory(catId: Long) {
        viewModelScope.launch {
            val cats = withContext(Dispatchers.IO) { engine.deleteGradeCategory(catId); engine.getGradeCategories() }
            _uiState.update { it.copy(gradeCategories = cats, selectedGradeCategoryId = cats.firstOrNull()?.id ?: 0L) }
            loadGradebook(); showMessage("عنوان نمره حذف شد")
        }
    }

    fun setStudentGrade(studentId: Long, categoryId: Long, score: String, note: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { engine.setStudentGrade(studentId, categoryId, score, note) }
            loadGradebook(); loadAttendanceSnapshot(); showMessage("نمره ثبت شد")
        }
    }

    fun exportGradebookExcel(categoryId: Long, onReady: (String, ByteArray) -> Unit) {
        val st = _uiState.value; val cls = st.selectedClass ?: return
        val tag = classFileTag(cls)
        val catName = st.gradeCategories.find { it.id == categoryId }?.name?.replace(" ", "_")
        val fileName = if (categoryId > 0 && !catName.isNullOrBlank()) "نمرات_${catName}_${tag}.xlsx" else "کل_نمرات_${tag}.xlsx"
        viewModelScope.launch {
            try { onReady(fileName, withContext(Dispatchers.IO) { engine.exportGradebookXlsx(cls.major, cls.grade, cls.section, categoryId) }) }
            catch (e: Exception) { showMessage(e.message ?: "خطا") }
        }
    }

    fun saveContact(name: String, role: String, phone: String) {
        viewModelScope.launch {
            try {
                val contacts = withContext(Dispatchers.IO) {
                    engine.saveContact(name, role, phone)
                    engine.setSetting("principal_phone", phone)
                    engine.getSavedContacts()
                }
                _uiState.update { it.copy(savedContacts = contacts, recipientName = name, principalPhone = phone, sheetFeedback = null) }
            } catch (e: Exception) { _uiState.update { it.copy(sheetFeedback = e.message) } }
        }
    }

    fun deleteContact(id: Long) {
        viewModelScope.launch {
            val contacts = withContext(Dispatchers.IO) { engine.deleteContact(id); engine.getSavedContacts() }
            _uiState.update { it.copy(savedContacts = contacts) }
        }
    }

    fun addStudentToCurrentClass(f: String, l: String, fa: String, nid: String, mob: String) {
        val cls = _uiState.value.selectedClass ?: return
        viewModelScope.launch {
            try { withContext(Dispatchers.IO) { engine.addStudent(cls.schoolName, cls.major, cls.grade, cls.section, f, l, fa, nid, mob) }; refreshClassesAndData(); showMessage("دانش‌آموز اضافه شد") }
            catch (e: Exception) { showMessage(e.message ?: "خطا") }
        }
    }

    fun updateStudent(id: Long, f: String, l: String, fa: String, nid: String, mob: String) {
        viewModelScope.launch {
            try { withContext(Dispatchers.IO) { engine.updateStudent(id, f, l, fa, nid, mob) }; loadAttendanceSnapshot(); showMessage("اطلاعات ذخیره شد") }
            catch (e: Exception) { showMessage(e.message ?: "خطا") }
        }
    }

    fun deleteStudent(id: Long) { viewModelScope.launch { withContext(Dispatchers.IO) { engine.deleteStudent(id) }; refreshClassesAndData(); showMessage("دانش‌آموز حذف شد") } }
    fun deleteCurrentClass() {
        val cls = _uiState.value.selectedClass ?: return
        viewModelScope.launch { val n = withContext(Dispatchers.IO) { engine.deleteClass(cls.major, cls.grade, cls.section) }; refreshClassesAndData(); showMessage("کلاس و $n دانش‌آموز حذف شدند") }
    }

    fun importFileBytes(name: String, bytes: ByteArray, replace: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try { val rep = withContext(Dispatchers.IO) { engine.importFileBytes(name, bytes, replace) }; refreshClassesAndData(); showMessage("${rep.importedCount} دانش‌آموز در ${rep.classesCount} کلاس وارد شد") }
            catch (e: Exception) { _uiState.update { it.copy(isLoading = false) }; showMessage("خطا: ${e.message}") }
        }
    }

    fun restoreBackupJson(json: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                val restored = withContext(Dispatchers.IO) {
                    val rep = engine.restoreBackupJson(json)
                    RestoreData(rep, readAllSettings(), engine.getGradeCategories(), engine.getSavedContacts(), engine.getBellTimes(), engine.getWeeklySchedule())
                }
                val s = restored.settings
                _uiState.update {
                    it.copy(
                        teacherName = s["teacher"].orEmpty(),
                        lessonName = s["lesson"].orEmpty(),
                        principalPhone = s["phone"].orEmpty(),
                        themeMode = s["theme"] ?: it.themeMode,
                        dynamicColorEnabled = s["dynamic"] != "false",
                        autoScheduleEnabled = s["auto_sched"] == "true",
                        gradeCategories = restored.categories,
                        selectedGradeCategoryId = restored.categories.firstOrNull()?.id ?: 0L,
                        savedContacts = restored.contacts,
                        bellTimes = restored.bells,
                        weeklySchedule = restored.schedule
                    )
                }
                refreshClassesAndData()
                showMessage("پشتیبان کامل بازیابی شد (${restored.report.importedCount} دانش‌آموز)")
            } catch (e: Exception) { _uiState.update { it.copy(isLoading = false) }; showMessage(e.message ?: "پشتیبان نامعتبر است") }
        }
    }

    fun exportBackupJson(onReady: (String, ByteArray) -> Unit) {
        val d = _uiState.value.selectedDate
        viewModelScope.launch { onReady("پشتیبان_حضور_$d.json", withContext(Dispatchers.IO) { engine.exportBackupJson() }.toByteArray(Charsets.UTF_8)) }
    }

    fun exportTemplateExcel(onReady: (String, ByteArray) -> Unit) {
        viewModelScope.launch { onReady("نمونه_ورود_دانش_آموزان.xlsx", withContext(Dispatchers.IO) { engine.exportTemplateXlsx() }) }
    }

    fun prepareExportSheet(wholeSchool: Boolean = _uiState.value.reportWholeSchool) {
        val st = _uiState.value; val cls = st.selectedClass ?: return
        exportSheetJob?.cancel()
        // پاک‌کردن فوری گزارش قبلی تا متن کلاس قبلی لحظه‌ای نشان داده نشود
        _uiState.update { it.copy(reportWholeSchool = wholeSchool, sheetFeedback = null, principalReport = null) }
        exportSheetJob = viewModelScope.launch {
            val (bundle, stats, contacts) = withContext(Dispatchers.IO) {
                Triple(engine.generatePrincipalReport(cls.major, cls.grade, cls.section, st.selectedDate.toString(), wholeSchool, st.teacherName), engine.getBackupStats(), engine.getSavedContacts())
            }
            _uiState.update { it.copy(principalReport = bundle, backupStats = stats, savedContacts = contacts) }
        }
    }

    fun generatePeriodGroupMessage(target: AttendanceStatus, onReady: (String) -> Unit) {
        val st = _uiState.value; val cls = st.selectedClass ?: return
        _uiState.update { it.copy(sheetFeedback = null) }
        viewModelScope.launch {
            try {
                val msg = withContext(Dispatchers.IO) { engine.generatePeriodGroupMessage(cls.major, cls.grade, cls.section, st.selectedDate.toString(), st.selectedPeriod, target, st.teacherName, st.lessonName, st.reportWholeSchool) }
                onReady(msg)
            } catch (e: Exception) { _uiState.update { it.copy(sheetFeedback = e.message ?: "موردی یافت نشد") } }
        }
    }

    fun setSheetFeedback(msg: String?) { _uiState.update { it.copy(sheetFeedback = msg) } }

    fun exportDailyExcel(whole: Boolean, onReady: (String, ByteArray) -> Unit) {
        val st = _uiState.value; val cls = st.selectedClass ?: return
        val fileName = if (whole) "حضور_کل_مدرسه_${st.selectedDate}.xlsx" else "حضور_${classFileTag(cls)}_${st.selectedDate}.xlsx"
        viewModelScope.launch {
            val b = withContext(Dispatchers.IO) { engine.exportDailyXlsx(cls.major, cls.grade, cls.section, st.selectedDate.toString(), whole) }
            onReady(fileName, b)
        }
    }

    fun exportCurrentClassCsv(onReady: (String, ByteArray) -> Unit) {
        val st = _uiState.value; val cls = st.selectedClass ?: return
        viewModelScope.launch {
            val c = withContext(Dispatchers.IO) { engine.exportDailyCsv(cls.major, cls.grade, cls.section, st.selectedDate.toString()) }
            onReady("حضور_${classFileTag(cls)}_${st.selectedDate}.csv", c.toByteArray(Charsets.UTF_8))
        }
    }

    fun exportMonthlyExcel(onReady: (String, ByteArray) -> Unit) {
        val st = _uiState.value; val cls = st.selectedClass ?: return
        viewModelScope.launch {
            val b = withContext(Dispatchers.IO) { engine.exportMonthlyXlsx(cls.major, cls.grade, cls.section, st.monthlyYear, st.monthlyMonth) }
            onReady("ماهانه_${classFileTag(cls)}_${st.monthlyYear}_${st.monthlyMonth}.xlsx", b)
        }
    }

    fun exportMonthlyCsv(onReady: (String, ByteArray) -> Unit) {
        val st = _uiState.value; val cls = st.selectedClass ?: return
        viewModelScope.launch {
            val c = withContext(Dispatchers.IO) { engine.exportMonthlyCsv(cls.major, cls.grade, cls.section, st.monthlyYear, st.monthlyMonth) }
            onReady("ماهانه_${classFileTag(cls)}_${st.monthlyYear}_${st.monthlyMonth}.csv", c.toByteArray(Charsets.UTF_8))
        }
    }

    fun showMessage(msg: String) { _uiState.update { it.copy(snackbarMessage = msg) } }
    fun clearSnackbar() { _uiState.update { it.copy(snackbarMessage = null) } }

    private fun loadGradebook() {
        val st = _uiState.value; val cls = st.selectedClass ?: return
        val catId = st.selectedGradeCategoryId.takeIf { it > 0 } ?: st.gradeCategories.firstOrNull()?.id ?: return
        gradebookJob?.cancel()
        gradebookJob = viewModelScope.launch {
            val rows = withContext(Dispatchers.IO) { engine.getClassGrades(cls.major, cls.grade, cls.section, catId) }
            _uiState.update { it.copy(selectedGradeCategoryId = catId, classGrades = rows) }
        }
    }

    private fun loadAnalyticsAndMonthly() {
        val st = _uiState.value; val cls = st.selectedClass ?: return
        monthlyJob?.cancel()
        monthlyJob = viewModelScope.launch {
            val (a, m) = withContext(Dispatchers.IO) {
                engine.getClassAnalytics(cls.major, cls.grade, cls.section) to
                    engine.getMonthlyReport(cls.major, cls.grade, cls.section, st.monthlyYear, st.monthlyMonth)
            }
            _uiState.update { it.copy(classAnalytics = a, monthlyReport = m) }
        }
    }

    private fun loadAttendanceSnapshot() {
        val st = _uiState.value; val cls = st.selectedClass
        snapshotJob?.cancel()
        if (cls == null) {
            _uiState.update { it.copy(isLoading = false, students = emptyList(), isPeriodSaved = false, sessionTopic = "", sessionHomework = "", lastSessionHint = "", summary = PeriodSummary(0, 0, 0, 0, 0, 0), jalaliDate = engine.formatJalaliDate(st.selectedDate.toString())) }
            return
        }
        snapshotJob = viewModelScope.launch {
            val snap = withContext(Dispatchers.IO) { engine.getClassAttendance(cls.major, cls.grade, cls.section, st.selectedDate.toString(), st.selectedPeriod, st.searchQuery) }
            _uiState.update {
                it.copy(
                    isLoading = false, jalaliDate = snap.jalaliDate, isPeriodSaved = snap.isPeriodSaved,
                    sessionTopic = snap.sessionTopic, sessionHomework = snap.sessionHomework, lastSessionHint = snap.lastSessionHint,
                    summary = snap.summary, students = snap.students
                )
            }
        }
    }
}
