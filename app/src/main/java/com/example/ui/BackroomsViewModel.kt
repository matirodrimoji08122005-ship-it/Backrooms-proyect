package com.example.ui

import android.app.Activity
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.BackroomsAudioEngine
import com.example.audio.VoiceChatEngine
import com.example.data.AgeField
import com.example.data.AgePolicy
import com.example.data.AgeTier
import com.example.data.BackroomsCloudRepository
import com.example.data.BackroomsPreferencesRepository
import com.example.data.ChatPermissionStatus
import com.example.data.CloudUiState
import com.example.data.EndingType
import com.example.data.FsChatMessage
import com.example.data.FsChatPermissionRequest
import com.example.data.FsMultiplayerPlayer
import com.example.data.FsMultiplayerRoom
import com.example.data.GameProgress
import com.example.data.HudSnapshot
import com.example.data.LevelId
import com.example.data.LocalPlayerAccount
import com.example.data.PlayerGender
import com.example.engine.GameEngineBridge
import com.example.engine.RemoteAvatarPose
import com.example.security.AntiCheatEngine
import com.example.security.BanTier
import com.example.security.HackViolationType
import com.example.security.RuntimeIntegrityScanner
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

enum class AppScreen {
    AUTH,
    AGE_VERIFY,
    MENU,
    SOCIAL_HUB,
    LEVEL_ARCHIVE,
    ENDINGS_ARCHIVE,
    PLAYING,
    PAUSED,
    ENDING,
    SECURITY_LOCKOUT
}

