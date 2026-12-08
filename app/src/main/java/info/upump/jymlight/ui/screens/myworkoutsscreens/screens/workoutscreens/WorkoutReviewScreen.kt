package info.upump.jymlight.ui.screens.myworkoutsscreens.screens.workoutscreens


import android.Manifest
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.ModalBottomSheetLayout
import androidx.compose.material.ModalBottomSheetValue
import androidx.compose.material.rememberModalBottomSheetState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import info.upump.jymlight.R
import info.upump.jymlight.models.entity.Exercise
import info.upump.jymlight.models.entity.ExerciseDescription
import info.upump.jymlight.models.entity.Sets
import info.upump.jymlight.models.entity.TypeMuscle
import info.upump.jymlight.ui.screens.mainscreen.AppBarAction
import info.upump.jymlight.ui.screens.navigation.botomnavigation.NavigationItem
import info.upump.jymlight.ui.screens.screenscomponents.BottomSheet
import info.upump.jymlight.ui.screens.screenscomponents.itemcard.ListWorkoutForReview
import info.upump.jymlight.ui.screens.screenscomponents.screen.SnackBar
import info.upump.jymlight.ui.screens.screenscomponents.screen.SoundTimer
import info.upump.jymlight.ui.screens.screenscomponents.screen.StopWatch
import info.upump.jymlight.ui.screens.screenscomponents.screen.StopWatchState
import info.upump.jymlight.ui.screens.viewmodel.workout.SoundTimerVM
import info.upump.jymlight.ui.screens.viewmodel.workout.StopWatchVM
import info.upump.jymlight.ui.screens.viewmodel.workout.WorkoutDetailVM
import info.upump.jymlight.ui.theme.MyOutlineTextTitleLabel20Text
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterialApi::class, ExperimentalMaterial3Api::class, ExperimentalPermissionsApi::class)
@Composable
fun WorkoutReview(
    id: Long,
    navHostController: NavHostController,
    paddingValues: PaddingValues,
    appBarTitle: MutableState<String>,
    appBarActions: MutableState<List<AppBarAction>>
) {
    val bottomState = rememberModalBottomSheetState(ModalBottomSheetValue.Hidden)
    val context = LocalContext.current
    val workoutVM: WorkoutDetailVM = hiltViewModel()
    val stopwatchVM: StopWatchVM = hiltViewModel()
    val soundTimerVM: SoundTimerVM = hiltViewModel()

    val title = remember {
        mutableStateOf(workoutVM.title)
    }

    val exercise by remember {
        mutableStateOf(workoutVM.subItems)
    }

    val status by remember {
        mutableStateOf(stopwatchVM.status)
    }

    val time by remember {
        mutableStateOf(stopwatchVM.formatedTime)
    }

    val startSoundMiles = remember {
        mutableStateOf(
            soundTimerVM.startSoundMiles
        )
    }

    val finishSoundMiles = remember {
        mutableStateOf(
            soundTimerVM.finishSoundMiles
        )
    }

    val soundTime = remember {
        mutableStateOf(soundTimerVM.formatedTime)
    }


    val statusSound = remember {
        mutableStateOf(soundTimerVM.status)
    }

    val stateSoundEveryTime = remember {
        mutableStateOf(stopwatchVM.isSoundEveryTime)
    }

    val stateVibrateWatchEveryMinute = remember {
        mutableStateOf(stopwatchVM.isVibrateWatchEveryMinute)
    }

    val startAction: () -> Unit = {
        // kimi по запросу закоментить Log.d("sound", "start")
        soundTimerVM.start(context)
    }

    val editAction: () -> Unit = {
        // kimi по запросу закоментить Log.d("sound", "edit")
        navHostController.navigate(NavigationItem.EditSoundTimerWorkoutItem.route)
    }

    val stopAction: () -> Unit = {
        // kimi по запросу закоментить Log.d("sound", "edit")
       soundTimerVM.stop()
    }

    appBarTitle.value = title.value.collectAsState().value

    val coroutine = rememberCoroutineScope()
    val snackBarHostState = remember { SnackbarHostState() }

    LaunchedEffect(key1 = true) {
        val commentAction =
            AppBarAction(icon = R.drawable.ic_info_black_24dp) { bottomState.show() }
        workoutVM.getBy(id)
        val list = mutableListOf<AppBarAction>()
        list.add(commentAction)
        appBarActions.value = list
        stopwatchVM.init(context)
        soundTimerVM.init(context)
    }

    val view = LocalView.current
    DisposableEffect(Unit){
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = false
        }
    }

    val notificationPermissionState = rememberPermissionState(Manifest.permission.POST_NOTIFICATIONS)
    LaunchedEffect(key1 = true) {
        if (!notificationPermissionState.status.isGranted) {
            notificationPermissionState.launchPermissionRequest()
        }
    }

    ModalBottomSheetLayout(
        sheetState = bottomState,
        sheetShape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        sheetContent = {
            BottomSheet(text = workoutVM.comment.collectAsState().value)
        }
    ) {
        Scaffold(
            modifier = Modifier.padding(top = paddingValues.calculateTopPadding()),
            snackbarHost = {
                SnackbarHost(
                    snackBarHostState
                ) {
                    SnackBar(
                        text = stringResource(id = R.string.snack_exit_workout),
                        icon = R.drawable.ic_exit,
                        action = {
                            appBarActions.value = listOf()
                            navHostController.popBackStack()
                        },
                        data = it
                    )
                }
            }

        ) { it ->
            Column(
                modifier = Modifier
                    .padding(
                        top = it.calculateTopPadding(),
                        bottom = it.calculateBottomPadding()
                    )
                    .fillMaxHeight()
            ) {

                ListWorkoutForReview(
                    exercise.collectAsState().value,
                    Modifier.weight(4f)
                )

                SoundTimer(
                    status = statusSound.value.collectAsState().value,
                    soundTime = soundTime.value.collectAsState().value,
                    start = startSoundMiles.value.collectAsState().value,
                    finish = finishSoundMiles.value.collectAsState().value,
                    startAction = startAction,
                    stopAction = stopAction,
                    editAction = editAction
                )

                StopWatch(
                    time =time.collectAsState().value,
                    stopwatchState = status.collectAsState().value,
                    stateSoundEveryTime = stateSoundEveryTime.value.collectAsState().value,
                    checkSoundEveryTime = stopwatchVM::setSoundEveryTime,
                    stateVibrateWatchEveryMinute = stateVibrateWatchEveryMinute.value.collectAsState().value,
                    checkVibrateWatchEveryMinute = {
                        stopwatchVM.setVibrateWatchEveryMinute()
                        // Без разрешения на уведомления телефона минутные
                        // уведомления не уйдут и на часы — запрашиваем сразу.
                        if (stopwatchVM.isVibrateWatchEveryMinute.value &&
                            !notificationPermissionState.status.isGranted
                        ) {
                            notificationPermissionState.launchPermissionRequest()
                        }
                    },
                    start = { stopwatchVM.start(id) },
                    stop = stopwatchVM::stop,
                    pause = stopwatchVM::pause,
                    resume = stopwatchVM::resume
                )

                if (stopwatchVM.showVibrateWatchHint.collectAsState().value) {
                    AlertDialog(
                        onDismissRequest = { stopwatchVM.onVibrateWatchHintShown() },
                        confirmButton = {
                            TextButton(onClick = { stopwatchVM.onVibrateWatchHintShown() }) {
                                Text(text = stringResource(id = R.string.action_ok))
                            }
                        },
                        title = {
                            Text(text = stringResource(id = R.string.vibrate_watch_hint_title))
                        },
                        text = {
                            Text(text = stringResource(id = R.string.vibrate_watch_hint_text))
                        }
                    )
                }
            }
        }
    }

    BackHandler {
        coroutine.launch {
            if (status.value != (StopWatchState.STOP))
                snackBarHostState.showSnackbar("") else {
                appBarActions.value = listOf()
                navHostController.popBackStack()
            }
        }
    }
}

