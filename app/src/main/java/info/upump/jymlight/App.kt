package info.upump.jymlight

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.HiltAndroidApp
import info.upump.jymlight.service.StopWatchService

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

@HiltAndroidApp
class App : Application() {

    override fun onCreate() {
        super.onCreate()
        createStopWatchNotificationChannel()
        createStopWatchWatchNotificationChannel()
    }

    // IMPORTANCE_LOW убран: MIUI складывает такие уведомления в «неважные»
    // и прячет кнопки действий. Новый канал — DEFAULT, но без звука/вибрации.
    // Важность существующего канала изменить нельзя, поэтому новый id,
    // а старый канал удаляем.
    private fun createStopWatchNotificationChannel() {
        val notificationManager = getSystemService(NotificationManager::class.java)
        notificationManager.deleteNotificationChannel(OLD_STOPWATCH_CHANNEL_ID)
        val channel = NotificationChannel(
            StopWatchService.CHANNEL_ID,
            getString(R.string.stopwatch_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            setSound(null, null)
            enableVibration(false)
        }
        notificationManager.createNotificationChannel(channel)
    }

    // Канал для минутных уведомлений на часы: должен быть с вибрацией,
    // иначе Xiaomi часы не завибрируют при дублировании уведомления.
    private fun createStopWatchWatchNotificationChannel() {
        val channel = NotificationChannel(
            StopWatchService.WATCH_CHANNEL_ID,
            getString(R.string.stopwatch_watch_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        )
        channel.enableVibration(true)
        channel.vibrationPattern = longArrayOf(0, 300, 200, 300)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private companion object {
        const val OLD_STOPWATCH_CHANNEL_ID = "stopwatch_channel"
    }
}
