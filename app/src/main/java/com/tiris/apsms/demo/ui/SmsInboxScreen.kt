package com.tiris.apsms.demo.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.tiris.apsms.demo.R
import com.tiris.apsms.demo.sms.ClassificationSource
import com.tiris.apsms.demo.sms.DeepSeekConfig
import com.tiris.apsms.demo.sms.SmsClassifierScheduler
import com.tiris.apsms.demo.sms.SmsInbox
import com.tiris.apsms.demo.sms.SmsLevel
import com.tiris.apsms.demo.sms.SmsMessage
import com.tiris.apsms.demo.sms.SmsNotifications
import com.tiris.apsms.demo.sms.startOfLocalDay
import com.tiris.apsms.demo.ui.theme.DemoAiSmsTheme
import com.tiris.apsms.demo.ui.theme.LocalSmsAccentColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

data class SmsPermissionState(
    val smsGranted: Boolean,
    val smsShouldShowRationale: Boolean,
    val smsRequested: Boolean,
    val notificationsEnabled: Boolean,
    val canRequestNotificationPermission: Boolean,
    val notificationShouldShowRationale: Boolean,
    val notificationRequested: Boolean,
)

@Composable
fun SmsInboxRoute() {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var smsGranted by remember { mutableStateOf(context.hasReceiveSmsPermission()) }
    var smsRequested by rememberSaveable { mutableStateOf(false) }
    var notificationsEnabled by remember { mutableStateOf(context.areAppNotificationsEnabled()) }
    var notificationRequested by rememberSaveable { mutableStateOf(false) }
    var permissionVersion by remember { mutableStateOf(0) }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        smsGranted = granted
        smsRequested = true
        permissionVersion++
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notificationsEnabled = granted && context.areAppNotificationsEnabled()
        notificationRequested = true
        permissionVersion++
    }

    val lifecycleOwner = activity as? LifecycleOwner
    DisposableEffect(lifecycleOwner) {
        if (lifecycleOwner == null) return@DisposableEffect onDispose {}
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                smsGranted = context.hasReceiveSmsPermission()
                notificationsEnabled = context.areAppNotificationsEnabled()
                permissionVersion++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val inboxState by remember(context) {
        SmsInbox.observe(context.applicationContext)
    }.collectAsState()

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            SmsClassifierScheduler.enqueuePending(context.applicationContext)
        }
    }

    val smsShouldShowRationale = remember(smsGranted, permissionVersion) {
        !smsGranted &&
            activity?.shouldShowRequestPermissionRationale(Manifest.permission.RECEIVE_SMS) == true
    }
    val canRequestNotificationPermission =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val notificationShouldShowRationale = remember(notificationsEnabled, permissionVersion) {
        canRequestNotificationPermission &&
            !notificationsEnabled &&
            activity?.shouldShowRequestPermissionRationale(
                Manifest.permission.POST_NOTIFICATIONS,
            ) == true
    }

    val nowMillis = System.currentTimeMillis()
    val todayStart = startOfLocalDay(nowMillis)
    val suppressedToday = inboxState.suppressedByDay[todayStart] ?: 0

    SmsInboxScreen(
        messages = inboxState.messages,
        suppressedToday = suppressedToday,
        permissionState = SmsPermissionState(
            smsGranted = smsGranted,
            smsShouldShowRationale = smsShouldShowRationale,
            smsRequested = smsRequested,
            notificationsEnabled = notificationsEnabled,
            canRequestNotificationPermission = canRequestNotificationPermission,
            notificationShouldShowRationale = notificationShouldShowRationale,
            notificationRequested = notificationRequested,
        ),
        deepSeekConfigured = deepSeekConfigured(),
        onRequestSmsPermission = {
            smsPermissionLauncher.launch(Manifest.permission.RECEIVE_SMS)
        },
        onRequestNotificationPermission = {
            if (canRequestNotificationPermission) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        },
        onOpenSettings = {
            val intent = Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
            runCatching { context.startActivity(intent) }
        },
        onToggleTodo = { id, completed ->
            val appContext = context.applicationContext
            SmsInbox.markTodoCompleted(appContext, id, completed)
            if (completed) {
                SmsNotifications.cancel(appContext, id)
            }
        },
    )
}

@Composable
private fun deepSeekConfigured(): Boolean = remember { DeepSeekConfig.isConfigured }

