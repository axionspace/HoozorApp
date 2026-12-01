package ir.hozoor.app.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.*
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import uniffi.hozoor_core.*

private val WEEKDAYS_FA = listOf(0 to "شنبه", 1 to "یکشنبه", 2 to "دوشنبه", 3 to "سه‌شنبه", 4 to "چهارشنبه", 5 to "پنج‌شنبه")
private val PERIOD_LIST = listOf(Period.FIRST to "زنگ اول", Period.SECOND to "زنگ دوم", Period.THIRD to "زنگ سوم", Period.FOURTH to "زنگ چهارم")

/** محافظ اسکرول برای رفع قطعی باگ پرش انتهای لیست در ModalBottomSheet (b/486562294) با حفظ حالت نیمه‌باز */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberSheetScrollGuard(sheetState: SheetState, listState: LazyListState): NestedScrollConnection = remember(sheetState, listState) {
    object : NestedScrollConnection {
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (sheetState.currentValue != SheetValue.Expanded) return Offset.Zero
            if (available.y < 0f) return Offset(0f, available.y) // جلوگیری از پرش انتهای لیست
            val atTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
            if (available.y > 0f && (!atTop || consumed.y != 0f || source == NestedScrollSource.SideEffect)) {
                return Offset(0f, available.y) // جلوگیری از بسته شدن ناخواسته حین اسکرول به بالا
            }
            return Offset.Zero
        }
        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            return if (sheetState.currentValue == SheetValue.Expanded) Velocity(0f, available.y) else Velocity.Zero
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    teacherName: String, lessonName: String, dynamicColorEnabled: Boolean, autoScheduleEnabled: Boolean,
    classes: List<ClassGroup>, bellTimes: List<BellTimeRange>, weeklySchedule: List<ScheduleSlot>,
    onTeacherNameChange: (String) -> Unit, onLessonNameChange: (String) -> Unit,
    onToggleDynamicColor: () -> Unit, onToggleAutoSchedule: () -> Unit, onApplyScheduleNow: () -> Unit,
    onSaveBellTime: (Period, String, String) -> Unit, onSetScheduleSlot: (Int, Period, ClassGroup, String) -> Unit,
    onClearScheduleSlot: (Int, Period) -> Unit, onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val listState = rememberLazyListState()
    val scrollGuard = rememberSheetScrollGuard(sheetState, listState)
    var selectedWeekday by remember { mutableIntStateOf(0) }
    var editingBell by remember { mutableStateOf<BellTimeRange?>(null) }
    var pickingSlotPeriod by remember { mutableStateOf<Period?>(null) }
    var showBellTimes by remember { mutableStateOf(false) }

    val multiSectionKeys = remember(classes) { classes.groupBy { it.major to it.grade }.filterValues { it.size > 1 }.keys }
    fun formatClass(c: ClassGroup): String {
        val base = if (c.major.isBlank()) "پایه ${c.grade}" else "${c.major} - ${c.grade}"
        return if ((c.major to c.grade) in multiSectionKeys) "$base شعبه ${toPersianDigits(c.section.toString())}" else base
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().nestedScroll(scrollGuard),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "set_title") { Text("تنظیمات", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                item(key = "set_dyn") {
                    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Palette, null, tint = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("رنگ پویا (Dynamic Color)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                Text("تطبیق رنگ برنامه با تصویر پس‌زمینه گوشی", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.width(8.dp))
                            Switch(checked = dynamicColorEnabled, onCheckedChange = { onToggleDynamicColor() })
                        }
                    }
                }
            }
            item(key = "set_teacher") {
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("مشخصات دبیر", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        OutlinedTextField(value = teacherName, onValueChange = onTeacherNameChange, label = { Text("نام و نام خانوادگی دبیر") }, leadingIcon = { Icon(Icons.Rounded.Person, null) }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = lessonName, onValueChange = onLessonNameChange, label = { Text("نام درس پیش‌فرض (اختیاری)") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            item(key = "set_sched") {
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("برنامه هفتگی هوشمند", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                Text("انتخاب خودکار کلاس و زنگ هنگام باز کردن اپ بر اساس ساعت گوشی", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.width(8.dp))
                            Switch(checked = autoScheduleEnabled, onCheckedChange = { onToggleAutoSchedule() })
                        }
                        AnimatedVisibility(visible = autoScheduleEnabled) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    FilledTonalButton(onClick = onApplyScheduleNow, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)) { Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("تست و اعمال الان", maxLines = 1) }
                                    OutlinedButton(onClick = { showBellTimes = !showBellTimes }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)) { Icon(Icons.Rounded.Schedule, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text(if (showBellTimes) "بستن ساعت‌ها" else "ساعت ۴ زنگ", maxLines = 1) }
                                }
                                if (showBellTimes) {
                                    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            bellTimes.forEach { bt ->
                                                val pLabel = PERIOD_LIST.find { it.first == bt.period }?.second ?: ""
                                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                                    Text(pLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                                    Text("${toPersianDigits(bt.startTime)} تا ${toPersianDigits(bt.endTime)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                                                    IconButton(onClick = { editingBell = bt }) { Icon(Icons.Rounded.Edit, "ویرایش ساعت", modifier = Modifier.size(18.dp)) }
                                                }
                                            }
                                        }
                                    }
                                }
                                if (classes.isEmpty()) {
                                    Text("ابتدا فایل اکسل دانش‌آموزان را وارد کنید.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(WEEKDAYS_FA) { (wd, label) ->
                                            val hasSlots = weeklySchedule.any { it.weekday == wd }
                                            FilterChip(selected = selectedWeekday == wd, onClick = { selectedWeekday = wd }, label = { Text(if (hasSlots) "$label •" else label, fontWeight = if (selectedWeekday == wd) FontWeight.ExtraBold else FontWeight.Medium) })
                                        }
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        PERIOD_LIST.forEach { (period, pLabel) ->
                                            val slot = weeklySchedule.find { it.weekday == selectedWeekday && it.period == period }
                                            val bellRange = bellTimes.find { it.period == period }
                                            Surface(onClick = { pickingSlotPeriod = period }, shape = RoundedCornerShape(14.dp), color = if (slot != null) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                                                Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                            Text(pLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                                                            if (bellRange != null) Text("(${toPersianDigits(bellRange.startTime)}-${toPersianDigits(bellRange.endTime)})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                        }
                                                        if (slot != null) {
                                                            val matchedCls = classes.find { it.major == slot.major && it.grade == slot.grade && it.section == slot.section }
                                                            val title = matchedCls?.let { formatClass(it) } ?: "${slot.major} ${slot.grade}"
                                                            Text(if (slot.lessonName.isNotBlank()) "$title • ${slot.lessonName}" else title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                                        } else Text("آزاد (برای انتخاب کلاس لمس کنید)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                    if (slot != null) IconButton(onClick = { onClearScheduleSlot(selectedWeekday, period) }) { Icon(Icons.Rounded.Close, "حذف", modifier = Modifier.size(18.dp)) }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pickingSlotPeriod?.let { period ->
        val existing = weeklySchedule.find { it.weekday == selectedWeekday && it.period == period }
        var slotLesson by remember(period, selectedWeekday) { mutableStateOf(existing?.lessonName.orEmpty()) }
        Dialog(onDismissRequest = { pickingSlotPeriod = null }) {
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val wdName = WEEKDAYS_FA.find { it.first == selectedWeekday }?.second.orEmpty()
                    val pName = PERIOD_LIST.find { it.first == period }?.second.orEmpty()
                    Text("انتخاب کلاس برای $wdName - $pName", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    OutlinedTextField(value = slotLesson, onValueChange = { slotLesson = it }, label = { Text("نام درس این زنگ (اختیاری)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(classes) { cls ->
                            Surface(onClick = { onSetScheduleSlot(selectedWeekday, period, cls, slotLesson); pickingSlotPeriod = null }, shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                                Text(formatClass(cls), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(12.dp))
                            }
                        }
                    }
                    OutlinedButton(onClick = { pickingSlotPeriod = null }, modifier = Modifier.fillMaxWidth()) { Text("انصراف") }
                }
            }
        }
    }

    editingBell?.let { bt ->
        var stText by remember { mutableStateOf(bt.startTime) }
        var enText by remember { mutableStateOf(bt.endTime) }
        Dialog(onDismissRequest = { editingBell = null }) {
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("تنظیم ساعت زنگ", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = stText, onValueChange = { stText = it.take(5) }, label = { Text("شروع (07:30)") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = enText, onValueChange = { enText = it.take(5) }, label = { Text("پایان (09:00)") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { editingBell = null }, modifier = Modifier.weight(1f)) { Text("لغو") }
                        Button(onClick = { onSaveBellTime(bt.period, stText, enText); editingBell = null }, modifier = Modifier.weight(1f)) { Text("ذخیره") }
                    }
                }
            }
        }
    }
}