@OptIn(ExperimentalMaterialApi::class, ExperimentalMaterial3Api::class)
@Preview(showBackground = true, showSystemUi = true)
@Composable
fun WorkoutReviewPreview() {
    val m: MutableState<String> =
        MutableStateFlow<String>(" ").asStateFlow().collectAsState() as MutableState<String>
    val bottomState = rememberModalBottomSheetState(ModalBottomSheetValue.Hidden)
    val snackBarHostState = remember { SnackbarHostState() }

    val list = listOf(
        Exercise().apply {
            id = 1
            title = "First"
            typeMuscle = TypeMuscle.ABS
            isDefaultType = true
            isTemplate = true
            setsList = mutableListOf(
                Sets(), Sets(), Sets(), Sets(), Sets(), Sets()
            )
            descriptionId = 1
            exerciseDescription = ExerciseDescription().apply {
                img = "nach1"
                defaultImg = "nach1"
                title = "Новое упраж"
                id = descriptionId
            }
        },
        Exercise().apply {
            id = 2
            title = "Second"
            typeMuscle = TypeMuscle.BACK
            isDefaultType = true
            isTemplate = true
            setsList = mutableListOf(
                Sets(), Sets(), Sets()
            )
            descriptionId = 2
            exerciseDescription = ExerciseDescription().apply {
                img = "nach1"
                defaultImg = "nach1"
                title = "Новое упраж"
                id = descriptionId
            }
        },
        Exercise().apply {
            id = 3
            title = "Thead"
            typeMuscle = TypeMuscle.CALVES
            isDefaultType = true
            isTemplate = true
            setsList = mutableListOf(
                Sets(),
                Sets(),
                Sets(),
                Sets(),
                Sets(),
                Sets(),
                Sets(),
                Sets(),
                Sets(),
                Sets(),
                Sets(),
                Sets(),
                Sets(),
                Sets(),
                Sets(),
                Sets(),
                Sets(),
                Sets()
            )
            descriptionId = 3
            exerciseDescription = ExerciseDescription().apply {
                img = "nach1"
                defaultImg = "nach1"
                title = "Новое упраж"
                id = descriptionId
            }
        }
    )

    val workout = WorkoutDetailVM.vmOnlyForPreview.item.collectAsState()
    val coroutine = rememberCoroutineScope()
    ModalBottomSheetLayout(
        sheetState = bottomState,
        sheetShape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        sheetContent = {
            BottomSheet(text = workout.value.comment)
        }
    ) {
        Scaffold(
            modifier = Modifier.padding(top = 0.dp),
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.smallTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    title = {
                        Text(
                            text = "упражнение",
                            style =
                            MyOutlineTextTitleLabel20Text,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    actions = {
                        IconButton(onClick = {
                            coroutine.launch() {
                                bottomState.show()
                            }
                        }) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_info_black_24dp),
                                contentDescription = "Localized description"
                            )
                        }
                    }
                )
            }

        ) { it ->
            Column(
                modifier = Modifier
                    .padding(top = it.calculateTopPadding())
            ) {
                ListWorkoutForReview(list, modifier = Modifier.weight(3f))
                Divider(
                    thickness = 1.dp, modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp)
                )
            }
        }
    }
}