@Composable
fun SmsInboxScreen(
    messages: List<SmsMessage>,
    suppressedToday: Int,
    permissionState: SmsPermissionState,
    deepSeekConfigured: Boolean,
    onRequestSmsPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleTodo: (String, Boolean) -> Unit,
) {
    val nowMillis = System.currentTimeMillis()
    val todayStart = startOfLocalDay(nowMillis)
    val visibleMessages = messages.filter { !it.level.isSuppressed }
    val todayMessages = messages.filter { it.timestamp >= todayStart }
    val totalToday = todayMessages.size + suppressedToday
    val urgentCount = todayMessages.count { it.level == SmsLevel.URGENT }
    val todoTodayPendingCount = todayMessages.count { it.level == SmsLevel.TODO && !it.todoCompleted }
    val noticeCount = todayMessages.count { it.level == SmsLevel.NOTICE }
    val suppressedCount = suppressedToday + todayMessages.count { it.level.isSuppressed }
    val completedToday = todayMessages.count { it.level == SmsLevel.TODO && it.todoCompleted }
    val pendingAnalysisCount = visibleMessages.count {
        it.level == SmsLevel.UNKNOWN || it.source == ClassificationSource.PENDING
    }
    val deepSeekCount = visibleMessages.count { it.source == ClassificationSource.DEEPSEEK }
    val fallbackCount = visibleMessages.count { it.source == ClassificationSource.LOCAL_FALLBACK }
    val todoItems = visibleMessages
        .filter { it.level == SmsLevel.TODO && !it.todoCompleted }
        .sortedByDescending { it.timestamp }
    val recentMessages = visibleMessages.sortedByDescending { it.timestamp }
    val attentionCount = urgentCount + todoTodayPendingCount
    val guarding = permissionState.smsGranted && permissionState.notificationsEnabled
    val accents = LocalSmsAccentColors.current

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "header") {
                AssistantHeader(nowMillis = nowMillis, guarding = guarding)
            }

            if (!permissionState.smsGranted) {
                item(key = "sms-permission") {
                    SmsPermissionCard(
                        shouldShowRationale = permissionState.smsShouldShowRationale,
                        permissionRequested = permissionState.smsRequested,
                        onRequestPermission = onRequestSmsPermission,
                        onOpenSettings = onOpenSettings,
                    )
                }
            } else if (!permissionState.notificationsEnabled) {
                item(key = "notification-permission") {
                    NotificationPermissionCard(
                        state = permissionState,
                        onRequestPermission = onRequestNotificationPermission,
                        onOpenSettings = onOpenSettings,
                    )
                }
            } else {
                item(key = "guard-status") {
                    GuardStatusCard()
                }
            }

            item(key = "overview") {
                AssistantHeroCard(
                    nowMillis = nowMillis,
                    total = totalToday,
                    attentionCount = attentionCount,
                    suppressedCount = suppressedCount,
                    pendingAnalysisCount = pendingAnalysisCount,
                    deepSeekCount = deepSeekCount,
                    fallbackCount = fallbackCount,
                    deepSeekConfigured = deepSeekConfigured,
                )
            }

            item(key = "breakdown") {
                TodayOverviewCard(
                    total = totalToday,
                    urgentCount = urgentCount,
                    todoCount = todoTodayPendingCount,
                    noticeCount = noticeCount,
                    suppressedCount = suppressedCount,
                    pendingAnalysisCount = pendingAnalysisCount,
                    deepSeekCount = deepSeekCount,
                    fallbackCount = fallbackCount,
                    deepSeekConfigured = deepSeekConfigured,
                )
            }

            item(key = "todo-header") {
                SectionHeader(
                    title = stringResource(R.string.todo_section_title),
                    subtitle = stringResource(R.string.todo_section_subtitle),
                    icon = SmsIcons.Clock,
                    accentColor = accents.todo,
                    accentContainer = accents.todoSoft,
                    badge = stringResource(R.string.todo_count, todoItems.size),
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            if (todoItems.isEmpty()) {
                item(key = "todo-empty") {
                    TodoEmptyCard()
                }
            } else {
                items(items = todoItems, key = { message -> "todo-${message.id}" }) { message ->
                    TodoCard(
                        message = message,
                        nowMillis = nowMillis,
                        onComplete = { onToggleTodo(message.id, true) },
                    )
                }
            }

            if (completedToday > 0) {
                item(key = "todo-completed") {
                    CompletedTodayNote(count = completedToday)
                }
            }

            item(key = "recent-header") {
                SectionHeader(
                    title = stringResource(R.string.recent_section_title),
                    subtitle = stringResource(R.string.recent_section_subtitle),
                    icon = SmsIcons.Inbox,
                    accentColor = MaterialTheme.colorScheme.primary,
                    accentContainer = MaterialTheme.colorScheme.primaryContainer,
                    badge = if (recentMessages.isNotEmpty()) {
                        stringResource(R.string.recent_count, recentMessages.size)
                    } else {
                        null
                    },
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            if (suppressedCount > 0) {
                item(key = "suppressed-note") {
                    SuppressedBanner(count = suppressedCount)
                }
            }

            if (recentMessages.isEmpty()) {
                item(key = "recent-empty") {
                    EmptyInbox()
                }
            } else {
                items(items = recentMessages, key = { message -> "sms-${message.id}" }) { message ->
                    SmsMessageCard(message = message, nowMillis = nowMillis)
                }
            }
        }
    }
}

@Composable
private fun AssistantHeader(nowMillis: Long, guarding: Boolean) {
    val dateText = remember(nowMillis) {
        SimpleDateFormat("M月d日 EEE", Locale.getDefault()).format(Date(nowMillis))
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AssistantAvatar(online = guarding)
        Spacer(Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = stringResource(R.string.assistant_name),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.assistant_subtitle, dateText),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AssistantAvatar(online: Boolean, modifier: Modifier = Modifier) {
    val accents = LocalSmsAccentColors.current
    Box(modifier = modifier.size(48.dp)) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .align(Alignment.Center)
                .clip(RoundedCornerShape(15.dp))
                .background(Brush.linearGradient(listOf(accents.heroStart, accents.heroEnd))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = SmsIcons.Sparkles,
                contentDescription = null,
                tint = accents.onHero,
                modifier = Modifier.size(23.dp),
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(14.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(if (online) accents.success else accents.todo),
            )
        }
    }
}

@Composable
private fun AssistantHeroCard(
    nowMillis: Long,
    total: Int,
    attentionCount: Int,
    suppressedCount: Int,
    pendingAnalysisCount: Int,
    deepSeekCount: Int,
    fallbackCount: Int,
    deepSeekConfigured: Boolean,
) {
    val accents = LocalSmsAccentColors.current
    val hour = remember(nowMillis) {
        Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.HOUR_OF_DAY)
    }
    val greeting = stringResource(
        when (hour) {
            in 5..10 -> R.string.assistant_greeting_morning
            in 11..12 -> R.string.assistant_greeting_noon
            in 13..17 -> R.string.assistant_greeting_afternoon
            else -> R.string.assistant_greeting_evening
        },
    )
    val headline = if (total == 0) {
        stringResource(R.string.hero_headline_empty)
    } else {
        stringResource(R.string.hero_headline_format, total)
    }
    val subline = when {
        total == 0 -> stringResource(R.string.hero_subline_empty)
        attentionCount > 0 && suppressedCount > 0 ->
            stringResource(R.string.hero_subline_attention_muted, attentionCount, suppressedCount)
        attentionCount > 0 -> stringResource(R.string.hero_subline_attention, attentionCount)
        suppressedCount > 0 -> stringResource(R.string.hero_subline_muted, suppressedCount)
        else -> stringResource(R.string.hero_subline_calm)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = accents.heroEnd,
        contentColor = accents.onHero,
        shadowElevation = 3.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(accents.heroStart, accents.heroEnd))),
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.07f),
                    radius = size.minDimension * 0.62f,
                    center = Offset(size.width * 0.94f, size.height * 0.02f),
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.05f),
                    radius = size.minDimension * 0.38f,
                    center = Offset(size.width * 1.02f, size.height * 1.02f),
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.labelLarge,
                        color = accents.onHeroMuted,
                        modifier = Modifier.weight(1f),
                    )
                    HeroAiChip(
                        deepSeekConfigured = deepSeekConfigured,
                        pendingAnalysisCount = pendingAnalysisCount,
                        deepSeekCount = deepSeekCount,
                        fallbackCount = fallbackCount,
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = headline,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = accents.onHero,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = subline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = accents.onHeroMuted,
                )
            }
        }
    }
}

