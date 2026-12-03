package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.LevelId
import com.example.ui.AgeCameraVerificationScreen
import com.example.ui.AppScreen
import com.example.ui.BackroomsViewModel
import com.example.ui.EndingsArchiveScreen
import com.example.ui.GameScreen
import com.example.ui.LevelArchiveScreen
import com.example.ui.MenuScreen
import com.example.ui.RobloxAuthScreen
import com.example.ui.SecurityLockoutScreen
import com.example.ui.SocialHubScreen
import com.example.ui.theme.BackroomsTheme

class MainActivity : ComponentActivity() {

    private val viewModel: BackroomsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        setContent {
            BackroomsTheme {
                val screen by viewModel.currentScreen.collectAsStateWithLifecycle()
                val progress by viewModel.progress.collectAsStateWithLifecycle()
                val hud by viewModel.hudSnapshot.collectAsStateWithLifecycle()
                val activeEnding by viewModel.activeEnding.collectAsStateWithLifecycle()
                val endingDistKm by viewModel.endingDistanceKm.collectAsStateWithLifecycle()
                val securityNotice by viewModel.securityNotice.collectAsStateWithLifecycle()
                val authError by viewModel.authError.collectAsStateWithLifecycle()
                val cloudUser by viewModel.cloudUser.collectAsStateWithLifecycle()
                val cloudNotice by viewModel.cloudNotice.collectAsStateWithLifecycle()
                val cloudLoading by viewModel.cloudLoading.collectAsStateWithLifecycle()
                val chatPermStatus by viewModel.chatPermissionStatus.collectAsStateWithLifecycle()
                val chatMessagesState by viewModel.chatMessagesState.collectAsStateWithLifecycle()
                val roomsState by viewModel.roomsState.collectAsStateWithLifecycle()
                val activeRoomId by viewModel.activeRoomId.collectAsStateWithLifecycle()
                val roomPlayersState by viewModel.roomPlayersState.collectAsStateWithLifecycle()
                val creatorRequestsState by viewModel.creatorRequestsState.collectAsStateWithLifecycle()
                val voiceActive by viewModel.voiceActive.collectAsStateWithLifecycle()
                val voiceMicLevel by viewModel.voiceMicLevel.collectAsStateWithLifecycle()

                key(cloudUser?.uid ?: "local", progress.activeAccount?.accountKey ?: "no_account") {
                    when (screen) {
                        AppScreen.AUTH -> RobloxAuthScreen(
                            savedAccounts = progress.savedAccounts,
                            authError = authError,
                            onClearError = { viewModel.clearAuthError() },
                            onCreateAccount = { user, pass, y, m, d, gender ->
                                viewModel.registerRobloxAccount(user, pass, y, m, d, gender)
                            },
                            onLoginAccount = { user, pass ->
                                viewModel.loginRobloxAccount(user, pass)
                            },
                            onGuestLogin = { viewModel.loginAsGuest() }
                        )

                        AppScreen.AGE_VERIFY -> {
                            val activeAccount = progress.activeAccount
                            if (activeAccount == null) {
                                RobloxAuthScreen(
                                    savedAccounts = progress.savedAccounts,
                                    authError = authError,
                                    onClearError = { viewModel.clearAuthError() },
                                    onCreateAccount = { user, pass, y, m, d, gender ->
                                        viewModel.registerRobloxAccount(user, pass, y, m, d, gender)
                                    },
                                    onLoginAccount = { user, pass ->
                                        viewModel.loginRobloxAccount(user, pass)
                                    },
                                    onGuestLogin = { viewModel.loginAsGuest() }
                                )
                            } else {
                                AgeCameraVerificationScreen(
                                    account = activeAccount,
                                    onCameraVerified = { viewModel.completeCameraAgeVerification() },
                                    onSkipVerification = { viewModel.playWithoutAgeVerification() },
                                    onSwitchAccount = { viewModel.switchRobloxAccount() }
                                )
                            }
                        }

                        AppScreen.MENU -> MenuScreen(
                            progress = progress,
                            securityNotice = securityNotice,
                            onDismissNotice = { viewModel.dismissSecurityNotice() },
                            onEnterBackrooms = { viewModel.startLevel(LevelId.LEVEL_0, fromLevelList = false) },
                            onEnterBonusRoom = { viewModel.startLevel(LevelId.LEVEL_BONUS_ROOM, fromLevelList = false) },
                            onOpenLevels = { viewModel.openLevelArchive() },
                            onOpenSocial = { viewModel.openSocialHub() },
                            onOpenCameraVerify = { viewModel.openAgeVerificationScreen() },
                            onSwitchAccount = { viewModel.switchRobloxAccount() },
                            onOpenSecurity = { viewModel.openSecurityLockout() },
                            onToggleMute = { viewModel.toggleMute() },
                            onToggleVhs = { viewModel.toggleVhsFilter() },
                            onToggleHighGraphics = { enabled -> viewModel.setHighGraphics(enabled) },
                            onSensitivityChange = { viewModel.setLookSensitivity(it) }
                        )

                        AppScreen.SOCIAL_HUB -> {
                            val activeAccount = progress.activeAccount
                            if (activeAccount == null) {
                                viewModel.switchRobloxAccount()
                            } else {
                                SocialHubScreen(
                                    account = activeAccount,
                                    isCloudSignedIn = cloudUser != null,
                                    isCreator = viewModel.isCreatorSignedIn(),
                                    cloudNotice = cloudNotice,
                                    cloudLoading = cloudLoading,
                                    chatPermissionStatus = chatPermStatus,
                                    chatMessagesState = chatMessagesState,
                                    roomsState = roomsState,
                                    activeRoomId = activeRoomId,
                                    roomPlayersState = roomPlayersState,
                                    creatorRequestsState = creatorRequestsState,
                                    voiceActive = voiceActive,
                                    voiceMicLevel = voiceMicLevel,
                                    onGoogleConnect = { activity -> viewModel.connectGoogleCloud(activity) },
                                    onOpenCameraVerify = { viewModel.openAgeVerificationScreen() },
                                    onRequestKidsChatPermission = { viewModel.requestKidsChatPermission() },
                                    onSendChatMessage = { msg -> viewModel.sendChatMessage(msg) },
                                    onCreateRoom = { roomName -> viewModel.createMultiplayerRoom(roomName) },
                                    onJoinRoom = { roomId -> viewModel.joinMultiplayerRoom(roomId) },
                                    onLeaveRoom = { viewModel.leaveMultiplayerRoom() },
                                    onLaunchMultiplayerGame = { level -> viewModel.startLevel(level, fromLevelList = false) },
                                    onToggleVoice = { enabled -> viewModel.toggleVoiceChat(enabled) },
                                    onDecideCreatorRequest = { targetUid, approve ->
                                        viewModel.decideCreatorChatRequest(targetUid, approve)
                                    },
                                    onBack = { viewModel.returnToMenu() }
                                )
                            }
                        }

                        AppScreen.LEVEL_ARCHIVE -> LevelArchiveScreen(
                            progress = progress,
                            onSelectLevel = { level -> viewModel.startLevel(level, fromLevelList = true) },
                            onOpenEndings = { viewModel.openEndingsArchive() },
                            onBack = { viewModel.returnToMenu() }
                        )

                        AppScreen.ENDINGS_ARCHIVE -> EndingsArchiveScreen(
                            progress = progress,
                            onBack = { viewModel.openLevelArchive() }
                        )

                        AppScreen.SECURITY_LOCKOUT -> SecurityLockoutScreen(
                            record = progress.securityRecord,
                            onSubmitAppeal = { acceptedRules -> viewModel.submitBanAppeal(acceptedRules) },
                            onSubmitFalsePositiveReview = { note -> viewModel.submitFalsePositiveReview(note) },
                            onReturnToMenu = { viewModel.returnToMenu() }
                        )

                        AppScreen.PLAYING, AppScreen.PAUSED, AppScreen.ENDING -> GameScreen(
                            bridge = viewModel.bridge,
                            hud = hud,
                            progress = progress,
                            isPaused = screen == AppScreen.PAUSED,
                            activeEnding = activeEnding,
                            endingDistanceKm = endingDistKm,
                            isCloudSignedIn = cloudUser != null,
                            chatMessagesState = chatMessagesState,
                            voiceActive = voiceActive,
                            onToggleVoice = { enabled -> viewModel.toggleVoiceChat(enabled) },
                            onSendChatMessage = { msg -> viewModel.sendChatMessage(msg) },
                            onPause = { viewModel.pauseGame() },
                            onResume = { viewModel.resumeGame() },
                            onRetry = { viewModel.retryCurrentLevel() },
                            onReturnToMenu = { viewModel.returnToMenu() },
                            onToggleMute = { viewModel.toggleMute() },
                            onToggleVhs = { viewModel.toggleVhsFilter() },
                            onSensitivityChange = { viewModel.setLookSensitivity(it) }
                        )
                    }
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        viewModel.onActivityPaused()
    }

    override fun onResume() {
        super.onResume()
        viewModel.onActivityResumed()
    }
}
