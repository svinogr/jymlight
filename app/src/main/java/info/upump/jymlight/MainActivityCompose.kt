package info.upump.jymlight

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import dagger.hilt.android.AndroidEntryPoint
import info.upump.jymlight.service.StopWatchService
import info.upump.jymlight.ui.screens.mainscreen.MainScreen
import info.upump.jymlight.ui.theme.JymTheme
import kotlinx.coroutines.flow.MutableStateFlow

@AndroidEntryPoint
class MainActivityCompose : ComponentActivity() {

    // id тренировки из уведомления секундомера: MainScreen по нему
    // навигирует на экран обзора тренировки и сбрасывает значение.
    private val workoutIdFromNotification = MutableStateFlow(-1L)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        installSplashScreen().apply {
            setOnExitAnimationListener { provider ->
                provider.view.animate()
                    .alpha(0f)
                    .setDuration(SPLASH_FADE_DURATION_MS)
                    .setInterpolator(android.view.animation.DecelerateInterpolator())
                    .withEndAction { provider.remove() }
                    .start()
            }
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        workoutIdFromNotification.value = extractWorkoutId(intent)

        /*    enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
                navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
            )*/
        setContent {
            JymTheme {
                // A surface container using the 'background' color from the theme
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainScreen(workoutIdFromNotification)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        // Приложение уже открыто — тап по уведомлению приходит сюда.
        val workoutId = extractWorkoutId(intent)
        if (workoutId > 0) {
            workoutIdFromNotification.value = workoutId
        }
    }

    private fun extractWorkoutId(intent: Intent?): Long =
        intent?.getLongExtra(StopWatchService.EXTRA_WORKOUT_ID, -1L) ?: -1L

    private companion object {
        const val SPLASH_FADE_DURATION_MS = 400L
    }
}