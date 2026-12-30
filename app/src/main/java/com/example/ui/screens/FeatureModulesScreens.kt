package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.FinanceViewModel
import com.example.ui.viewmodel.MoreRoute
import com.example.util.Formatters
import com.example.util.SupportedCurrencies
import java.util.Calendar
import java.util.Locale

@Composable
private fun FeatureSubHeader(title: String, onBack: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SkeuoIconButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back",
            onClick = onBack,
            modifier = Modifier.testTag("feature_back_button")
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = InkPrimary,
            modifier = Modifier.weight(1f)
        )
        trailing()
    }
}

// ---------- REMINDERS (Calendar Grid — PDF p.5) ----------
@Composable
fun RemindersScreen(vm: FinanceViewModel, modifier: Modifier = Modifier) {
    BackHandler { vm.navigateMore(MoreRoute.HUB) }
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()

    val todayCal = remember { Calendar.getInstance() }
    var viewYear by remember { mutableIntStateOf(todayCal.get(Calendar.YEAR)) }
    var viewMonth by remember { mutableIntStateOf(todayCal.get(Calendar.MONTH)) }
    var selectedDay by remember { mutableIntStateOf(todayCal.get(Calendar.DAY_OF_MONTH)) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingReminder by remember { mutableStateOf<ReminderEntity?>(null) }
    var draftTemplateTitle by remember { mutableStateOf("") }
    val accMap = remember(accounts) { accounts.associateBy { it.id } }
    val catMap = remember(categories) { categories.associateBy { it.id } }

    val monthCal = remember(viewYear, viewMonth) {
        Calendar.getInstance().apply {
            clear()
            set(viewYear, viewMonth, 1, 12, 0, 0)
        }
    }
    val monthTitle = remember(viewYear, viewMonth) {
        java.text.SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(monthCal.time)
    }
    val daysInMonth = remember(viewYear, viewMonth) { monthCal.getActualMaximum(Calendar.DAY_OF_MONTH) }
    // Convert Sunday=1..Saturday=7 to Monday=0..Sunday=6
    val leadingBlanks = remember(viewYear, viewMonth) {
        (monthCal.get(Calendar.DAY_OF_WEEK) + 5) % 7
    }

    val reminderDays = remember(reminders, viewYear, viewMonth) {
        val set = mutableSetOf<Int>()
        reminders.forEach { r ->
            val c = Calendar.getInstance().apply { timeInMillis = r.dateMillis }
            if (c.get(Calendar.YEAR) == viewYear && c.get(Calendar.MONTH) == viewMonth) {
                set.add(c.get(Calendar.DAY_OF_MONTH))
            }
        }
        set
    }

    val selectedDayReminders = remember(reminders, viewYear, viewMonth, selectedDay) {
        reminders.filter { r ->
            val c = Calendar.getInstance().apply { timeInMillis = r.dateMillis }
            c.get(Calendar.YEAR) == viewYear &&
                c.get(Calendar.MONTH) == viewMonth &&
                c.get(Calendar.DAY_OF_MONTH) == selectedDay
        }
    }

    MilkyCanvasBackground(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                FeatureSubHeader(title = "Reminders", onBack = { vm.navigateMore(MoreRoute.HUB) })
            }

            item {
                MilkyCard(
                    cornerRadius = 24.dp,
                    modifier = Modifier.padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(14.dp)
                ) {
                    // Month navigation header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        SkeuoIconButton(
                            icon = Icons.Rounded.ChevronLeft,
                            contentDescription = "Previous month",
                            onClick = {
                                if (viewMonth == 0) { viewMonth = 11; viewYear-- } else viewMonth--
                                selectedDay = 1
                            },
                            visualSize = 40.dp
                        )
                        Text(monthTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = InkPrimary)
                        SkeuoIconButton(
                            icon = Icons.Rounded.ChevronRight,
                            contentDescription = "Next month",
                            onClick = {
                                if (viewMonth == 11) { viewMonth = 0; viewYear++ } else viewMonth++
                                selectedDay = 1
                            },
                            visualSize = 40.dp
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Weekday headers (M T W T F S S)
                    val weekdays = listOf("M", "T", "W", "T", "F", "S", "S")
                    Row(modifier = Modifier.fillMaxWidth()) {
                        weekdays.forEach { d ->
                            Text(
                                d,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = InkSecondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    val totalCells = leadingBlanks + daysInMonth
                    val rows = (totalCells + 6) / 7
                    for (row in 0 until rows) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            for (col in 0 until 7) {
                                val cellIndex = row * 7 + col
                                val dayNum = cellIndex - leadingBlanks + 1
                                if (dayNum in 1..daysInMonth) {
                                    val isSelected = dayNum == selectedDay
                                    val hasDot = reminderDays.contains(dayNum)
                                    val isToday = viewYear == todayCal.get(Calendar.YEAR) &&
                                        viewMonth == todayCal.get(Calendar.MONTH) &&
                                        dayNum == todayCal.get(Calendar.DAY_OF_MONTH)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .clip(CircleShape)
                                            .clickable { selectedDay = dayNum },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSelected) {
                                            Box(
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .shadow(8.dp, CircleShape, ambientColor = ShadowAmbient, spotColor = ShadowKey)
                                                    .clip(CircleShape)
                                                    .background(
                                                        Brush.verticalGradient(
                                                            listOf(
                                                                Color.White.copy(alpha = 0.96f),
                                                                Color(0xFFF0F6FC).copy(alpha = 0.65f),
                                                                Color.White.copy(alpha = 0.92f)
                                                            )
                                                        )
                                                    )
                                                    .border(1.4.dp, Color.White, CircleShape)
                                            )
                                        } else if (isToday) {
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .border(1.dp, GlassPurpleCore.copy(alpha = 0.45f), CircleShape)
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                "$dayNum",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSelected) GlassPurpleCore else InkPrimary
                                            )
                                            if (hasDot) {
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(if (isSelected) GlassPurpleCore else IncomeGreen)
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f).height(48.dp))
                                }
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "My Reminders ($selectedDay ${monthTitle.take(3)})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = InkPrimary
                    )
                    LiquidGlassButton(
                        text = "ADD",
                        icon = Icons.Rounded.Add,
                        onClick = { showAddDialog = true },
                        modifier = Modifier.testTag("add_reminder_button")
                    )
                }
            }

            if (selectedDayReminders.isEmpty()) {
                item {
                    MilkyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                "You do not have any reminder(s) for this day. Tap ADD or pick a quick template below:",
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkSecondary
                            )
                            val templates = listOf("Rent", "Electricity Bill", "Internet Bill", "School Fee")
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(templates) { tpl ->
                                    SkeuoChip(
                                        label = tpl,
                                        selected = false,
                                        onClick = {
                                            draftTemplateTitle = tpl
                                            showAddDialog = true
                                        },
                                        modifier = Modifier.testTag("reminder_tpl_${tpl.lowercase().replace(" ", "_")}")
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                items(selectedDayReminders, key = { it.id }) { rem ->
                    MilkyCard(
                        cornerRadius = 18.dp,
                        elevation = 8.dp,
                        modifier = Modifier.padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(12.dp),
                        onClick = { editingReminder = rem; showAddDialog = true }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            IconButton(
                                onClick = {
                                    if (!rem.isCompleted && rem.recurrence != ReminderRecurrence.NEVER) {
                                        vm.completeReminderAndAdvance(rem)
                                    } else {
                                        vm.toggleReminderDone(rem)
                                    }
                                }
                            ) {
                                Icon(
                                    if (rem.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = if (rem.recurrence != ReminderRecurrence.NEVER && !rem.isCompleted) "Complete and schedule next" else "Toggle reminder",
                                    tint = if (rem.isCompleted) IncomeGreen else GlassPurpleCore
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        rem.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (rem.isCompleted) InkMuted else InkPrimary,
                                        textDecoration = if (rem.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (rem.recurrence != ReminderRecurrence.NEVER) {
                                        SkeuoBadge(ReminderRecurrence.label(rem.recurrence), GlassPurpleDeep, GlassPurpleSoft)
                                    }
                                }
                                val meta = buildString {
                                    if (rem.timeText.isNotBlank()) append(rem.timeText)
                                    if (rem.amount != null && rem.amount > 0) {
                                        if (isNotEmpty()) append(" • ")
                                        append(Formatters.formatAmount(rem.amount, settings.currencySymbol, settings.numberFormat, showDecimals = settings.decimalPlaces > 0))
                                    }
                                    rem.accountId?.let { accMap[it]?.name }?.let { accName ->
                                        if (isNotEmpty()) append(" • ")
                                        append(accName)
                                    }
                                    rem.categoryId?.let { catMap[it]?.name }?.let { catName ->
                                        if (isNotEmpty()) append(" • ")
                                        append(catName)
                                    }
                                    if (rem.notes.isNotBlank()) {
                                        if (isNotEmpty()) append(" • ")
                                        append(rem.notes)
                                    }
                                }
                                if (meta.isNotBlank()) {
                                    Text(meta, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                                }
                            }
                            IconButton(onClick = { vm.deleteReminder(rem) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete reminder", tint = ExpenseRed)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        val editing = editingReminder
        var title by remember(editing, draftTemplateTitle) { mutableStateOf(editing?.title ?: draftTemplateTitle) }
        var amount by remember(editing) { mutableStateOf(editing?.amount?.toString().orEmpty()) }
        var timeText by remember(editing) { mutableStateOf(editing?.timeText ?: "09:00 AM") }
        var notes by remember(editing) { mutableStateOf(editing?.notes.orEmpty()) }
        var recurrence by remember(editing) { mutableStateOf(editing?.recurrence ?: ReminderRecurrence.NEVER) }
        var vchType by remember(editing) { mutableStateOf(editing?.vchType ?: TransactionType.EXPENSE) }
        var selectedAccountId by remember(editing) { mutableStateOf(editing?.accountId) }
        var selectedCategoryId by remember(editing) { mutableStateOf(editing?.categoryId) }

        FullScreenModalScreen(
            title = if (editing == null) "Add Reminder" else "Edit Reminder",
            subtitle = "$selectedDay $monthTitle",
            onDismiss = {
                draftTemplateTitle = ""
                editingReminder = null
                showAddDialog = false
            },
            bottomBar = {
                SkeuoButton(
                    text = "Cancel",
                    onClick = {
                        draftTemplateTitle = ""
                        editingReminder = null
                        showAddDialog = false
                    },
                    modifier = Modifier.weight(1f)
                )
                LiquidGlassButton(
                    text = "Save",
                    onClick = {
                        if (title.isNotBlank()) {
                            val dCal = Calendar.getInstance().apply {
                                if (editing != null) {
                                    timeInMillis = editing.dateMillis
                                } else {
                                    set(viewYear, viewMonth, selectedDay, 9, 0, 0)
                                    set(Calendar.MILLISECOND, 0)
                                }
                            }
                            vm.saveReminder(
                                ReminderEntity(
                                    id = editing?.id ?: 0L,
                                    title = title.trim(),
                                    amount = amount.replace(",", "").toDoubleOrNull(),
                                    dateMillis = dCal.timeInMillis,
                                    timeText = timeText.trim(),
                                    notes = notes.trim(),
                                    isCompleted = editing?.isCompleted ?: false,
                                    createdAt = editing?.createdAt ?: System.currentTimeMillis(),
                                    recurrence = recurrence,
                                    accountId = selectedAccountId,
                                    categoryId = selectedCategoryId,
                                    vchType = vchType
                                )
                            )
                            draftTemplateTitle = ""
                            editingReminder = null
                            showAddDialog = false
                        }
                    },
                    modifier = Modifier.weight(1f).testTag("save_reminder_button")
                )
            }
        ) {
            MilkyCard(cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SkeuoTextField(value = title, onValueChange = { title = it }, label = "Title (e.g. Electricity Bill)")
                    Text("Type", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(TransactionType.EXPENSE, TransactionType.INCOME).forEach { t ->
                            SkeuoChip(TransactionType.label(t), vchType == t, { vchType = t; selectedCategoryId = null })
                        }
                    }
                    SkeuoTextField(
                        value = amount,
                        onValueChange = { amount = it },
                        label = "Amount (optional)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                    Text("Repeat Interval", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ReminderRecurrence.all) { interval ->
                            SkeuoChip(
                                label = ReminderRecurrence.label(interval),
                                selected = recurrence == interval,
                                onClick = { recurrence = interval },
                                modifier = Modifier.testTag("reminder_interval_${interval.lowercase()}")
                            )
                        }
                    }
                    if (accounts.isNotEmpty()) {
                        Text("Account (optional)", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item { SkeuoChip("None", selectedAccountId == null, { selectedAccountId = null }) }
                            items(accounts.filter { !it.isArchived }, key = { it.id }) { a ->
                                SkeuoChip(a.name, selectedAccountId == a.id, { selectedAccountId = a.id })
                            }
                        }
                    }
                    val matchingCats = categories.filter {
                        it.parentId == null && !it.isArchived &&
                            it.type == if (vchType == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
                    }
                    if (matchingCats.isNotEmpty()) {
                        Text("Category (optional)", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item { SkeuoChip("None", selectedCategoryId == null, { selectedCategoryId = null }) }
                            items(matchingCats, key = { it.id }) { c ->
                                SkeuoChip(c.name, selectedCategoryId == c.id, { selectedCategoryId = c.id })
                            }
                        }
                    }
                    SkeuoTextField(value = timeText, onValueChange = { timeText = it }, label = "Time")
                    SkeuoTextField(value = notes, onValueChange = { notes = it }, label = "Notes (optional)")
                }
            }
        }
    }
}

// ---------- EVENTS (Trip/Wedding/Project spend tracking) ----------
@Composable
fun EventsScreen(vm: FinanceViewModel, modifier: Modifier = Modifier) {
    BackHandler { vm.navigateMore(MoreRoute.HUB) }
    val events by vm.events.collectAsStateWithLifecycle()
    val transactions by vm.transactions.collectAsStateWithLifecycle()
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()

    var showAdd by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<EventEntity?>(null) }
    var selectedEventId by remember { mutableStateOf<Long?>(null) }
    var eventTab by remember { mutableIntStateOf(0) } // 0 = Active, 1 = Past / Archived
    var draftEventName by remember { mutableStateOf("") }

    val accMap = remember(accounts) { accounts.associateBy { it.id } }
    val catMap = remember(categories) { categories.associateBy { it.id } }

    val now = remember { System.currentTimeMillis() }
    val visibleEvents = remember(events, eventTab, now) {
        if (eventTab == 0) events.filter { !it.isArchived && it.endDateMillis >= now - 86_400_000L }
        else events.filter { it.isArchived || it.endDateMillis < now - 86_400_000L }
    }

    MilkyCanvasBackground(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                FeatureSubHeader(
                    title = "Events",
                    onBack = { vm.navigateMore(MoreRoute.HUB) },
                    trailing = {
                        LiquidGlassButton(
                            text = "CREATE",
                            icon = Icons.Rounded.Add,
                            onClick = { editingEvent = null; showAdd = true },
                            modifier = Modifier.testTag("add_event_button")
                        )
                    }
                )
            }

            item {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    GooeySegmentedMenu(
                        options = listOf("Active / Upcoming", "Past / Archived"),
                        selectedIndex = eventTab,
                        onSelect = { eventTab = it },
                        modifier = Modifier.testTag("events_tab_selector")
                    )
                }
            }

            if (visibleEvents.isEmpty()) {
                item {
                    MilkyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LiquidOrbIcon(Icons.Rounded.Event, OrbPurpleCore, OrbPurpleCore, OrbPurpleDeep, size = 56.dp, iconSize = 28.dp)
                            Text(
                                if (eventTab == 0) "No Active Events" else "No Past Events",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = InkPrimary
                            )
                            Text(
                                if (eventTab == 0) "Group spending for trips, weddings, or home projects and link transactions to them."
                                else "Completed or archived events will appear here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary,
                                textAlign = TextAlign.Center
                            )
                            if (eventTab == 0) {
                                Spacer(modifier = Modifier.height(4.dp))
                                val presets = listOf("Trip", "Wedding", "Home Renovation", "Medical")
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(presets) { p ->
                                        SkeuoChip(
                                            label = p,
                                            selected = false,
                                            onClick = {
                                                draftEventName = p
                                                editingEvent = null
                                                showAdd = true
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                items(visibleEvents, key = { it.id }) { ev ->
                    val linked = transactions.filter { it.event.equals(ev.name, ignoreCase = true) }
                    val gross = linked.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
                    val refunds = linked.filter { it.type == TransactionType.REFUND }.sumOf { it.amount }
                    val spent = (gross - refunds).coerceAtLeast(0.0)
                    val progress = if (ev.budgetAmount > 0) (spent / ev.budgetAmount).toFloat().coerceIn(0f, 1f) else 0f
                    MilkyCard(
                        cornerRadius = 20.dp,
                        onClick = { selectedEventId = ev.id },
                        modifier = Modifier.padding(horizontal = 16.dp).testTag("event_card_${ev.id}")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            LiquidOrbIcon(Icons.Rounded.Star, OrbOrangeCore, OrbOrangeCore, OrbOrangeDeep, size = 42.dp, iconSize = 20.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ev.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = InkPrimary)
                                Text(
                                    "${linked.size} transaction(s) • Net Spent ${Formatters.formatAmount(spent, settings.currencySymbol, settings.numberFormat, showDecimals = false)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (ev.budgetAmount > 0 && spent > ev.budgetAmount) ExpenseRed else InkSecondary
                                )
                            }
                            IconButton(onClick = { editingEvent = ev; showAdd = true }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit event", tint = GlassPurpleDeep)
                            }
                            IconButton(onClick = { vm.deleteEvent(ev) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete event", tint = ExpenseRed)
                            }
                        }
                        if (ev.budgetAmount > 0) {
                            Spacer(modifier = Modifier.height(10.dp))
                            SkeuoProgressBar(
                                progress = progress,
                                colorStart = if (spent > ev.budgetAmount) Color(0xFFF6E8EA) else Color(0xFFECEFF6),
                                colorEnd = if (spent > ev.budgetAmount) ExpenseRed else GlassPurpleCore
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Budget: ${Formatters.formatAmount(ev.budgetAmount, settings.currencySymbol, settings.numberFormat, showDecimals = false)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkMuted
                            )
                        }
                    }
                }
            }
        }
    }

    // Full-screen Event Detail (fragment_event_detail.xml parity)
    selectedEventId?.let { eId ->
        val ev = events.firstOrNull { it.id == eId }
        if (ev != null) {
            val linked = remember(transactions, ev.name) {
                transactions.filter { it.event.equals(ev.name, ignoreCase = true) }
                    .sortedByDescending { it.dateMillis }
            }
            val gross = linked.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
            val refunds = linked.filter { it.type == TransactionType.REFUND }.sumOf { it.amount }
            val netSpent = (gross - refunds).coerceAtLeast(0.0)
            val income = linked.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
            val remaining = ev.budgetAmount - netSpent
            val progress = if (ev.budgetAmount > 0) (netSpent / ev.budgetAmount).toFloat().coerceIn(0f, 1f) else 0f

            FullScreenModalScreen(
                title = ev.name,
                subtitle = "${Formatters.formatDate(ev.startDateMillis, settings.dateFormat)} – ${Formatters.formatDate(ev.endDateMillis, settings.dateFormat)}",
                onDismiss = { selectedEventId = null },
                trailingAction = {
                    SkeuoIconButton(Icons.Rounded.Edit, "Edit event", {
                        selectedEventId = null
                        editingEvent = ev
                        showAdd = true
                    }, visualSize = 40.dp)
                },
                bottomBar = {
                    SkeuoButton(
                        text = if (ev.isArchived) "Reactivate" else "Mark Past",
                        icon = if (ev.isArchived) Icons.Rounded.Replay else Icons.Rounded.Archive,
                        onClick = { vm.saveEvent(ev.copy(isArchived = !ev.isArchived)) },
                        modifier = Modifier.weight(1f)
                    )
                    LiquidGlassButton(
                        text = "Add Expense",
                        icon = Icons.Rounded.Add,
                        onClick = {
                            selectedEventId = null
                            vm.openQuickAdd(TransactionType.EXPENSE)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            ) {
                MilkyCard(cornerRadius = 22.dp, showGlossSwoosh = true) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Net Spent", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                            AmountText(Formatters.formatAmount(netSpent, settings.currencySymbol, settings.numberFormat, false), color = ExpenseRed, fontSize = 18.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Budget", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                            AmountText(Formatters.formatAmount(ev.budgetAmount, settings.currencySymbol, settings.numberFormat, false), color = InkPrimary, fontSize = 18.sp)
                        }
                    }
                    if (ev.budgetAmount > 0) {
                        Spacer(modifier = Modifier.height(10.dp))
                        SkeuoProgressBar(
                            progress = progress,
                            colorStart = if (netSpent > ev.budgetAmount) Color(0xFFF6E8EA) else Color(0xFFECEFF6),
                            colorEnd = if (netSpent > ev.budgetAmount) ExpenseRed else GlassPurpleCore,
                            height = 12.dp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            if (remaining >= 0) "Remaining: ${Formatters.formatAmount(remaining, settings.currencySymbol, settings.numberFormat, false)}"
                            else "Over budget: ${Formatters.formatAmount(-remaining, settings.currencySymbol, settings.numberFormat, false)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (remaining >= 0) IncomeGreen else ExpenseRed,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (income > 0.0) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Linked Income: ${Formatters.formatAmount(income, settings.currencySymbol, settings.numberFormat, false)}", style = MaterialTheme.typography.labelSmall, color = IncomeGreen)
                    }
                    if (ev.notes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(ev.notes, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                    }
                }
                Text("Linked Transactions (${linked.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (linked.isEmpty()) {
                    MilkyCard(cornerRadius = 16.dp) {
                        Text("No transactions tagged with \"${ev.name}\" yet. Enter \"${ev.name}\" in the Event field when adding a transaction.", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                    }
                } else {
                    linked.forEach { tx ->
                        TransactionRowCard(
                            tx = tx,
                            accountName = accMap[tx.accountId]?.let { accountDisplayName(it) } ?: "Account",
                            toAccountName = tx.toAccountId?.let { accMap[it]?.let { a -> accountDisplayName(a) } },
                            category = tx.categoryId?.let { catMap[it] },
                            currencySymbol = settings.currencySymbol,
                            numberFormat = settings.numberFormat,
                            dateFormat = settings.dateFormat,
                            hideBalances = settings.hideBalances,
                            account = accMap[tx.accountId],
                            toAccount = tx.toAccountId?.let { accMap[it] },
                            onClick = {}
                        )
                    }
                }
            }
        }
    }

    if (showAdd) {
        val editing = editingEvent
        var name by remember(editing, draftEventName) { mutableStateOf(editing?.name ?: draftEventName) }
        var budget by remember(editing) { mutableStateOf(editing?.budgetAmount?.let { if (it == 0.0) "" else it.toString() }.orEmpty()) }
        var notes by remember(editing) { mutableStateOf(editing?.notes.orEmpty()) }
        var durationDays by remember(editing) { mutableStateOf("7") }
        FullScreenModalScreen(
            title = if (editing == null) "Create Event" else "Edit Event",
            subtitle = "Track spending for a trip, wedding, or project",
            onDismiss = {
                draftEventName = ""
                editingEvent = null
                showAdd = false
            },
            bottomBar = {
                SkeuoButton(
                    text = "Cancel",
                    onClick = {
                        draftEventName = ""
                        editingEvent = null
                        showAdd = false
                    },
                    modifier = Modifier.weight(1f)
                )
                LiquidGlassButton(
                    text = "Save",
                    onClick = {
                        if (name.isNotBlank()) {
                            val start = editing?.startDateMillis ?: System.currentTimeMillis()
                            val days = durationDays.toLongOrNull()?.coerceIn(1L, 3650L) ?: 7L
                            val end = editing?.endDateMillis ?: (start + days * 86_400_000L)
                            vm.saveEvent(
                                EventEntity(
                                    id = editing?.id ?: 0L,
                                    name = name.trim(),
                                    budgetAmount = budget.replace(",", "").toDoubleOrNull() ?: 0.0,
                                    startDateMillis = start,
                                    endDateMillis = end,
                                    notes = notes.trim(),
                                    isArchived = editing?.isArchived ?: false,
                                    createdAt = editing?.createdAt ?: System.currentTimeMillis()
                                )
                            )
                            draftEventName = ""
                            editingEvent = null
                            showAdd = false
                        }
                    },
                    modifier = Modifier.weight(1f).testTag("save_event_button")
                )
            }
        ) {
            MilkyCard(cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SkeuoTextField(value = name, onValueChange = { name = it }, label = "Event Name (e.g. Northern Areas Trip)")
                    SkeuoTextField(
                        value = budget,
                        onValueChange = { budget = it },
                        label = "Event Budget (optional)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                    if (editing == null) {
                        SkeuoTextField(
                            value = durationDays,
                            onValueChange = { durationDays = it },
                            label = "Duration (days)",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                    SkeuoTextField(value = notes, onValueChange = { notes = it }, label = "Notes (optional)")
                }
            }
        }
    }
}

// ---------- INVESTMENTS ----------
@Composable
fun InvestmentsScreen(vm: FinanceViewModel, modifier: Modifier = Modifier) {
    BackHandler { vm.navigateMore(MoreRoute.HUB) }
    val investments by vm.investments.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }

    val totalInvested = investments.sumOf { it.investedAmount }
    val totalCurrent = investments.sumOf { it.currentValue }
    val totalPl = totalCurrent - totalInvested

    MilkyCanvasBackground(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                FeatureSubHeader(
                    title = "Investments",
                    onBack = { vm.navigateMore(MoreRoute.HUB) },
                    trailing = {
                        LiquidGlassButton(
                            text = "ADD",
                            icon = Icons.Rounded.Add,
                            onClick = { showAdd = true },
                            modifier = Modifier.testTag("add_investment_button")
                        )
                    }
                )
            }

            item {
                MilkyCard(
                    cornerRadius = 24.dp,
                    showGlossSwoosh = true,
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Text("Portfolio Current Value", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                    Text(
                        Formatters.formatAmount(totalCurrent, settings.currencySymbol, settings.numberFormat, showDecimals = settings.decimalPlaces > 0),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = InkPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Invested", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                            Text(Formatters.formatAmount(totalInvested, settings.currencySymbol, settings.numberFormat, showDecimals = false), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = InkPrimary)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Gain / Loss", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                            Text(
                                Formatters.formatAmount(totalPl, settings.currencySymbol, settings.numberFormat, showDecimals = false, includeSign = true),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (totalPl >= 0) IncomeGreen else ExpenseRed
                            )
                        }
                    }
                }
            }

            item {
                val assetBuckets = listOf(
                    Triple("Stocks", Icons.Rounded.ShowChart, OrbBlueCore),
                    Triple("Gold", Icons.Rounded.Diamond, OrbOrangeCore),
                    Triple("Mutual Fund", Icons.Rounded.PieChart, OrbPurpleCore),
                    Triple("Fixed Deposit", Icons.Rounded.AccountBalance, IncomeGreen),
                    Triple("Property", Icons.Rounded.HomeWork, GlassPurpleCore)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(assetBuckets) { (label, icon, tint) ->
                        val itemsForType = investments.filter { it.assetType.equals(label, ignoreCase = true) }
                        val valSum = itemsForType.sumOf { it.currentValue }
                        MilkyCard(
                            cornerRadius = 18.dp,
                            elevation = 6.dp,
                            contentPadding = PaddingValues(12.dp),
                            modifier = Modifier.width(136.dp)
                        ) {
                            LiquidOrbIcon(icon, tint, tint, tint, size = 34.dp, iconSize = 17.dp)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = InkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${itemsForType.size} holding(s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkMuted
                            )
                            Text(
                                Formatters.formatAmount(valSum, settings.currencySymbol, settings.numberFormat, showDecimals = false),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (valSum > 0) IncomeGreen else InkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (investments.isEmpty()) {
                item {
                    MilkyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Text(
                            "No investments recorded yet. Tap ADD to track stocks, gold, mutual funds, property, or fixed deposits.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary
                        )
                    }
                }
            } else {
                items(investments, key = { it.id }) { inv ->
                    val pl = inv.currentValue - inv.investedAmount
                    MilkyCard(
                        cornerRadius = 18.dp,
                        modifier = Modifier.padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            LiquidOrbIcon(Icons.Rounded.TrendingUp, IncomeGreen, IncomeGreen, IncomeGreen, size = 40.dp, iconSize = 20.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(inv.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = InkPrimary)
                                Text(
                                    listOfNotNull(inv.assetType, inv.quantity.takeIf { it.isNotBlank() }).joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkSecondary
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    Formatters.formatAmount(inv.currentValue, settings.currencySymbol, settings.numberFormat, showDecimals = false),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = InkPrimary
                                )
                                Text(
                                    Formatters.formatAmount(pl, settings.currencySymbol, settings.numberFormat, showDecimals = false, includeSign = true),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (pl >= 0) IncomeGreen else ExpenseRed
                                )
                            }
                            IconButton(onClick = { vm.deleteInvestment(inv) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = ExpenseRed)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var assetType by remember { mutableStateOf("Stocks") }
        var invested by remember { mutableStateOf("") }
        var current by remember { mutableStateOf("") }
        var qty by remember { mutableStateOf("") }
        val types = listOf("Stocks", "Gold", "Mutual Fund", "Fixed Deposit", "Property", "Other")
        FullScreenModalScreen(
            title = "Add Investment",
            subtitle = "Track stocks, gold, funds, property & deposits",
            onDismiss = { showAdd = false },
            bottomBar = {
                SkeuoButton("Cancel", { showAdd = false }, modifier = Modifier.weight(1f))
                LiquidGlassButton(
                    text = "Save",
                    onClick = {
                        val invAmt = invested.toDoubleOrNull() ?: 0.0
                        val curAmt = current.toDoubleOrNull() ?: invAmt
                        if (name.isNotBlank()) {
                            vm.saveInvestment(InvestmentEntity(name = name.trim(), assetType = assetType, investedAmount = invAmt, currentValue = curAmt, quantity = qty.trim()))
                            showAdd = false
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        ) {
            MilkyCard(cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SkeuoTextField(value = name, onValueChange = { name = it }, label = "Asset Name")
                    Text("Asset Type", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(types) { t ->
                            SkeuoChip(t, assetType == t, { assetType = t })
                        }
                    }
                    SkeuoTextField(value = invested, onValueChange = { invested = it }, label = "Invested Amount", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    SkeuoTextField(value = current, onValueChange = { current = it }, label = "Current Value", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    SkeuoTextField(value = qty, onValueChange = { qty = it }, label = "Units / Quantity (optional)")
                }
            }
        }
    }
}

// ---------- TRAVEL MODE ----------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TravelModeScreen(vm: FinanceViewModel, modifier: Modifier = Modifier) {
    BackHandler { vm.navigateMore(MoreRoute.HUB) }
    val settings by vm.settings.collectAsStateWithLifecycle()

    var enabled by remember(settings.travelModeEnabled) { mutableStateOf(settings.travelModeEnabled) }
    var code by remember(settings.travelCurrencyCode) { mutableStateOf(settings.travelCurrencyCode) }
    var symbol by remember(settings.travelCurrencySymbol) { mutableStateOf(settings.travelCurrencySymbol) }
    var rateText by remember(settings.travelExchangeRate) { mutableStateOf(settings.travelExchangeRate.toString()) }
    var location by remember(settings.travelLocation) { mutableStateOf(settings.travelLocation) }
    var startDateMillis by remember(settings.travelStartDateMillis) { mutableStateOf(settings.travelStartDateMillis) }
    var endDateMillis by remember(settings.travelEndDateMillis) { mutableStateOf(settings.travelEndDateMillis) }
    var pickingStartDate by remember { mutableStateOf(false) }
    var pickingEndDate by remember { mutableStateOf(false) }

    MilkyCanvasBackground(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 110.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item { FeatureSubHeader(title = "Travel Mode", onBack = { vm.navigateMore(MoreRoute.HUB) }) }

            item {
                MilkyCard(cornerRadius = 24.dp, showGlossSwoosh = true) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        LiquidOrbIcon(Icons.Rounded.FlightTakeoff, OrbBlueCore, OrbBlueCore, OrbBlueCore, size = 46.dp, iconSize = 22.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Travel Mode", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = InkPrimary)
                            Text("Reference a foreign currency & exchange rate while traveling", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                        }
                        Switch(checked = enabled, onCheckedChange = { enabled = it })
                    }
                }
            }

            item {
                MilkyCard(cornerRadius = 22.dp) {
                    Text("Trip Details", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = InkPrimary)
                    Spacer(modifier = Modifier.height(10.dp))
                    SkeuoTextField(value = location, onValueChange = { location = it }, label = "Destination City / Country")
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SkeuoButton(
                            text = if (startDateMillis > 0L) Formatters.formatDate(startDateMillis, settings.dateFormat) else "Start Date",
                            icon = Icons.Rounded.DateRange,
                            onClick = { pickingStartDate = true },
                            modifier = Modifier.weight(1f).testTag("travel_start_date_btn")
                        )
                        SkeuoButton(
                            text = if (endDateMillis > 0L) Formatters.formatDate(endDateMillis, settings.dateFormat) else "End Date",
                            icon = Icons.Rounded.Event,
                            onClick = { pickingEndDate = true },
                            modifier = Modifier.weight(1f).testTag("travel_end_date_btn")
                        )
                    }
                    if (startDateMillis > 0L && endDateMillis >= startDateMillis) {
                        val days = (((endDateMillis - startDateMillis) / (1000L * 60 * 60 * 24)) + 1L).coerceAtLeast(1L)
                        Spacer(modifier = Modifier.height(6.dp))
                        SkeuoBadge("Trip duration: $days day(s)", GlassPurpleDeep, GlassPurpleSoft)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Travel Currency", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SupportedCurrencies.list.take(4).forEach { cur ->
                            FilterChip(
                                selected = code == cur.code,
                                onClick = { code = cur.code; symbol = cur.symbol },
                                label = { Text(cur.code) }
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SupportedCurrencies.list.drop(4).forEach { cur ->
                            FilterChip(
                                selected = code == cur.code,
                                onClick = { code = cur.code; symbol = cur.symbol },
                                label = { Text(cur.code) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    SkeuoTextField(
                        value = rateText,
                        onValueChange = { rateText = it },
                        label = "Exchange Rate (1 $code = ? ${settings.currencyCode})",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    val parsedRate = rateText.toDoubleOrNull() ?: 1.0
                    MilkyCard(
                        cornerRadius = 16.dp,
                        elevation = 4.dp,
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Text("Live Conversion Preview", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                "1 $code",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = InkPrimary
                            )
                            Text(
                                "= ${Formatters.formatAmountWithPrecision(parsedRate, settings.currencySymbol, settings.numberFormat, settings.decimalPlaces.coerceAtLeast(2))}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = GlassPurpleCore
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                "100 $code",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                            Text(
                                "= ${Formatters.formatAmountWithPrecision(parsedRate * 100.0, settings.currencySymbol, settings.numberFormat, settings.decimalPlaces)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = IncomeGreen
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    LiquidGlassButton(
                        text = "Save Travel Settings",
                        icon = Icons.Rounded.Check,
                        onClick = {
                            val safeEnd = if (endDateMillis > 0L && startDateMillis > 0L && endDateMillis < startDateMillis) startDateMillis else endDateMillis
                            vm.setTravelMode(
                                enabled = enabled,
                                currencyCode = code,
                                currencySymbol = symbol,
                                exchangeRate = rateText.toDoubleOrNull() ?: 1.0,
                                location = location,
                                startDateMillis = startDateMillis,
                                endDateMillis = safeEnd
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    if (pickingStartDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = if (startDateMillis > 0L) startDateMillis else System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { pickingStartDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { startDateMillis = it }
                    pickingStartDate = false
                }) { Text("Set", color = GlassPurpleDeep, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pickingStartDate = false }) { Text("Cancel") }
            }
        ) { DatePicker(state = state) }
    }

    if (pickingEndDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = if (endDateMillis > 0L) endDateMillis else System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { pickingEndDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { endDateMillis = it }
                    pickingEndDate = false
                }) { Text("Set", color = GlassPurpleDeep, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pickingEndDate = false }) { Text("Cancel") }
            }
        ) { DatePicker(state = state) }
    }
}

// ---------- NOTIFICATIONS (Computed live alerts) ----------
@Composable
fun NotificationsScreen(vm: FinanceViewModel, modifier: Modifier = Modifier) {
    BackHandler { vm.navigateMore(MoreRoute.HUB) }
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val budgets by vm.budgetStatuses.collectAsStateWithLifecycle()
    val recurring by vm.recurringRules.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()

    val now = System.currentTimeMillis()
    val dueReminders = reminders.filter { !it.isCompleted && it.dateMillis <= now + 86_400_000L * 3 }
    val overBudgets = budgets.filter { it.isOverspent || it.progress >= 0.85f }
    val dueRecurring = recurring.filter { it.isActive && it.nextDueDateMillis <= now + 86_400_000L * 3 }

    MilkyCanvasBackground(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 110.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { FeatureSubHeader(title = "Notifications", onBack = { vm.navigateMore(MoreRoute.HUB) }) }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val tiles = listOf(
                        Triple("Reminders", dueReminders.size, MoreRoute.REMINDERS to OrbOrangeCore),
                        Triple("Budgets", overBudgets.size, MoreRoute.BUDGETS to ExpenseRed),
                        Triple("Recurring", dueRecurring.size, MoreRoute.RECURRING to OrbBlueCore)
                    )
                    tiles.forEach { (label, count, routeColor) ->
                        MilkyCard(
                            cornerRadius = 18.dp,
                            elevation = 6.dp,
                            contentPadding = PaddingValues(12.dp),
                            onClick = { vm.navigateMore(routeColor.first) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("$count", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = routeColor.second)
                            Text(label, style = MaterialTheme.typography.labelSmall, color = InkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            if (dueReminders.isEmpty() && overBudgets.isEmpty() && dueRecurring.isEmpty()) {
                item {
                    MilkyCard {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp)
                        ) {
                            LiquidOrbIcon(Icons.Rounded.NotificationsNone, GlassPurpleCore, GlassPurpleCore, OrbPurpleDeep, size = 56.dp, iconSize = 28.dp)
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("All Caught Up", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = InkPrimary)
                            Text("No overdue reminders, overspent budgets, or due recurring rules right now.", style = MaterialTheme.typography.bodySmall, color = InkSecondary, textAlign = TextAlign.Center)
                        }
                    }
                }
            }

            items(overBudgets, key = { "b_${it.budget.id}" }) { bs ->
                MilkyCard(cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp), onClick = { vm.navigateMore(MoreRoute.BUDGETS) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LiquidOrbIcon(Icons.Rounded.WarningAmber, if (bs.isOverspent) ExpenseRed else OrbOrangeCore, ExpenseRed, ExpenseRed, size = 40.dp, iconSize = 20.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (bs.isOverspent) "Budget Exceeded: ${bs.categoryName}" else "Budget Alert: ${bs.categoryName}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = InkPrimary
                            )
                            Text(
                                "${Formatters.formatAmount(bs.spent, settings.currencySymbol, settings.numberFormat, showDecimals = false)} of ${Formatters.formatAmount(bs.budget.limitAmount, settings.currencySymbol, settings.numberFormat, showDecimals = false)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (bs.isOverspent) ExpenseRed else InkSecondary
                            )
                        }
                    }
                }
            }

            items(dueReminders, key = { "r_${it.id}" }) { rem ->
                MilkyCard(cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp), onClick = { vm.navigateMore(MoreRoute.REMINDERS) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LiquidOrbIcon(Icons.Rounded.Alarm, OrbOrangeCore, OrbOrangeCore, OrbOrangeDeep, size = 40.dp, iconSize = 20.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rem.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = InkPrimary)
                            Text("Due ${Formatters.formatDate(rem.dateMillis, settings.dateFormat)} ${rem.timeText}", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                        }
                    }
                }
            }

            items(dueRecurring, key = { "rec_${it.id}" }) { rule ->
                MilkyCard(cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp), onClick = { vm.navigateMore(MoreRoute.RECURRING) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LiquidOrbIcon(Icons.Rounded.Repeat, OrbBlueCore, OrbBlueCore, OrbBlueCore, size = 40.dp, iconSize = 20.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Recurring Due: ${rule.title}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = InkPrimary)
                            Text("Scheduled ${Formatters.formatDate(rule.nextDueDateMillis, settings.dateFormat)}", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                        }
                    }
                }
            }
        }
    }
}

// ---------- ABOUT & HELP ----------
@Composable
fun AboutHelpScreen(vm: FinanceViewModel, modifier: Modifier = Modifier) {
    BackHandler { vm.navigateMore(MoreRoute.HUB) }
    val context = LocalContext.current
    MilkyCanvasBackground(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { FeatureSubHeader(title = "About & Help", onBack = { vm.navigateMore(MoreRoute.HUB) }) }

            item {
                MilkyCard(cornerRadius = 24.dp, showGlossSwoosh = true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LiquidOrbIcon(Icons.Rounded.AccountBalanceWallet, GlassPurpleCore, GlassPurpleCore, OrbPurpleDeep, size = 50.dp, iconSize = 26.dp, isCircle = false)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("My Finance Manager", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = InkPrimary)
                            Text("Version 2.0 • Offline Personal Ledger", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        "A permanent, offline-first personal finance manager with double-entry balance consistency, Hysab Kytab migration, encrypted backups, calendar reminders, events, investments, and 12 financial reports.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LiquidGlassButton(
                        text = "Invite Friends & Family",
                        icon = Icons.Rounded.Share,
                        onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "Track budgets, accounts, debts, and reports offline with My Finance Manager.")
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share App"))
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                MilkyCard(cornerRadius = 20.dp) {
                    Text("Quick Guide", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = InkPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    listOf(
                        "Transfers & ATM" to "Moving money between accounts (e.g., Bank to Cash) updates both balances without inflating income or expenses.",
                        "People Tab" to "Use Pay, Receive, Lend, or Borrow in Add Transaction to keep personal debt balances separated from spending.",
                        "Hysab Kytab Import" to "Open More → Migration Center to import ACTIVITIES, ACCOUNT, and CATEGORY Excel files with duplicate detection.",
                        "Encrypted Backup" to "Export AES-256-GCM backups anytime from More → Backup & Restore."
                    ).forEach { (q, a) ->
                        Text(q, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = GlassPurpleCore)
                        Text(a, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}