@Composable
private fun HeroAiChip(
    deepSeekConfigured: Boolean,
    pendingAnalysisCount: Int,
    deepSeekCount: Int,
    fallbackCount: Int,
) {
    val accents = LocalSmsAccentColors.current
    val text = when {
        !deepSeekConfigured -> stringResource(R.string.hero_ai_local)
        pendingAnalysisCount > 0 -> stringResource(R.string.hero_ai_pending)
        deepSeekCount > 0 && fallbackCount > 0 -> stringResource(R.string.hero_ai_hybrid)
        deepSeekCount == 0 && fallbackCount > 0 -> stringResource(R.string.hero_ai_fallback)
        else -> stringResource(R.string.hero_ai_deepseek)
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(accents.heroGlass)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = SmsIcons.Sparkles,
            contentDescription = null,
            tint = accents.onHero,
            modifier = Modifier.size(12.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = accents.onHero,
            maxLines = 1,
        )
    }
}

@Composable
private fun AssistantCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f),
    shape: Shape = RoundedCornerShape(22.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(content = content)
    }
}

@Composable
private fun SmsPermissionCard(
    shouldShowRationale: Boolean,
    permissionRequested: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    AssistantCard(
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = contentColor,
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.68f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = SmsIcons.ShieldCheck,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(23.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.sms_permission_needed_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                text = stringResource(
                    if (shouldShowRationale) {
                        R.string.sms_permission_rationale
                    } else {
                        R.string.sms_permission_needed_message
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor.copy(alpha = 0.88f),
            )
            PermissionFeatures(
                features = listOf(
                    stringResource(R.string.permission_feature_background),
                    stringResource(R.string.permission_feature_ai),
                    stringResource(R.string.permission_feature_mute),
                ),
                contentColor = contentColor,
            )
            Button(
                onClick = if (permissionRequested && !shouldShowRationale) {
                    onOpenSettings
                } else {
                    onRequestPermission
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Text(
                    text = stringResource(
                        when {
                            permissionRequested && !shouldShowRationale -> R.string.sms_open_settings
                            shouldShowRationale -> R.string.sms_retry_permission
                            else -> R.string.sms_request_permission
                        },
                    ),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun NotificationPermissionCard(
    state: SmsPermissionState,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val contentColor = MaterialTheme.colorScheme.onTertiaryContainer
    val openSettings = !state.canRequestNotificationPermission ||
        (state.notificationRequested && !state.notificationShouldShowRationale)
    AssistantCard(
        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = contentColor,
        borderColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.68f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = SmsIcons.Bell,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(23.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.notification_permission_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                text = stringResource(
                    if (state.notificationShouldShowRationale) {
                        R.string.notification_permission_rationale
                    } else {
                        R.string.notification_permission_message
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor.copy(alpha = 0.88f),
            )
            PermissionFeatures(
                features = listOf(
                    stringResource(R.string.notification_feature_realtime),
                    stringResource(R.string.notification_feature_silent),
                    stringResource(R.string.notification_feature_quiet),
                ),
                contentColor = contentColor,
            )
            Button(
                onClick = if (openSettings) onOpenSettings else onRequestPermission,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.tertiary,
                    contentColor = MaterialTheme.colorScheme.onTertiary,
                ),
            ) {
                Text(
                    text = stringResource(
                        when {
                            openSettings -> R.string.notification_permission_open_settings
                            state.notificationShouldShowRationale ->
                                R.string.notification_permission_retry
                            else -> R.string.notification_permission_request
                        },
                    ),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun PermissionFeatures(
    features: List<String>,
    contentColor: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        features.forEach { feature ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = SmsIcons.CheckCircle,
                    contentDescription = null,
                    tint = contentColor.copy(alpha = 0.85f),
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = feature,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = contentColor.copy(alpha = 0.9f),
                )
            }
        }
    }
}

@Composable
private fun GuardStatusCard() {
    val accents = LocalSmsAccentColors.current
    AssistantCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accents.successSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = SmsIcons.ShieldCheck,
                    contentDescription = null,
                    tint = accents.success,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = stringResource(R.string.guard_active_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.guard_active_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = SmsIcons.CheckCircle,
                contentDescription = null,
                tint = accents.success,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun TodayOverviewCard(
    total: Int,
    urgentCount: Int,
    todoCount: Int,
    noticeCount: Int,
    suppressedCount: Int,
    pendingAnalysisCount: Int,
    deepSeekCount: Int,
    fallbackCount: Int,
    deepSeekConfigured: Boolean,
) {
    val accents = LocalSmsAccentColors.current
    AssistantCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.overview_breakdown_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                TagBadge(
                    text = stringResource(R.string.overview_breakdown_total, total),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }

            if (total > 0) {
                ProportionBar(
                    urgentCount = urgentCount,
                    todoCount = todoCount,
                    noticeCount = noticeCount,
                    suppressedCount = suppressedCount,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatTile(
                    count = urgentCount,
                    label = stringResource(R.string.overview_urgent),
                    icon = SmsIcons.Flash,
                    containerColor = accents.urgentSoft,
                    contentColor = accents.onUrgentSoft,
                    modifier = Modifier.weight(1f),
                )
                StatTile(
                    count = todoCount,
                    label = stringResource(R.string.overview_todo),
                    icon = SmsIcons.Clock,
                    containerColor = accents.todoSoft,
                    contentColor = accents.onTodoSoft,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatTile(
                    count = noticeCount,
                    label = stringResource(R.string.overview_notice),
                    icon = SmsIcons.Info,
                    containerColor = accents.noticeSoft,
                    contentColor = accents.onNoticeSoft,
                    modifier = Modifier.weight(1f),
                )
                StatTile(
                    count = suppressedCount,
                    label = stringResource(R.string.overview_suppressed),
                    icon = SmsIcons.MutedBell,
                    containerColor = accents.mutedSoft,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = SmsIcons.Sparkles,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(13.dp),
                    )
                }
                Text(
                    text = overviewAiStatus(
                        deepSeekConfigured = deepSeekConfigured,
                        pendingAnalysisCount = pendingAnalysisCount,
                        deepSeekCount = deepSeekCount,
                        fallbackCount = fallbackCount,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ProportionBar(
    urgentCount: Int,
    todoCount: Int,
    noticeCount: Int,
    suppressedCount: Int,
) {
    val accents = LocalSmsAccentColors.current
    val segments = listOf(
        urgentCount to accents.urgent,
        todoCount to accents.todo,
        noticeCount to accents.notice,
        suppressedCount to accents.muted,
    ).filter { (count, _) -> count > 0 }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        segments.forEach { (count, color) ->
            Box(
                modifier = Modifier
                    .weight(count.toFloat())
                    .fillMaxHeight()
                    .background(color),
            )
        }
    }
}

@Composable
private fun overviewAiStatus(
    deepSeekConfigured: Boolean,
    pendingAnalysisCount: Int,
    deepSeekCount: Int,
    fallbackCount: Int,
): String = when {
    !deepSeekConfigured -> stringResource(R.string.overview_ai_local_only)
    pendingAnalysisCount > 0 ->
        stringResource(R.string.overview_ai_pending_format, pendingAnalysisCount)
    deepSeekCount == 0 && fallbackCount == 0 -> stringResource(R.string.overview_ai_ready)
    else -> stringResource(R.string.overview_ai_counts, deepSeekCount, fallbackCount)
}

@Composable
private fun StatTile(
    count: Int,
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(contentColor.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(15.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.84f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    icon: ImageVector,
    accentColor: Color,
    accentContainer: Color,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    badge: String? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(accentContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(Modifier.width(9.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            if (badge != null) {
                TagBadge(
                    text = badge,
                    containerColor = accentContainer,
                    contentColor = accentColor,
                )
            }
        }
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 37.dp),
            )
        }
    }
}

@Composable
private fun TagBadge(text: String, containerColor: Color, contentColor: Color) {
    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun TodoCard(
    message: SmsMessage,
    nowMillis: Long,
    onComplete: () -> Unit,
) {
    val accents = LocalSmsAccentColors.current
    val completeLabel = stringResource(R.string.todo_mark_done)
    val unknownTime = stringResource(R.string.sms_unknown_time)
    val category = message.category.ifBlank { stringResource(R.string.category_unknown) }
    val timeText = formatMessageTime(message.timestamp, nowMillis, unknownTime)
    val source = sourceLabel(message)

    AssistantCard(borderColor = accents.todo.copy(alpha = 0.26f)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(accents.todo),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 13.dp, end = 10.dp, top = 12.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SenderAvatar(
                        sender = message.sender,
                        background = accents.todoSoft,
                        foreground = accents.onTodoSoft,
                        size = 36,
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = message.sender,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            TagBadge(
                                text = category,
                                containerColor = accents.todoSoft,
                                contentColor = accents.onTodoSoft,
                            )
                            Text(
                                text = "$timeText · $source",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Checkbox(
                        checked = false,
                        onCheckedChange = { checked -> if (checked) onComplete() },
                        colors = CheckboxDefaults.colors(
                            checkedColor = MaterialTheme.colorScheme.primary,
                            uncheckedColor = accents.todo,
                            checkmarkColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .padding(start = 2.dp)
                            .semantics { contentDescription = completeLabel },
                    )
                }
                Text(
                    text = message.summary.ifBlank { message.body },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                if (message.action.isNotBlank()) {
                    NextStepBanner(
                        action = message.action,
                        accentColor = accents.onTodoSoft,
                        containerColor = accents.todoSoft,
                    )
                }
            }
        }
    }
}

@Composable
private fun NextStepBanner(
    action: String,
    accentColor: Color,
    containerColor: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(containerColor)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = SmsIcons.ArrowRight,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = stringResource(R.string.todo_next_step, action),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = accentColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun TodoEmptyCard() {
    val accents = LocalSmsAccentColors.current
    AssistantCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accents.successSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = SmsIcons.CheckCircle,
                    contentDescription = null,
                    tint = accents.success,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.todo_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(R.string.todo_empty_message),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CompletedTodayNote(count: Int) {
    val accents = LocalSmsAccentColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = SmsIcons.CheckCircle,
            contentDescription = null,
            tint = accents.success,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = stringResource(R.string.todo_completed_today, count),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SuppressedBanner(count: Int) {
    val accents = LocalSmsAccentColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = accents.mutedSoft,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = SmsIcons.MutedBell,
                contentDescription = null,
                tint = accents.muted,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = stringResource(R.string.recent_suppressed_note, count),
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun EmptyInbox() {
    AssistantCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = SmsIcons.Inbox,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.sms_empty_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.sms_empty_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SmsMessageCard(message: SmsMessage, nowMillis: Long) {
    val accents = LocalSmsAccentColors.current
    val style = levelStyle(message.level)
    val badge = levelBadge(message.level)
    val unknownTime = stringResource(R.string.sms_unknown_time)
    val pending = message.level == SmsLevel.UNKNOWN ||
        message.source == ClassificationSource.PENDING
    val timeText = formatMessageTime(message.timestamp, nowMillis, unknownTime)
    val urgent = message.level == SmsLevel.URGENT
    val containerColor = if (urgent) {
        accents.urgentSoft.copy(alpha = 0.68f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val summary = message.summary.trim()
    val source = sourceLabel(message)
    val bodyColor = if (urgent) {
        style.onContainer.copy(alpha = 0.92f)
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f)
    }

    AssistantCard(
        containerColor = containerColor,
        borderColor = style.accent.copy(alpha = 0.24f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(style.accent),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 13.dp, vertical = 13.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SenderAvatar(
                        sender = message.sender,
                        background = style.container,
                        foreground = style.onContainer,
                        size = 36,
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = message.sender,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (urgent) style.onContainer else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (urgent) {
                                style.onContainer.copy(alpha = 0.7f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    TagBadge(
                        text = badge.text,
                        containerColor = badge.containerColor,
                        contentColor = badge.contentColor,
                    )
                }

                if (!pending) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (message.category.isNotBlank()) {
                            Text(
                                text = message.category,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (urgent) style.onContainer else style.accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = source,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (urgent) {
                                style.onContainer.copy(alpha = 0.72f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                        )
                    }
                }

                if (pending) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(13.dp),
                            color = accents.notice,
                            strokeWidth = 1.8.dp,
                        )
                        Text(
                            text = stringResource(R.string.sms_analyzing),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    if (summary.isNotEmpty() && summary != message.body.trim()) {
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (urgent) style.onContainer else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    if (message.body.isNotBlank()) {
                        SelectionContainer {
                            Text(
                                text = message.body,
                                style = MaterialTheme.typography.bodyMedium,
                                color = bodyColor,
                                textDecoration = if (message.todoCompleted) {
                                    TextDecoration.LineThrough
                                } else {
                                    null
                                },
                            )
                        }
                    }
                    if (message.action.isNotBlank() && message.level.isActionable && !message.todoCompleted) {
                        NextStepBanner(
                            action = message.action,
                            accentColor = style.onContainer,
                            containerColor = style.container,
                        )
                    }
                    if (message.todoCompleted) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = SmsIcons.CheckCircle,
                                contentDescription = null,
                                tint = accents.success,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = stringResource(R.string.todo_done_badge),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = accents.success,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SenderAvatar(
    sender: String,
    background: Color,
    foreground: Color,
    size: Int,
) {
    val numericSender = remember(sender) {
        val trimmed = sender.trim()
        trimmed.isNotEmpty() && trimmed.all { it.isDigit() || it == '+' || it == '-' || it == ' ' }
    }
    val initial = remember(sender) {
        sender.trim().firstOrNull { !it.isWhitespace() }?.uppercaseChar()?.toString() ?: "#"
    }
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        if (numericSender) {
            Icon(
                imageVector = SmsIcons.Chat,
                contentDescription = null,
                tint = foreground,
                modifier = Modifier.size((size * 0.48f).dp),
            )
        } else {
            Text(
                text = initial,
                style = if (size >= 40) {
                    MaterialTheme.typography.titleMedium
                } else {
                    MaterialTheme.typography.titleSmall
                },
                fontWeight = FontWeight.Bold,
                color = foreground,
            )
        }
    }
}

private data class LevelStyle(
    val accent: Color,
    val container: Color,
    val onContainer: Color,
)

@Composable
private fun levelStyle(level: SmsLevel): LevelStyle {
    val accents = LocalSmsAccentColors.current
    return when (level) {
        SmsLevel.URGENT -> LevelStyle(
            accent = accents.urgent,
            container = accents.urgentSoft,
            onContainer = accents.onUrgentSoft,
        )
        SmsLevel.TODO -> LevelStyle(
            accent = accents.todo,
            container = accents.todoSoft,
            onContainer = accents.onTodoSoft,
        )
        SmsLevel.NOTICE -> LevelStyle(
            accent = accents.notice,
            container = accents.noticeSoft,
            onContainer = accents.onNoticeSoft,
        )
        SmsLevel.MARKETING, SmsLevel.SPAM, SmsLevel.UNKNOWN -> LevelStyle(
            accent = accents.muted,
            container = accents.mutedSoft,
            onContainer = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private data class LevelBadge(
    val text: String,
    val containerColor: Color,
    val contentColor: Color,
)

@Composable
private fun levelBadge(level: SmsLevel): LevelBadge {
    val accents = LocalSmsAccentColors.current
    return when (level) {
        SmsLevel.URGENT -> LevelBadge(
            text = stringResource(R.string.level_urgent),
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
        )
        SmsLevel.TODO -> LevelBadge(
            text = stringResource(R.string.level_todo),
            containerColor = accents.todoSoft,
            contentColor = accents.onTodoSoft,
        )
        SmsLevel.NOTICE -> LevelBadge(
            text = stringResource(R.string.level_notice),
            containerColor = accents.noticeSoft,
            contentColor = accents.onNoticeSoft,
        )
        SmsLevel.MARKETING -> LevelBadge(
            text = stringResource(R.string.level_marketing),
            containerColor = accents.mutedSoft,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SmsLevel.SPAM -> LevelBadge(
            text = stringResource(R.string.level_spam),
            containerColor = accents.mutedSoft,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SmsLevel.UNKNOWN -> LevelBadge(
            text = stringResource(R.string.level_unknown),
            containerColor = accents.mutedSoft,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun sourceLabel(message: SmsMessage): String {
    val confidence = message.confidence
        ?.let { value -> (value * 100).roundToInt().coerceIn(0, 100) }
    return when (message.source) {
        ClassificationSource.DEEPSEEK -> if (confidence != null) {
            stringResource(R.string.source_deepseek, confidence)
        } else {
            stringResource(R.string.source_deepseek_plain)
        }
        ClassificationSource.LOCAL_FALLBACK -> if (confidence != null) {
            stringResource(R.string.source_local, confidence)
        } else {
            stringResource(R.string.source_local_plain)
        }
        ClassificationSource.PENDING -> stringResource(R.string.source_pending)
    }
}

@Composable
private fun formatMessageTime(timestamp: Long, nowMillis: Long, unknown: String): String {
    return remember(timestamp, nowMillis, unknown) {
        if (timestamp <= 0L) {
            unknown
        } else {
            val sameDay = startOfLocalDay(timestamp) == startOfLocalDay(nowMillis)
            val pattern = if (sameDay) "HH:mm" else "MM-dd HH:mm"
            SimpleDateFormat(pattern, Locale.getDefault()).format(Date(timestamp))
        }
    }
}

private fun Context.hasReceiveSmsPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.RECEIVE_SMS) ==
        PackageManager.PERMISSION_GRANTED

private fun Context.areAppNotificationsEnabled(): Boolean =
    NotificationManagerCompat.from(this).areNotificationsEnabled()

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Preview(name = "小助首页 · 已授权", showBackground = true, widthDp = 360, heightDp = 860)
@Composable
fun SmsInboxGrantedPreview() {
    DemoAiSmsTheme {
        SmsInboxScreen(
            messages = previewMessages(),
            suppressedToday = 3,
            permissionState = previewGrantedPermissions(),
            deepSeekConfigured = true,
            onRequestSmsPermission = {},
            onRequestNotificationPermission = {},
            onOpenSettings = {},
            onToggleTodo = { _, _ -> },
        )
    }
}

@Preview(name = "仅本地规则兜底", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun SmsInboxLocalFallbackPreview() {
    DemoAiSmsTheme {
        SmsInboxScreen(
            messages = previewFallbackMessages(),
            suppressedToday = 1,
            permissionState = previewGrantedPermissions(),
            deepSeekConfigured = false,
            onRequestSmsPermission = {},
            onRequestNotificationPermission = {},
            onOpenSettings = {},
            onToggleTodo = { _, _ -> },
        )
    }
}

@Preview(name = "等待短信授权", showBackground = true, widthDp = 360, heightDp = 760)
@Composable
fun SmsInboxPermissionPreview() {
    DemoAiSmsTheme {
        SmsInboxScreen(
            messages = emptyList(),
            suppressedToday = 0,
            permissionState = SmsPermissionState(
                smsGranted = false,
                smsShouldShowRationale = false,
                smsRequested = false,
                notificationsEnabled = false,
                canRequestNotificationPermission = true,
                notificationShouldShowRationale = false,
                notificationRequested = false,
            ),
            deepSeekConfigured = true,
            onRequestSmsPermission = {},
            onRequestNotificationPermission = {},
            onOpenSettings = {},
            onToggleTodo = { _, _ -> },
        )
    }
}

@Preview(name = "空收件箱 · 已授权", showBackground = true, widthDp = 360, heightDp = 760)
@Composable
fun SmsInboxEmptyPreview() {
    DemoAiSmsTheme {
        SmsInboxScreen(
            messages = emptyList(),
            suppressedToday = 0,
            permissionState = previewGrantedPermissions(),
            deepSeekConfigured = true,
            onRequestSmsPermission = {},
            onRequestNotificationPermission = {},
            onOpenSettings = {},
            onToggleTodo = { _, _ -> },
        )
    }
}

@Preview(name = "夜间模式 · 已授权", showBackground = true, widthDp = 360, heightDp = 860)
@Composable
fun SmsInboxDarkPreview() {
    DemoAiSmsTheme(darkTheme = true) {
        SmsInboxScreen(
            messages = previewMessages(),
            suppressedToday = 3,
            permissionState = previewGrantedPermissions(),
            deepSeekConfigured = true,
            onRequestSmsPermission = {},
            onRequestNotificationPermission = {},
            onOpenSettings = {},
            onToggleTodo = { _, _ -> },
        )
    }
}

private fun previewGrantedPermissions(): SmsPermissionState = SmsPermissionState(
    smsGranted = true,
    smsShouldShowRationale = false,
    smsRequested = true,
    notificationsEnabled = true,
    canRequestNotificationPermission = true,
    notificationShouldShowRationale = false,
    notificationRequested = true,
)

private fun previewMessages(): List<SmsMessage> {
    val now = System.currentTimeMillis()
    return listOf(
        SmsMessage(
            id = "preview-urgent",
            sender = "95588",
            body = "【工商银行】您的账户存在异常交易，请立即登录官方 App 核实，切勿向他人转账。",
            timestamp = now - 60_000L,
            level = SmsLevel.URGENT,
            category = "账户安全",
            summary = "账户出现异常交易，请立即核实",
            action = "立即核实账户或交易状态",
            confidence = 0.96f,
            source = ClassificationSource.DEEPSEEK,
        ),
        SmsMessage(
            id = "preview-todo-1",
            sender = "菜鸟驿站",
            body = "【菜鸟驿站】您的快递已到 3 号驿站，请于今晚 21:00 前凭取件码取件。",
            timestamp = now - 12 * 60_000L,
            level = SmsLevel.TODO,
            category = "快递取件",
            summary = "快递已到 3 号驿站，今晚 21:00 前取件",
            action = "凭取件码到驿站取件",
            confidence = 0.92f,
            source = ClassificationSource.DEEPSEEK,
        ),
        SmsMessage(
            id = "preview-todo-2",
            sender = "95533",
            body = "【建设银行】您本期信用卡账单已出，应还 1,280.00 元，最后还款日为 1 月 5 日。",
            timestamp = now - 40 * 60_000L,
            level = SmsLevel.TODO,
            category = "账单还款",
            summary = "信用卡账单已出，1 月 5 日前还款",
            action = "按时还款 1,280.00 元",
            confidence = 0.9f,
            source = ClassificationSource.LOCAL_FALLBACK,
        ),
        SmsMessage(
            id = "preview-notice",
            sender = "10086",
            body = "【中国移动】您本月套餐剩余流量 12.5GB，详情请登录官方 App 查询。",
            timestamp = now - 90 * 60_000L,
            level = SmsLevel.NOTICE,
            category = "运营商服务",
            summary = "本月套餐剩余流量 12.5GB",
            confidence = 0.88f,
            source = ClassificationSource.DEEPSEEK,
        ),
    )
}

private fun previewFallbackMessages(): List<SmsMessage> {
    val now = System.currentTimeMillis()
    return listOf(
        SmsMessage(
            id = "preview-fallback-urgent",
            sender = "95588",
            body = "您的账户存在异常交易，请立即核实。",
            timestamp = now - 2 * 60_000L,
            level = SmsLevel.URGENT,
            category = "账户安全",
            summary = "账户出现异常交易，请立即核实",
            action = "立即核实账户或交易状态",
            confidence = 0.6f,
            source = ClassificationSource.LOCAL_FALLBACK,
        ),
        SmsMessage(
            id = "preview-fallback-todo",
            sender = "10010",
            body = "您的快递已到驿站，请及时取件。",
            timestamp = now - 15 * 60_000L,
            level = SmsLevel.TODO,
            category = "快递取件",
            summary = "快递已到驿站，请及时取件",
            action = "按短信说明及时处理",
            confidence = 0.6f,
            source = ClassificationSource.LOCAL_FALLBACK,
        ),
    )
}
