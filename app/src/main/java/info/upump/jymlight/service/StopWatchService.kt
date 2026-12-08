package info.upump.jymlight.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaPlayer
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import dagger.hilt.android.AndroidEntryPoint
import info.upump.jymlight.MainActivityCompose
import info.upump.jymlight.R
import info.upump.jymlight.ui.screens.screenscomponents.screen.StopWatchState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

/**
 * Foreground service секундомера.
 * Логика таймера живёт здесь, а не во ViewModel — поэтому таймер
 * продолжает идти при свёрнутом приложении и выключенном экране.
 * Уведомление показывает текущее время и кнопки паузы/продолжения/остановки.
 */
@AndroidEntryPoint
class StopWatchService : Service() {

    @Inject
    lateinit var holder: StopWatchStateHolder

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var timerJob: Job? = null

    private var timeMile = 0L
    private var lastNotifiedSecond = ""

    // Тренировка, с экрана которой запущен секундомер, — чтобы по тапу
    // на уведомление вернуться именно на неё, а не на главный экран.
    private var workoutId = -1L

    private var wakeLock: PowerManager.WakeLock? = null

    private val watchNotificationIdStack = mutableListOf<Int>()
    private var watchNotificationCounter = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                workoutId = intent.getLongExtra(EXTRA_WORKOUT_ID, -1L)
                // Сначала статус RESUME, потом одно «правильное» уведомление:
                // иначе публикуется пустое (STOP), а следом обновление —
                // HyperOS такое обновление показывает с задержкой ~10 секунд.
                startTimer()
                startAsForeground()
            }
            ACTION_PAUSE -> pauseTimer()
            ACTION_RESUME -> startTimer()
            ACTION_STOP -> stopTimerAndService()
            ACTION_TOGGLE_SOUND ->
                holder.setSoundEveryTime(!holder.isSoundEveryTime.value)
            null -> {
                // Перезапуск системой: если секундомер не идёт — сервис больше не нужен.
                if (holder.status.value == StopWatchState.STOP) {
                    stopSelf()
                } else {
                    startAsForeground()
                }
            }
        }
        return START_STICKY
    }

    private fun startAsForeground() {
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildNotification(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            } else {
                0
            }
        )
    }

    private fun startTimer() {
        if (holder.status.value == StopWatchState.RESUME) return
        holder.setStatus(StopWatchState.RESUME)
        acquireWakeLock()
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            // Время считаем от метки старта, а не суммой тиков: если система
            // задержит корутину (doze, фриз MIUI), таймер не будет отставать.
            val startedAt = System.currentTimeMillis() - timeMile
            var lastMinute = timeMile / 60000
            while (holder.status.value == StopWatchState.RESUME) {
                delay(50L)
                timeMile = System.currentTimeMillis() - startedAt
                val formatted = formatTime(timeMile)
                holder.setTime(formatted)

                val minute = timeMile / 60000
                if (minute > lastMinute) {
                    lastMinute = minute
                    if (holder.isSoundEveryTime.value) playMinuteSound()
                    if (holder.isVibrateWatchEveryMinute.value) notifyWatch(formatted)
                }
            }
        }
        updateNotification()
    }

    private fun pauseTimer() {
        holder.setStatus(StopWatchState.PAUSE)
        timerJob?.cancel()
        releaseWakeLock()
        lastNotifiedSecond = formatTime(timeMile).take(5)
        updateNotification()
    }

    private fun stopTimerAndService() {
        timerJob?.cancel()
        releaseWakeLock()
        cancelWatchNotifications()
        timeMile = 0L
        lastNotifiedSecond = ""
        workoutId = -1L
        holder.reset()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun playMinuteSound() {
        runCatching {
            MediaPlayer.create(this, R.raw.everytimesound)?.apply {
                setOnCompletionListener { it.release() }
                start()
            }
        }
    }

    // Каждую минуту постим новое короткое уведомление со временем таймера —
    // телефон дублирует его на часы (Xiaomi) и они вибрируют.
    // Обновление одного и того же уведомления вибрации на часах не вызывает,
    // поэтому каждую минуту новый id, а прошлое уведомление отменяем.
    private fun notifyWatch(formatted: String) {
        if (!NotificationManagerCompat.from(this).areNotificationsEnabled()) return
        val notificationManager = NotificationManagerCompat.from(this)
        watchNotificationIdStack.lastOrNull()?.let { notificationManager.cancel(it) }
        val id = WATCH_NOTIFICATION_ID_BASE + watchNotificationCounter++
        watchNotificationIdStack.add(id)
        runCatching {
            val notification = NotificationCompat.Builder(this, WATCH_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_btn_play_24)
                .setContentTitle(getString(R.string.app_name))
                .setContentText(formatted.take(5))
                // HIGH + звук: некоторые часы/прошивки (Xiaomi, MIUI) передают
                // на часы только заметные (heads-up/со звуком) уведомления.
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_SOUND)
                .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
                .setTimeoutAfter(50_000)
                .setVibrate(longArrayOf(0, 300, 200, 300))
                .build()
            notificationManager.notify(id, notification)
        }
    }

    private fun cancelWatchNotifications() {
        if (!NotificationManagerCompat.from(this).areNotificationsEnabled()) return
        val notificationManager = NotificationManagerCompat.from(this)
        watchNotificationIdStack.forEach { notificationManager.cancel(it) }
        watchNotificationIdStack.clear()
        watchNotificationCounter = 0
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "jymlight:stopwatch"
        ).apply { acquire(10 * 60 * 60 * 1000L) } // максимум 10 часов
    }

    private fun releaseWakeLock() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    private fun updateNotification() {
        if (!NotificationManagerCompat.from(this).areNotificationsEnabled()) return
        runCatching {
            NotificationManagerCompat.from(this)
                .notify(NOTIFICATION_ID, buildNotification())
        }
    }

    private fun buildNotification(): Notification {
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_btn_play_24)
            .setContentTitle(getString(R.string.app_name))
            .setContentIntent(openAppPendingIntent())
            .setOngoing(true)
            // setSilent(true) не использовать: канал и так тихий, а HyperOS
            // откладывает показ SILENT-уведомлений на ~10 секунд.
            // HyperOS/MIUI не рисует кнопки действий у обычного шаблона
            // уведомления — с DecoratedCustomViewStyle рисует.
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        when (holder.status.value) {
            StopWatchState.RESUME -> {
                // Свой макет: крупный хронометр (тикает самим SystemUI,
                // не замирает при заморозке приложения) и кнопки в одну
                // строку с ним. showWhen=false прячет «N мин назад».
                builder
                    .setShowWhen(false)
                    .setCustomContentView(buildStopwatchView(running = true))
                    .setCustomBigContentView(buildStopwatchView(running = true))
            }
            StopWatchState.PAUSE -> {
                builder
                    .setShowWhen(false)
                    .setCustomContentView(buildStopwatchView(running = false))
                    .setCustomBigContentView(buildStopwatchView(running = false))
            }
            StopWatchState.STOP -> Unit
        }
        return builder.build()
    }

    // Макет уведомления секундомера. В состоянии RESUME показываем
    // Chronometer (его base — в шкале elapsedRealtime, это API виджета,
    // не путать с notification.when), в PAUSE — статичный текст.
    private fun buildStopwatchView(running: Boolean): RemoteViews {
        val views = RemoteViews(packageName, R.layout.notification_stopwatch)
        if (running) {
            views.setViewVisibility(R.id.notification_chronometer, View.VISIBLE)
            views.setViewVisibility(R.id.notification_time_static, View.GONE)
            views.setChronometer(
                R.id.notification_chronometer,
                SystemClock.elapsedRealtime() - timeMile,
                null,
                true
            )
            views.setViewVisibility(R.id.notification_btn_pause, View.VISIBLE)
            views.setViewVisibility(R.id.notification_btn_resume, View.GONE)
            views.setOnClickPendingIntent(
                R.id.notification_btn_pause,
                actionPendingIntent(ACTION_PAUSE, REQ_PAUSE)
            )
        } else {
            views.setViewVisibility(R.id.notification_chronometer, View.GONE)
            views.setViewVisibility(R.id.notification_time_static, View.VISIBLE)
            views.setTextViewText(
                R.id.notification_time_static,
                lastNotifiedSecond.ifEmpty { "00:00" }
            )
            views.setViewVisibility(R.id.notification_btn_pause, View.GONE)
            views.setViewVisibility(R.id.notification_btn_resume, View.VISIBLE)
            views.setOnClickPendingIntent(
                R.id.notification_btn_resume,
                actionPendingIntent(ACTION_RESUME, REQ_RESUME)
            )
        }
        views.setOnClickPendingIntent(
            R.id.notification_btn_stop,
            actionPendingIntent(ACTION_STOP, REQ_STOP)
        )
        return views
    }

    private fun actionPendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, StopWatchService::class.java).setAction(action)
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun openAppPendingIntent(): PendingIntent {
        val intent = Intent(this, MainActivityCompose::class.java)
        if (workoutId > 0) {
            intent.putExtra(EXTRA_WORKOUT_ID, workoutId)
        }
        return PendingIntent.getActivity(
            this,
            REQ_OPEN_APP,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun formatTime(timeMiles: Long): String {
        val localDateTime = LocalDateTime.ofInstant(
            Instant.ofEpochMilli(timeMiles),
            ZoneId.systemDefault()
        )
        val formater = DateTimeFormatter.ofPattern(
            "mm:ss:SSS",
            Locale.getDefault()
        )
        return localDateTime.format(formater)
    }

    override fun onDestroy() {
        timerJob?.cancel()
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "stopwatch_channel_v2"
        const val WATCH_CHANNEL_ID = "stopwatch_watch_channel"
        const val NOTIFICATION_ID = 1001
        private const val WATCH_NOTIFICATION_ID_BASE = 2000

        const val EXTRA_WORKOUT_ID = "info.upump.jymlight.service.extra.WORKOUT_ID"

        const val ACTION_START = "info.upump.jymlight.service.action.START"
        const val ACTION_PAUSE = "info.upump.jymlight.service.action.PAUSE"
        const val ACTION_RESUME = "info.upump.jymlight.service.action.RESUME"
        const val ACTION_STOP = "info.upump.jymlight.service.action.STOP"
        const val ACTION_TOGGLE_SOUND = "info.upump.jymlight.service.action.TOGGLE_SOUND"

        private const val REQ_PAUSE = 1
        private const val REQ_RESUME = 2
        private const val REQ_STOP = 3
        private const val REQ_OPEN_APP = 4

        fun intent(context: Context, action: String): Intent =
            Intent(context, StopWatchService::class.java).setAction(action)
    }
}