@OptIn(ExperimentalCoroutinesApi::class)
class BackroomsViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = BackroomsPreferencesRepository(application.applicationContext)
    private val cloudRepo = BackroomsCloudRepository(application.applicationContext)
    val audioEngine = BackroomsAudioEngine()
    val voiceEngine = VoiceChatEngine(application.applicationContext)
    val bridge = GameEngineBridge()

    val progress: StateFlow<GameProgress> = prefsRepo.progressFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = GameProgress()
    )

    private val _cloudUser = MutableStateFlow<FirebaseUser?>(Firebase.auth.currentUser)
    val cloudUser: StateFlow<FirebaseUser?> = _cloudUser.asStateFlow()

    private val authStateListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        _cloudUser.value = firebaseAuth.currentUser
    }

    private val _currentScreen = MutableStateFlow(AppScreen.AUTH)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _hudSnapshot = MutableStateFlow(HudSnapshot())
    val hudSnapshot: StateFlow<HudSnapshot> = _hudSnapshot.asStateFlow()

    private val _activeEnding = MutableStateFlow<EndingType?>(null)
    val activeEnding: StateFlow<EndingType?> = _activeEnding.asStateFlow()

    private val _endingDistanceKm = MutableStateFlow(0f)
    val endingDistanceKm: StateFlow<Float> = _endingDistanceKm.asStateFlow()

    private val _lastPlayedLevel = MutableStateFlow(LevelId.LEVEL_0)
    val lastPlayedLevel: StateFlow<LevelId> = _lastPlayedLevel.asStateFlow()

    private val _securityNotice = MutableStateFlow<String?>(null)
    val securityNotice: StateFlow<String?> = _securityNotice.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _cloudNotice = MutableStateFlow<String?>(null)
    val cloudNotice: StateFlow<String?> = _cloudNotice.asStateFlow()

    private val _cloudLoading = MutableStateFlow(false)
    val cloudLoading: StateFlow<Boolean> = _cloudLoading.asStateFlow()

    private val _activeRoomId = MutableStateFlow<String?>(null)
    val activeRoomId: StateFlow<String?> = _activeRoomId.asStateFlow()

    private val _chatPermissionStatus = MutableStateFlow(ChatPermissionStatus.NONE)
    val chatPermissionStatus: StateFlow<ChatPermissionStatus> = _chatPermissionStatus.asStateFlow()

    val voiceActive: StateFlow<Boolean> = voiceEngine.isTransmitting
    val voiceMicLevel: StateFlow<Float> = voiceEngine.micLevel

    private val _localChatMessages = MutableStateFlow<List<FsChatMessage>>(
        listOf(
            FsChatMessage(
                id = "local_welcome",
                senderId = "system",
                senderName = "M.E.G. Local",
                ageField = AgeField.FIELD_16_PLUS.name,
                text = "¡Modo local Roblox activo! Puedes chatear y jugar multijugador con tu cuenta local sin Google.",
                createdAt = null
            )
        )
    )

    private val _localRooms = MutableStateFlow<List<FsMultiplayerRoom>>(
        listOf(
            FsMultiplayerRoom(
                id = "local_room_1",
                hostUid = "local_host",
                roomName = "Sala Local de Exploración",
                ageField = AgeField.FIELD_16_PLUS.name,
                levelId = LevelId.LEVEL_0.name,
                createdAt = null,
                updatedAt = null
            )
        )
    )

    private val _localRoomPlayers = MutableStateFlow<List<FsMultiplayerPlayer>>(emptyList())

    val chatMessagesState: StateFlow<CloudUiState<List<FsChatMessage>>> =
        combine(cloudUser, progress, chatPermissionStatus) { user, prog, permStatus ->
            Triple(user, prog.activeAccount, permStatus)
        }.flatMapLatest { (user, account, permStatus) ->
            if (user == null) {
                if (account == null) flowOf(CloudUiState.Success(emptyList()))
                else _localChatMessages.map { CloudUiState.Success(it.filter { m -> m.ageField == account.ageField.name }) }
            } else {
                val creator = cloudRepo.isCreatorSignedIn()
                if (account == null) {
                    flowOf(CloudUiState.Success(emptyList()))
                } else if (!creator && (!account.ageVerifiedWithCamera ||
                        (account.ageField == AgeField.FIELD_KIDS_5_12 && permStatus != ChatPermissionStatus.APPROVED))
                ) {
                    flowOf(CloudUiState.Success(emptyList()))
                } else {
                    wrapCloudFlow { cloudRepo.observeChatMessages(account.ageField) }
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CloudUiState.Loading)

    val roomsState: StateFlow<CloudUiState<List<FsMultiplayerRoom>>> =
        combine(cloudUser, progress) { user, prog -> user to prog.activeAccount }
            .flatMapLatest { (user, account) ->
                if (user == null) {
                    if (account == null || account.ageField == AgeField.FIELD_KIDS_5_12) {
                        flowOf(CloudUiState.Success(emptyList()))
                    } else {
                        _localRooms.map { CloudUiState.Success(it.filter { r -> r.ageField == account.ageField.name }) }
                    }
                } else {
                    if (account == null || account.ageField == AgeField.FIELD_KIDS_5_12 ||
                        (!account.ageVerifiedWithCamera && !cloudRepo.isCreatorSignedIn())
                    ) {
                        flowOf(CloudUiState.Success(emptyList()))
                    } else {
                        wrapCloudFlow { cloudRepo.observeMultiplayerRooms(account.ageField) }
                    }
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CloudUiState.Loading)

    val roomPlayersState: StateFlow<CloudUiState<List<FsMultiplayerPlayer>>> =
        combine(cloudUser, activeRoomId) { user, roomId -> user to roomId }
            .flatMapLatest { (user, roomId) ->
                if (user == null) {
                    if (roomId.isNullOrBlank()) flowOf(CloudUiState.Success(emptyList()))
                    else _localRoomPlayers.map { CloudUiState.Success(it) }
                } else {
                    if (roomId.isNullOrBlank()) {
                        flowOf(CloudUiState.Success(emptyList()))
                    } else {
                        wrapCloudFlow { cloudRepo.observeRoomPlayers(roomId) }
                    }
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CloudUiState.Loading)

    val creatorRequestsState: StateFlow<CloudUiState<List<FsChatPermissionRequest>>> =
        cloudUser.flatMapLatest { user ->
            if (user == null || !cloudRepo.isCreatorSignedIn()) {
                flowOf<CloudUiState<List<FsChatPermissionRequest>>>(CloudUiState.Success(emptyList()))
            } else {
                wrapCloudFlow { cloudRepo.observeCreatorChatRequests() }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CloudUiState.Loading)

    @Volatile
    private var lastViolationReportMs = 0L

    @Volatile
    private var initialRouteHandled = false

    init {
        Firebase.auth.addAuthStateListener(authStateListener)

        viewModelScope.launch {
            cloudRepo.attemptSilentGoogleSignIn()
        }

        // Sync active account profile & Kids creator-approval state from Firestore
        viewModelScope.launch {
            combine(cloudUser, progress) { user, prog -> user to prog.activeAccount }
                .flatMapLatest { (user, account) ->
                    if (user == null || account == null) {
                        flowOf(null)
                    } else {
                        cloudRepo.observeMyAccount(user.uid).catch { e ->
                            val fsErr = generateSequence(e) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (fsErr == null && e is CancellationException) throw e
                            emit(null)
                        }
                    }
                }.collect { fsAcc ->
                    val localAcc = progress.value.activeAccount ?: return@collect
                    if (fsAcc != null && fsAcc.chatApprovedByCreator != localAcc.chatApprovedByCreator) {
                        prefsRepo.upsertAndSelectAccount(
                            localAcc.copy(
                                chatApprovedByCreator = fsAcc.chatApprovedByCreator,
                                firebaseUid = fsAcc.userId
                            )
                        )
                    }
                }
        }

        viewModelScope.launch {
            cloudUser.flatMapLatest { user ->
                if (user == null) flowOf(null)
                else {
                    cloudRepo.observeMyChatPermission(user.uid).catch { e ->
                        val fsErr = generateSequence(e) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsErr == null && e is CancellationException) throw e
                        emit(null)
                    }
                }
            }.collect { req ->
                val status = if (req == null) ChatPermissionStatus.NONE else ChatPermissionStatus.safeFrom(req.status)
                _chatPermissionStatus.value = status
                val localAcc = progress.value.activeAccount
                if (localAcc != null && status == ChatPermissionStatus.APPROVED && !localAcc.chatApprovedByCreator) {
                    prefsRepo.upsertAndSelectAccount(localAcc.copy(chatApprovedByCreator = true))
                }
            }
        }

        // Sync remote multiplayer players into 3D Renderer bridge
        viewModelScope.launch {
            roomPlayersState.collect { st ->
                val myUid = _cloudUser.value?.uid
                if (st is CloudUiState.Success) {
                    bridge.remotePlayers = st.data
                        .filter { it.userId != myUid }
                        .map { p ->
                            RemoteAvatarPose(
                                userId = p.userId,
                                username = p.username,
                                gender = PlayerGender.safeFrom(p.gender),
                                levelId = runCatching { LevelId.valueOf(p.levelId) }.getOrDefault(LevelId.LEVEL_0),
                                x = p.x.toFloat(),
                                z = p.z.toFloat(),
                                yawDeg = p.yawDeg.toFloat(),
                                voiceSpeaking = p.voiceSpeaking
                            )
                        }
                } else {
                    bridge.remotePlayers = emptyList()
                }
            }
        }

        // Periodically broadcast own 3D pose & voice level when inside an active Multiplayer room
        viewModelScope.launch {
            while (isActive) {
                delay(220L)
                val roomId = _activeRoomId.value
                val account = progress.value.activeAccount
                val user = _cloudUser.value
                if (roomId != null && account != null && user != null &&
                    account.canAccessVoiceAndMultiplayer &&
                    (_currentScreen.value == AppScreen.PLAYING || _currentScreen.value == AppScreen.SOCIAL_HUB)
                ) {
                    val snap = _hudSnapshot.value
                    cloudRepo.upsertPlayerPose(
                        roomId = roomId,
                        account = account,
                        levelId = snap.levelId,
                        x = snap.playerX,
                        z = snap.playerZ,
                        yawDeg = snap.playerYawDeg,
                        voiceSpeaking = voiceEngine.isSpeaking.value,
                        voiceMicLevel = voiceEngine.micLevel.value
                    )
                }
            }
        }

        viewModelScope.launch {
            progress.collect { p ->
                audioEngine.setMuted(p.audioMuted)
                bridge.lookSensitivity = p.lookSensitivity

                val acc = p.activeAccount
                if (acc != null) {
                    bridge.ageTier = acc.ageTier
                    bridge.highGraphics = p.highGraphicsOverride ?: acc.ageTier.highGraphics
                }

                if (!initialRouteHandled) {
                    initialRouteHandled = true
                    _currentScreen.value = when {
                        acc == null -> AppScreen.AUTH
                        !acc.ageVerifiedWithCamera && !acc.playedWithoutVerification -> AppScreen.AGE_VERIFY
                        else -> AppScreen.MENU
                    }
                }

                val now = System.currentTimeMillis()
                val sec = p.securityRecord
                if (sec.banTier == BanTier.UNBAN_HACK_1_MONTH && sec.signature.isNotEmpty()) {
                    if (sec.isCurrentlyBanned(now)) {
                        forceLockout(sec.reason)
                    }
                } else if (sec.isCurrentlyBanned(now)) {
                    if (_currentScreen.value == AppScreen.PLAYING || _currentScreen.value == AppScreen.PAUSED) {
                        forceLockout(sec.reason)
                    }
                }
            }
        }

        // Strict continuous integrity monitor
        viewModelScope.launch {
            while (isActive) {
                runRuntimeIntegrityAudit()
                delay(2500L)
            }
        }

        bridge.onSnapshot = { snap -> _hudSnapshot.value = snap }
        bridge.onLevelEntered = { level ->
            _lastPlayedLevel.value = level
            viewModelScope.launch { prefsRepo.recordLevelDiscovered(level) }
        }
        bridge.onEndingTriggered = { ending, distKm ->
            _activeEnding.value = ending
            _endingDistanceKm.value = distKm
            _currentScreen.value = AppScreen.ENDING
            bridge.isPaused = true
            viewModelScope.launch {
                prefsRepo.recordEnding(ending)
                if (distKm > 0f) prefsRepo.recordExclamationDistance(distKm)
            }
        }
        bridge.onSecurityViolation = { type, detail -> reportViolation(type, detail) }
        bridge.onPlayMoaiBoom = { audioEngine.playMoaiBoom() }
        bridge.onPlayDoorPortal = { audioEngine.playDoorPortal() }
        bridge.onPlayGlitchTeleport = { audioEngine.playGlitchTeleport() }
        bridge.onPlayObstacleCrash = { audioEngine.playObstacleCrash() }
        bridge.onPlayPartypooperChime = { audioEngine.playPartypooperChime() }
        bridge.onPlayJumpscare = { audioEngine.playJumpscare() }
        bridge.onAudioFrameState = { levelId, danger, moving, sprinting ->
            audioEngine.updateState(levelId, danger, moving, sprinting)
        }
    }

    private fun <T> wrapCloudFlow(block: () -> Flow<T>): Flow<CloudUiState<T>> {
        return block()
            .map<T, CloudUiState<T>> { CloudUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                emit(CloudUiState.Error(root.message ?: "Error de conexión con Firestore"))
            }
    }

    fun clearAuthError() {
        _authError.value = null
    }

    fun registerRobloxAccount(
        username: String,
        password: String,
        birthYear: Int,
        birthMonth: Int,
        birthDay: Int,
        gender: PlayerGender
    ) {
        val cleanUser = username.trim()
        if (cleanUser.length !in 3..24) {
            _authError.value = "El nombre de usuario debe tener entre 3 y 24 caracteres."
            return
        }
        if (password.length < 4) {
            _authError.value = "La contraseña debe tener al menos 4 caracteres."
            return
        }
        if (!AgePolicy.isValidBirthDate(birthYear, birthMonth, birthDay)) {
            _authError.value = "Fecha de nacimiento inválida."
            return
        }
        val age = AgePolicy.computeAge(birthYear, birthMonth, birthDay)
        if (age < AgePolicy.MIN_AGE_ALLOWED) {
            _authError.value = "Edad mínima permitida: 5 años."
            return
        }
        val duplicate = progress.value.savedAccounts.firstOrNull {
            it.username.equals(cleanUser, ignoreCase = true)
        }
        if (duplicate != null) {
            _authError.value = "Ese nombre de usuario ya existe. Inicia sesión o usa otro."
            return
        }

        val tier = AgePolicy.tierForAge(age)
        val field = AgePolicy.fieldForTier(tier)
        val account = LocalPlayerAccount(
            accountKey = UUID.randomUUID().toString(),
            username = cleanUser,
            passwordHash = AgePolicy.hashPassword(cleanUser, password),
            gender = gender,
            birthYear = birthYear,
            birthMonth = birthMonth,
            birthDay = birthDay,
            age = age,
            ageTier = tier,
            ageField = field,
            ageVerifiedWithCamera = false,
            playedWithoutVerification = false,
            chatApprovedByCreator = false,
            firebaseUid = _cloudUser.value?.uid.orEmpty()
        )
        viewModelScope.launch {
            prefsRepo.upsertAndSelectAccount(account)
            if (_cloudUser.value != null) {
                cloudRepo.syncAccountProfile(account)
            }
            _authError.value = null
            _currentScreen.value = AppScreen.AGE_VERIFY
        }
    }

    fun loginRobloxAccount(username: String, password: String) {
        val cleanUser = username.trim()
        val match = progress.value.savedAccounts.firstOrNull {
            it.username.equals(cleanUser, ignoreCase = true)
        }
        if (match == null) {
            _authError.value = "Cuenta no encontrada. Cambia a 'CREAR CUENTA' para registrarte."
            return
        }
        val hash = AgePolicy.hashPassword(cleanUser, password)
        if (match.passwordHash != hash) {
            _authError.value = "Contraseña incorrecta."
            return
        }
        viewModelScope.launch {
            prefsRepo.upsertAndSelectAccount(match)
            if (_cloudUser.value != null) {
                cloudRepo.syncAccountProfile(match)
            }
            _authError.value = null
            _currentScreen.value = if (match.ageVerifiedWithCamera || match.playedWithoutVerification) {
                AppScreen.MENU
            } else {
                AppScreen.AGE_VERIFY
            }
        }
    }

    fun loginAsGuest() {
        val guestNum = (1000..9999).random()
        val guestUser = "Invitado_$guestNum"
        val account = LocalPlayerAccount(
            accountKey = UUID.randomUUID().toString(),
            username = guestUser,
            passwordHash = AgePolicy.hashPassword(guestUser, "guest"),
            gender = PlayerGender.HOMBRE,
            birthYear = 2005,
            birthMonth = 1,
            birthDay = 1,
            age = 21,
            ageTier = AgeTier.FULL_UNREDACTED,
            ageField = AgeField.FIELD_16_PLUS,
            ageVerifiedWithCamera = true,
            playedWithoutVerification = true,
            chatApprovedByCreator = true,
            firebaseUid = ""
        )
        viewModelScope.launch {
            prefsRepo.upsertAndSelectAccount(account)
            _authError.value = null
            _currentScreen.value = AppScreen.MENU
        }
    }

    fun completeCameraAgeVerification() {
        val current = progress.value.activeAccount ?: return
        val updated = current.copy(ageVerifiedWithCamera = true, playedWithoutVerification = false)
        viewModelScope.launch {
            prefsRepo.upsertAndSelectAccount(updated)
            if (_cloudUser.value != null) {
                cloudRepo.syncAccountProfile(updated)
            }
            _currentScreen.value = AppScreen.MENU
        }
    }

    fun playWithoutAgeVerification() {
        val current = progress.value.activeAccount ?: return
        val updated = current.copy(ageVerifiedWithCamera = false, playedWithoutVerification = true)
        viewModelScope.launch {
            prefsRepo.upsertAndSelectAccount(updated)
            if (_cloudUser.value != null) {
                cloudRepo.syncAccountProfile(updated)
            }
            _currentScreen.value = AppScreen.MENU
        }
    }

    fun openAgeVerificationScreen() {
        _currentScreen.value = AppScreen.AGE_VERIFY
    }

    fun switchRobloxAccount() {
        viewModelScope.launch {
            withContext(NonCancellable) {
                voiceEngine.stopCapture()
                _activeRoomId.value?.let { roomId -> cloudRepo.leaveRoom(roomId) }
                _activeRoomId.value = null
                bridge.remotePlayers = emptyList()
                prefsRepo.clearActiveAccount()
            }
            _currentScreen.value = AppScreen.AUTH
        }
    }

    fun signOutCloudSession() {
        viewModelScope.launch {
            withContext(NonCancellable) {
                voiceEngine.stopCapture()
                _activeRoomId.value?.let { roomId -> cloudRepo.leaveRoom(roomId) }
                _activeRoomId.value = null
                bridge.remotePlayers = emptyList()
                cloudRepo.signOutCloud()
            }
        }
    }

    fun connectGoogleCloud(activity: Activity) {
        viewModelScope.launch {
            _cloudLoading.value = true
            _cloudNotice.value = null
            val res = cloudRepo.interactiveGoogleSignIn(activity)
            res.onSuccess { user ->
                _cloudUser.value = user
                val acc = progress.value.activeAccount
                if (acc != null) {
                    val syncedAcc = acc.copy(firebaseUid = user.uid)
                    prefsRepo.upsertAndSelectAccount(syncedAcc)
                    cloudRepo.syncAccountProfile(syncedAcc).onFailure { err ->
                        _cloudNotice.value = err.message
                    }
                }
            }.onFailure { err ->
                _cloudNotice.value = err.message ?: "No se pudo conectar la cuenta de Google."
            }
            _cloudLoading.value = false
        }
    }

    fun openSocialHub() {
        if (!runRuntimeIntegrityAudit() || progress.value.securityRecord.isCurrentlyBanned(System.currentTimeMillis())) {
            _currentScreen.value = AppScreen.SECURITY_LOCKOUT
            return
        }
        _cloudNotice.value = null
        _currentScreen.value = AppScreen.SOCIAL_HUB
    }

    fun requestKidsChatPermission() {
        val acc = progress.value.activeAccount ?: return
        viewModelScope.launch {
            cloudRepo.requestKidsChatPermission(acc).onSuccess {
                _cloudNotice.value = "Solicitud enviada al Creador (${AgePolicy.CREATOR_EMAIL})."
            }.onFailure { err ->
                _cloudNotice.value = err.message
            }
        }
    }

    fun decideCreatorChatRequest(targetUid: String, approve: Boolean) {
        viewModelScope.launch {
            cloudRepo.decideKidsChatPermission(targetUid, approve).onFailure { err ->
                _cloudNotice.value = err.message
            }
        }
    }

    fun sendChatMessage(text: String) {
        val acc = progress.value.activeAccount ?: return
        if (_cloudUser.value == null) {
            val list = _localChatMessages.value.toMutableList()
            list.add(
                FsChatMessage(
                    id = UUID.randomUUID().toString(),
                    senderId = acc.accountKey,
                    senderName = acc.username,
                    ageField = acc.ageField.name,
                    text = text,
                    createdAt = null
                )
            )
            _localChatMessages.value = list
        } else {
            viewModelScope.launch {
                cloudRepo.sendChatMessage(acc, text).onFailure { err ->
                    _cloudNotice.value = err.message
                }
            }
        }
    }

    fun createMultiplayerRoom(roomName: String) {
        val acc = progress.value.activeAccount ?: return
        if (_cloudUser.value == null) {
            val newRoom = FsMultiplayerRoom(
                id = UUID.randomUUID().toString(),
                hostUid = acc.accountKey,
                roomName = roomName,
                ageField = acc.ageField.name,
                levelId = _lastPlayedLevel.value.name,
                createdAt = null,
                updatedAt = null
            )
            val list = _localRooms.value.toMutableList()
            list.add(newRoom)
            _localRooms.value = list
            _activeRoomId.value = newRoom.id
            _localRoomPlayers.value = listOf(
                FsMultiplayerPlayer(
                    userId = acc.accountKey,
                    username = acc.username,
                    gender = acc.gender.name,
                    ageField = acc.ageField.name,
                    levelId = _lastPlayedLevel.value.name,
                    x = 0.0,
                    z = 10.5,
                    yawDeg = 0.0,
                    voiceSpeaking = false,
                    voiceMicLevel = 0.0,
                    updatedAt = null
                )
            )
        } else {
            viewModelScope.launch {
                _cloudLoading.value = true
                cloudRepo.createMultiplayerRoom(acc, roomName, _lastPlayedLevel.value)
                    .onSuccess { roomId ->
                        _activeRoomId.value = roomId
                        cloudRepo.upsertPlayerPose(
                            roomId = roomId,
                            account = acc,
                            levelId = LevelId.LEVEL_0,
                            x = 0f,
                            z = 10.5f,
                            yawDeg = 0f,
                            voiceSpeaking = false,
                            voiceMicLevel = 0f
                        )
                    }
                    .onFailure { err -> _cloudNotice.value = err.message }
                _cloudLoading.value = false
            }
        }
    }

    fun joinMultiplayerRoom(roomId: String) {
        val acc = progress.value.activeAccount ?: return
        _activeRoomId.value = roomId
        if (_cloudUser.value == null) {
            val list = _localRoomPlayers.value.toMutableList()
            if (list.none { it.userId == acc.accountKey }) {
                list.add(
                    FsMultiplayerPlayer(
                        userId = acc.accountKey,
                        username = acc.username,
                        gender = acc.gender.name,
                        ageField = acc.ageField.name,
                        levelId = _lastPlayedLevel.value.name,
                        x = 0.0,
                        z = 10.5,
                        yawDeg = 0.0,
                        voiceSpeaking = voiceEngine.isSpeaking.value,
                        voiceMicLevel = voiceEngine.micLevel.value.toDouble(),
                        updatedAt = null
                    )
                )
                _localRoomPlayers.value = list
            }
        } else {
            viewModelScope.launch {
                cloudRepo.upsertPlayerPose(
                    roomId = roomId,
                    account = acc,
                    levelId = _lastPlayedLevel.value,
                    x = 0f,
                    z = 10.5f,
                    yawDeg = 0f,
                    voiceSpeaking = voiceEngine.isSpeaking.value,
                    voiceMicLevel = voiceEngine.micLevel.value
                ).onFailure { err -> _cloudNotice.value = err.message }
            }
        }
    }

    fun leaveMultiplayerRoom() {
        val roomId = _activeRoomId.value ?: return
        voiceEngine.stopCapture()
        _activeRoomId.value = null
        bridge.remotePlayers = emptyList()
        viewModelScope.launch {
            cloudRepo.leaveRoom(roomId)
        }
    }

    fun toggleVoiceChat(enable: Boolean) {
        val acc = progress.value.activeAccount ?: return
        if (!acc.canAccessVoiceAndMultiplayer) {
            _cloudNotice.value = "El chat de voz requiere 12+ años y verificación con cámara."
            return
        }
        if (enable) {
            if (!voiceEngine.startCapture()) {
                _cloudNotice.value = "Permiso de micrófono requerido para Chat de Voz."
            }
        } else {
            voiceEngine.stopCapture()
        }
    }

    fun setHighGraphics(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setHighGraphicsOverride(enabled)
        }
    }

    fun isCreatorSignedIn(): Boolean = cloudRepo.isCreatorSignedIn()

    fun runRuntimeIntegrityAudit(): Boolean {
        val hit = RuntimeIntegrityScanner.scanEnvironment()
        if (hit != null) {
            reportViolation(hit.first, hit.second)
            return false
        }
        val now = System.currentTimeMillis()
        val sec = progress.value.securityRecord
        val verified = AntiCheatEngine.verifyRecordIntegrity(sec, now)
        if (verified.banTier != sec.banTier) {
            viewModelScope.launch {
                prefsRepo.saveSecurityRecord(verified)
            }
            forceLockout(verified.reason)
            return false
        }
        return !verified.isCurrentlyBanned(now)
    }

    @Synchronized
    fun reportViolation(type: HackViolationType, detail: String) {
        val now = System.currentTimeMillis()
        if (type != HackViolationType.UNBAN_HACK &&
            type != HackViolationType.DATA_TAMPERING &&
            now - lastViolationReportMs < 3500L
        ) {
            return
        }
        lastViolationReportMs = now
        val currentSec = progress.value.securityRecord
        val updated = AntiCheatEngine.applyViolation(currentSec, type, detail, now)
        viewModelScope.launch {
            prefsRepo.saveSecurityRecord(updated)
        }
        forceLockout(updated.reason)
    }

    private fun forceLockout(reason: String) {
        bridge.isPaused = true
        bridge.moveX = 0f
        bridge.moveY = 0f
        audioEngine.pause()
        _securityNotice.value = reason
        if (_currentScreen.value != AppScreen.MENU) {
            _currentScreen.value = AppScreen.SECURITY_LOCKOUT
        }
    }

    fun startLevel(levelId: LevelId, fromLevelList: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!runRuntimeIntegrityAudit()) {
            _currentScreen.value = AppScreen.SECURITY_LOCKOUT
            return
        }
        val sec = progress.value.securityRecord
        if (sec.isCurrentlyBanned(now)) {
            _securityNotice.value = sec.reason
            _currentScreen.value = AppScreen.SECURITY_LOCKOUT
            return
        }
        val acc = progress.value.activeAccount
        if (fromLevelList && acc != null && !acc.canAccessLevelList) {
            _securityNotice.value = "En Backrooms [REDACTED] (5–11 años) no tienes permiso para Lista de Niveles. Inicia en Nivel 0."
            _currentScreen.value = AppScreen.MENU
            return
        }
        if (fromLevelList && !sec.canEnterViaLevelList(now)) {
            _securityNotice.value = "Entradas por Lista de Niveles PROHIBIDAS debido a sanción previa por hacks."
            _currentScreen.value = AppScreen.LEVEL_ARCHIVE
            return
        }

        if (acc != null) {
            bridge.ageTier = acc.ageTier
            bridge.highGraphics = progress.value.highGraphicsOverride ?: acc.ageTier.highGraphics
        }
        _securityNotice.value = null
        _activeEnding.value = null
        _lastPlayedLevel.value = levelId
        bridge.isPaused = false
        bridge.moveX = 0f
        bridge.moveY = 0f
        bridge.requestLoadLevel(levelId)
        _currentScreen.value = AppScreen.PLAYING
        audioEngine.start()
        audioEngine.resume()
    }

    fun openLevelArchive() {
        if (!runRuntimeIntegrityAudit() || progress.value.securityRecord.isCurrentlyBanned(System.currentTimeMillis())) {
            _currentScreen.value = AppScreen.SECURITY_LOCKOUT
            return
        }
        val acc = progress.value.activeAccount
        if (acc != null && !acc.canAccessLevelList) {
            _securityNotice.value = "Lista de Niveles bloqueada en Backrooms [REDACTED] (5–11 años). ¡Explora entrando por Start Game!"
            return
        }
        _currentScreen.value = AppScreen.LEVEL_ARCHIVE
    }

    fun openEndingsArchive() {
        if (progress.value.securityRecord.isCurrentlyBanned(System.currentTimeMillis())) {
            _currentScreen.value = AppScreen.SECURITY_LOCKOUT
            return
        }
        _currentScreen.value = AppScreen.ENDINGS_ARCHIVE
    }

    fun openSecurityLockout() {
        _currentScreen.value = AppScreen.SECURITY_LOCKOUT
    }

    fun submitBanAppeal(acceptedFairPlayRules: Boolean, unbanHackAttempt: Boolean = false) {
        val now = System.currentTimeMillis()
        val currentSec = progress.value.securityRecord
        val next = AntiCheatEngine.submitAppeal(
            current = currentSec,
            acceptedFairPlayRules = acceptedFairPlayRules,
            hasUnbanBypassAttempt = unbanHackAttempt,
            nowMs = now
        )
        viewModelScope.launch { prefsRepo.saveSecurityRecord(next) }
        if (!next.isCurrentlyBanned(now)) {
            _securityNotice.value = "Apelación aceptada. Las entradas por Lista de Niveles permanecen prohibidas por historial de hacks."
            _currentScreen.value = AppScreen.MENU
        } else {
            _securityNotice.value = next.reason
        }
    }

    fun submitFalsePositiveReview(explanation: String) {
        val now = System.currentTimeMillis()
        val envHit = RuntimeIntegrityScanner.scanEnvironment()
        val currentSec = progress.value.securityRecord
        val verified = AntiCheatEngine.verifyRecordIntegrity(currentSec, now)
        val envClean = envHit == null && verified.banTier != BanTier.UNBAN_HACK_1_MONTH

        val next = AntiCheatEngine.submitFalsePositiveReview(
            current = verified,
            environmentClean = envClean,
            explanation = explanation,
            nowMs = now
        )
        viewModelScope.launch { prefsRepo.saveSecurityRecord(next) }
        if (!next.isCurrentlyBanned(now)) {
            _securityNotice.value = "Ban accidental verificado en dispositivo limpio. Tu cuenta y Lista de Niveles fueron restauradas (revisión única)."
            _currentScreen.value = AppScreen.MENU
        } else {
            _securityNotice.value = next.reason
        }
    }

    fun dismissSecurityNotice() {
        _securityNotice.value = null
    }

    fun pauseGame() {
        if (_currentScreen.value == AppScreen.PLAYING) {
            bridge.isPaused = true
            bridge.moveX = 0f
            bridge.moveY = 0f
            _currentScreen.value = AppScreen.PAUSED
            audioEngine.pause()
        }
    }

    fun resumeGame() {
        val now = System.currentTimeMillis()
        if (!runRuntimeIntegrityAudit() || progress.value.securityRecord.isCurrentlyBanned(now)) {
            _currentScreen.value = AppScreen.SECURITY_LOCKOUT
            return
        }
        if (_currentScreen.value == AppScreen.PAUSED) {
            bridge.isPaused = false
            _currentScreen.value = AppScreen.PLAYING
            audioEngine.resume()
        }
    }

    fun retryCurrentLevel() {
        val now = System.currentTimeMillis()
        if (!runRuntimeIntegrityAudit() || progress.value.securityRecord.isCurrentlyBanned(now)) {
            _currentScreen.value = AppScreen.SECURITY_LOCKOUT
            return
        }
        startLevel(_lastPlayedLevel.value, fromLevelList = false)
    }

    fun returnToMenu() {
        bridge.isPaused = true
        bridge.moveX = 0f
        bridge.moveY = 0f
        _currentScreen.value = AppScreen.MENU
        audioEngine.pause()
    }

    fun toggleMute() {
        val next = !progress.value.audioMuted
        viewModelScope.launch { prefsRepo.setAudioMuted(next) }
    }

    fun toggleVhsFilter() {
        val next = !progress.value.vhsFilterEnabled
        viewModelScope.launch { prefsRepo.setVhsFilter(next) }
    }

    fun setLookSensitivity(value: Float) {
        viewModelScope.launch { prefsRepo.setLookSensitivity(value) }
    }

    fun onActivityPaused() {
        audioEngine.pause()
        if (_currentScreen.value == AppScreen.PLAYING) {
            bridge.isPaused = true
        }
    }

    fun onActivityResumed() {
        if (!runRuntimeIntegrityAudit() || progress.value.securityRecord.isCurrentlyBanned(System.currentTimeMillis())) {
            bridge.isPaused = true
            audioEngine.pause()
            if (_currentScreen.value == AppScreen.PLAYING || _currentScreen.value == AppScreen.PAUSED) {
                _currentScreen.value = AppScreen.SECURITY_LOCKOUT
            }
            return
        }
        if (_currentScreen.value == AppScreen.PLAYING) {
            bridge.isPaused = false
            audioEngine.resume()
        }
    }

    override fun onCleared() {
        super.onCleared()
        Firebase.auth.removeAuthStateListener(authStateListener)
        voiceEngine.stopCapture()
        audioEngine.release()
    }
}
