package com.example.cleanswipe.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.IntentSender
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.EaseIn
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.cleanswipe.data.datasource.MediaStoreDataSource
import com.example.cleanswipe.data.preferences.SettingsManager
import com.example.cleanswipe.data.repository.MediaRepository
import com.example.cleanswipe.data.repository.MediaRepositoryImpl
import com.example.cleanswipe.ui.components.FloatingBottomBar
import com.example.cleanswipe.ui.components.MainTab
import com.example.cleanswipe.ui.screens.folder.FolderScreen
import com.example.cleanswipe.ui.screens.folder.FolderViewModel
import com.example.cleanswipe.ui.screens.gallery.GalleryScreen
import com.example.cleanswipe.ui.screens.gallery.GalleryViewModel
import com.example.cleanswipe.ui.screens.permission.PermissionScreen
import com.example.cleanswipe.ui.screens.review.SwipeReviewScreen
import com.example.cleanswipe.ui.screens.review.SwipeReviewViewModel
import com.example.cleanswipe.ui.screens.settings.SettingsScreen
import com.example.cleanswipe.ui.screens.trash.TrashBinScreen
import com.example.cleanswipe.ui.screens.trash.TrashBinViewModel
import com.example.cleanswipe.util.MediaAccessState
import com.example.cleanswipe.util.MediaPermissionHelper
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

enum class Screen {
    PERMISSION,
    MAIN,
    SWIPE_REVIEW,
    SETTINGS
}

@Composable
fun CleanSwipeApp() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val settingsManager = remember { SettingsManager.getInstance(context) }
    val repository: MediaRepository = remember {
        val dataSource = MediaStoreDataSource(context.applicationContext)
        MediaRepositoryImpl(dataSource)
    }

    val galleryViewModel: GalleryViewModel = viewModel(
        factory = GalleryViewModel.provideFactory(repository)
    )
    val folderViewModel: FolderViewModel = viewModel(
        factory = FolderViewModel.provideFactory(repository)
    )
    val reviewViewModel: SwipeReviewViewModel = viewModel(
        factory = SwipeReviewViewModel.provideFactory(repository)
    )
    val trashViewModel: TrashBinViewModel = viewModel(
        factory = TrashBinViewModel.provideFactory(repository)
    )

    val settings by settingsManager.settings.collectAsStateWithLifecycle()
    val trashState by trashViewModel.uiState.collectAsStateWithLifecycle()
    val folderState by folderViewModel.uiState.collectAsStateWithLifecycle()

    var accessState by remember { mutableStateOf(MediaPermissionHelper.getAccessState(context)) }
    var currentScreen by remember {
        mutableStateOf(
            if (accessState == MediaAccessState.DENIED) Screen.PERMISSION else Screen.MAIN
        )
    }

    val pagerState = rememberPagerState(
        initialPage = MainTab.GALLERY.ordinal,
        pageCount = { MainTab.entries.size }
    )

    fun refreshAllTabs(showLoading: Boolean = false) {
        galleryViewModel.refresh(showLoading = showLoading)
        folderViewModel.loadFolders(showLoading = showLoading)
        trashViewModel.loadTrashedMedia(showLoading = showLoading)
    }

    // Muat data awal hanya setelah izin media tersedia (FULL atau PARTIAL)
    LaunchedEffect(accessState) {
        if (accessState != MediaAccessState.DENIED) {
            galleryViewModel.ensureLoaded()
            folderViewModel.ensureLoaded()
            trashViewModel.ensureLoaded()
        }
    }

    // Refresh data saat pengguna berpindah tab (abaikan emisi awal halaman 0 untuk mencegah query ganda)
    var isInitialPagerEmission by remember { mutableStateOf(true) }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                if (isInitialPagerEmission) {
                    isInitialPagerEmission = false
                    return@collect
                }
                if (accessState == MediaAccessState.DENIED) return@collect
                when (MainTab.entries.getOrNull(page)) {
                    MainTab.GALLERY -> galleryViewModel.refresh()
                    MainTab.FOLDERS -> folderViewModel.loadFolders(showLoading = false)
                    MainTab.TRASH -> trashViewModel.loadTrashedMedia(showLoading = false)
                    null -> Unit
                }
            }
    }

    var pendingAction by remember { mutableStateOf<PendingMediaAction?>(null) }
    var wasPaused by remember { mutableStateOf(false) }

    val currentAccessState by rememberUpdatedState(accessState)
    val currentScreenState by rememberUpdatedState(currentScreen)
    val currentPendingAction by rememberUpdatedState(pendingAction)

    // Evaluasi ulang izin dan segarkan media setiap kali aplikasi kembali ke foreground
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> wasPaused = true
                Lifecycle.Event.ON_RESUME -> {
                    val latestAccess = MediaPermissionHelper.getAccessState(context)
                    val previousAccess = currentAccessState
                    accessState = latestAccess

                    if (latestAccess == MediaAccessState.DENIED) {
                        currentScreen = Screen.PERMISSION
                    } else if (previousAccess == MediaAccessState.DENIED) {
                        currentScreen = Screen.MAIN
                        refreshAllTabs(showLoading = true)
                    } else if (wasPaused && currentPendingAction == null && currentScreenState == Screen.MAIN) {
                        refreshAllTabs(showLoading = false)
                    }
                    wasPaused = false
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val requestMoreMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        val updatedState = MediaPermissionHelper.getAccessState(context)
        accessState = updatedState
        if (updatedState != MediaAccessState.DENIED) {
            currentScreen = Screen.MAIN
            refreshAllTabs(showLoading = true)
        }
    }

    fun showMessage(message: String) {
        coroutineScope.launch {
            snackbarHostState.showSnackbar(message)
        }
    }

    fun createRequestForAction(type: MediaActionType, uris: List<Uri>): Result<IntentSenderRequest> {
        return when (type) {
            MediaActionType.TRASH -> reviewViewModel.createTrashRequest(uris)
            MediaActionType.RESTORE -> trashViewModel.createRestoreRequest(uris)
            MediaActionType.PERMANENT_DELETE -> trashViewModel.createEmptyTrashRequest(uris)
        }
    }

    fun successMessageFor(type: MediaActionType, count: Int): String {
        return when (type) {
            MediaActionType.TRASH -> "$count media berhasil dipindahkan ke Sampah"
            MediaActionType.RESTORE -> "$count media berhasil dipulihkan ke Galeri"
            MediaActionType.PERMANENT_DELETE -> "$count media dihapus permanen"
        }
    }

    lateinit var launchChunk: (PendingMediaAction) -> Unit

    val intentSenderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val action = pendingAction ?: return@rememberLauncherForActivityResult

        if (result.resultCode == Activity.RESULT_OK) {
            if (action.type == MediaActionType.TRASH) {
                reviewViewModel.onTrashExecutionSucceeded(action.activeChunk)
            }
            val nextAction = action.advanceWithSuccess()
            if (nextAction != null) {
                pendingAction = nextAction
                launchChunk(nextAction)
            } else {
                val totalDone = action.totalSucceeded + action.activeChunk.size
                pendingAction = null
                refreshAllTabs()
                showMessage(successMessageFor(action.type, totalDone))
                action.onAllFinished?.invoke()
            }
        } else {
            val doneBeforeCancel = action.totalSucceeded
            pendingAction = null
            if (action.type == MediaActionType.TRASH) {
                reviewViewModel.onTrashExecutionCanceled(
                    canceledUris = action.activeChunk,
                    revertInstantSwipe = action.isInstantReviewSwipe
                )
            }
            if (doneBeforeCancel > 0) {
                refreshAllTabs()
                showMessage("$doneBeforeCancel media berhasil diproses, sisa operasi dibatalkan")
            } else {
                showMessage("Operasi dibatalkan atau tidak disetujui")
            }
        }
    }

    launchChunk = { action ->
        if (action.type == MediaActionType.TRASH) {
            reviewViewModel.setBatchExecuting(true)
        }
        val requestResult = createRequestForAction(action.type, action.activeChunk)
        requestResult.fold(
            onSuccess = { request ->
                try {
                    intentSenderLauncher.launch(request)
                } catch (e: Exception) {
                    val isLaunchError = e is IntentSender.SendIntentException ||
                        e is ActivityNotFoundException ||
                        e is IllegalStateException
                    if (!isLaunchError) throw e

                    val doneBeforeError = action.totalSucceeded
                    pendingAction = null
                    if (action.type == MediaActionType.TRASH) {
                        reviewViewModel.onTrashExecutionCanceled(
                            canceledUris = action.activeChunk,
                            revertInstantSwipe = action.isInstantReviewSwipe
                        )
                    }
                    if (doneBeforeError > 0) refreshAllTabs()
                    showMessage("Gagal membuka dialog konfirmasi sistem")
                }
            },
            onFailure = { err ->
                val doneBeforeError = action.totalSucceeded
                pendingAction = null
                if (action.type == MediaActionType.TRASH) {
                    reviewViewModel.onTrashExecutionCanceled(
                        canceledUris = action.activeChunk,
                        revertInstantSwipe = action.isInstantReviewSwipe
                    )
                }
                if (doneBeforeError > 0) refreshAllTabs()
                showMessage(err.message ?: "Gagal menyiapkan permintaan media")
            }
        )
    }

    fun startMediaAction(
        type: MediaActionType,
        uris: List<Uri>,
        isInstantReviewSwipe: Boolean = false,
        onAllFinished: (() -> Unit)? = null
    ) {
        if (pendingAction != null) return
        val newAction = PendingMediaAction.create(
            type = type,
            uris = uris,
            isInstantReviewSwipe = isInstantReviewSwipe,
            onAllFinished = onAllFinished
        ) ?: return
        pendingAction = newAction
        launchChunk(newAction)
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        AnimatedContent(
            targetState = currentScreen,
            transitionSpec = {
                when {
                    initialState == Screen.MAIN && targetState == Screen.SETTINGS -> {
                        (slideInHorizontally(
                            initialOffsetX = { fullWidth -> fullWidth },
                            animationSpec = tween(durationMillis = 300, easing = EaseIn)
                        ) + fadeIn(animationSpec = tween(durationMillis = 300, easing = EaseIn)))
                            .togetherWith(
                                slideOutHorizontally(
                                    targetOffsetX = { fullWidth -> -fullWidth / 3 },
                                    animationSpec = tween(durationMillis = 300, easing = EaseIn)
                                ) + fadeOut(animationSpec = tween(durationMillis = 200))
                            )
                    }

                    initialState == Screen.SETTINGS && targetState == Screen.MAIN -> {
                        (slideInHorizontally(
                            initialOffsetX = { fullWidth -> -fullWidth / 3 },
                            animationSpec = tween(durationMillis = 300, easing = EaseOut)
                        ) + fadeIn(animationSpec = tween(durationMillis = 300, easing = EaseOut)))
                            .togetherWith(
                                slideOutHorizontally(
                                    targetOffsetX = { fullWidth -> fullWidth },
                                    animationSpec = tween(durationMillis = 300, easing = EaseOut)
                                ) + fadeOut(animationSpec = tween(durationMillis = 250))
                            )
                    }

                    targetState == Screen.SWIPE_REVIEW -> {
                        (slideInVertically(
                            initialOffsetY = { fullHeight -> fullHeight },
                            animationSpec = tween(durationMillis = 320, easing = EaseOut)
                        ) + fadeIn(animationSpec = tween(durationMillis = 260, easing = EaseOut)))
                            .togetherWith(
                                scaleOut(
                                    targetScale = 0.92f,
                                    animationSpec = tween(durationMillis = 320, easing = EaseOut)
                                ) + fadeOut(animationSpec = tween(durationMillis = 200))
                            )
                    }

                    initialState == Screen.SWIPE_REVIEW && targetState == Screen.MAIN -> {
                        (scaleIn(
                            initialScale = 0.92f,
                            animationSpec = tween(durationMillis = 300, easing = EaseOut)
                        ) + fadeIn(animationSpec = tween(durationMillis = 300, easing = EaseOut)))
                            .togetherWith(
                                slideOutVertically(
                                    targetOffsetY = { fullHeight -> fullHeight },
                                    animationSpec = tween(durationMillis = 300, easing = EaseOut)
                                ) + fadeOut(animationSpec = tween(durationMillis = 250))
                            )
                    }

                    targetState == Screen.MAIN -> {
                        fadeIn(animationSpec = tween(200)) togetherWith fadeOut(animationSpec = tween(150))
                    }

                    else -> {
                        (fadeIn(animationSpec = tween(200)) + scaleIn(initialScale = 0.98f, animationSpec = tween(200)))
                            .togetherWith(fadeOut(animationSpec = tween(150)))
                    }
                }
            },
            label = "ScreenTransition",
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) { screen ->
            when (screen) {
                Screen.PERMISSION -> {
                    PermissionScreen(
                        onPermissionGranted = { grantedState ->
                            accessState = grantedState
                            currentScreen = Screen.MAIN
                            refreshAllTabs(showLoading = true)
                        }
                    )
                }

                Screen.MAIN -> {
                    val density = LocalDensity.current
                    var bottomBarHeight by remember { mutableStateOf(88.dp) }
                    val bottomBarContentPadding = bottomBarHeight + 12.dp

                    Box(modifier = Modifier.fillMaxSize()) {
                        HorizontalPager(
                            state = pagerState,
                            beyondViewportPageCount = 1,
                            userScrollEnabled = folderState.selectedAlbum == null,
                            modifier = Modifier.fillMaxSize()
                        ) { page ->
                            when (MainTab.entries[page]) {
                                MainTab.GALLERY -> {
                                    GalleryScreen(
                                        viewModel = galleryViewModel,
                                        isPartialAccess = accessState == MediaAccessState.PARTIAL,
                                        bottomBarPadding = bottomBarContentPadding,
                                        onRequestMoreMedia = {
                                            requestMoreMediaLauncher.launch(MediaPermissionHelper.requiredPermissions())
                                        },
                                        onStartSwipeReview = { initialIndex ->
                                            val currentList = galleryViewModel.uiState.value.allMedia
                                            if (currentList.isNotEmpty()) {
                                                reviewViewModel.initialize(currentList, initialIndex)
                                                currentScreen = Screen.SWIPE_REVIEW
                                            } else {
                                                Toast.makeText(context, "Tidak ada media untuk disortir", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        onNavigateToSettings = {
                                            currentScreen = Screen.SETTINGS
                                        }
                                    )
                                }

                                MainTab.FOLDERS -> {
                                    FolderScreen(
                                        viewModel = folderViewModel,
                                        bottomBarPadding = bottomBarContentPadding,
                                        onStartSwipeReview = { mediaList, initialIndex ->
                                            if (mediaList.isNotEmpty()) {
                                                reviewViewModel.initialize(mediaList, initialIndex)
                                                currentScreen = Screen.SWIPE_REVIEW
                                            } else {
                                                Toast.makeText(context, "Tidak ada media untuk disortir", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    )
                                }

                                MainTab.TRASH -> {
                                    TrashBinScreen(
                                        viewModel = trashViewModel,
                                        reminderDays = settings.retentionDays,
                                        bottomBarPadding = bottomBarHeight,
                                        onNavigateBack = {
                                            coroutineScope.launch {
                                                pagerState.animateScrollToPage(MainTab.GALLERY.ordinal)
                                            }
                                        },
                                        onRestoreMedia = { uris ->
                                            startMediaAction(MediaActionType.RESTORE, uris)
                                        },
                                        onPermanentDeleteMedia = { uris ->
                                            startMediaAction(MediaActionType.PERMANENT_DELETE, uris)
                                        },
                                        onOpenRetentionSettings = {
                                            currentScreen = Screen.SETTINGS
                                        }
                                    )
                                }
                            }
                        }

                        val currentTab = MainTab.entries.getOrElse(pagerState.currentPage) { MainTab.GALLERY }
                        FloatingBottomBar(
                            currentTab = currentTab,
                            onTabSelected = { tab ->
                                if (tab == MainTab.FOLDERS && pagerState.currentPage == MainTab.FOLDERS.ordinal) {
                                    folderViewModel.selectAlbum(null)
                                }
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(tab.ordinal)
                                }
                            },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .onGloballyPositioned { coordinates ->
                                    val measured = with(density) { coordinates.size.height.toDp() }
                                    if (measured > 0.dp && measured != bottomBarHeight) {
                                        bottomBarHeight = measured
                                    }
                                },
                            trashedCount = trashState.trashedMedia.size
                        )
                    }
                }

                Screen.SWIPE_REVIEW -> {
                    SwipeReviewScreen(
                        viewModel = reviewViewModel,
                        onNavigateBack = {
                            currentScreen = Screen.MAIN
                        },
                        onExecuteTrash = { uris, isInstantSwipe, onSuccess ->
                            startMediaAction(
                                type = MediaActionType.TRASH,
                                uris = uris,
                                isInstantReviewSwipe = isInstantSwipe,
                                onAllFinished = onSuccess
                            )
                        }
                    )
                }

                Screen.SETTINGS -> {
                    SettingsScreen(
                        settingsManager = settingsManager,
                        onNavigateBack = {
                            currentScreen = Screen.MAIN
                        }
                    )
                }
            }
        }
    }
}
