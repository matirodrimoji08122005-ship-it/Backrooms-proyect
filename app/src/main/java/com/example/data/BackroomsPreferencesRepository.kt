package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.security.AntiCheatEngine
import com.example.security.BanTier
import com.example.security.HackViolationType
import com.example.security.SecurityRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.backroomsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "backrooms_redacted_prefs"
)

class BackroomsPreferencesRepository(private val context: Context) {

    private object Keys {
        val UNLOCKED_ENDINGS = stringSetPreferencesKey("unlocked_endings")
        val DISCOVERED_LEVELS = stringSetPreferencesKey("discovered_levels")
        val BEST_EXCLAMATION_KM = floatPreferencesKey("best_exclamation_km")
        val AUDIO_MUTED = booleanPreferencesKey("audio_muted")
        val VHS_FILTER = booleanPreferencesKey("vhs_filter")
        val LOOK_SENSITIVITY = floatPreferencesKey("look_sensitivity")
        val HIGH_GRAPHICS_OVERRIDE = stringPreferencesKey("high_graphics_override")

        // Roblox-style Local Account Persistence (No Email Required)
        val ACTIVE_ACCOUNT_KEY = stringPreferencesKey("active_account_key")
        val SAVED_ACCOUNTS_JSON = stringPreferencesKey("saved_accounts_json")

        // Signed Anti-Hack Security Persistence
        val SEC_BAN_TIER = stringPreferencesKey("sec_ban_tier")
        val SEC_REASON = stringPreferencesKey("sec_reason")
        val SEC_VIOLATION_COUNT = intPreferencesKey("sec_violation_count")
        val SEC_BAN_STARTED_MS = longPreferencesKey("sec_ban_started_ms")
        val SEC_BAN_UNTIL_MS = longPreferencesKey("sec_ban_until_ms")
        val SEC_APPEAL_UNLOCK_MS = longPreferencesKey("sec_appeal_unlock_ms")
        val SEC_USED_HOUR_APPEAL = booleanPreferencesKey("sec_used_hour_appeal")
        val SEC_LEVEL_LIST_BLOCKED = booleanPreferencesKey("sec_level_list_blocked")
        val SEC_LAST_EPOCH_MS = longPreferencesKey("sec_last_epoch_ms")
        val SEC_LAST_VIOLATION_TYPE = stringPreferencesKey("sec_last_violation_type")
        val SEC_USED_FALSE_POSITIVE_REVIEW = booleanPreferencesKey("sec_used_false_positive_review")
        val SEC_SIGNATURE = stringPreferencesKey("sec_signature")
    }

    val progressFlow: Flow<GameProgress> = context.backroomsDataStore.data.map { prefs ->
        val endings = (prefs[Keys.UNLOCKED_ENDINGS] ?: emptySet())
            .mapNotNull { runCatching { EndingType.valueOf(it) }.getOrNull() }
            .toSet()
        val levels = (prefs[Keys.DISCOVERED_LEVELS] ?: setOf(LevelId.LEVEL_0.name))
            .mapNotNull { runCatching { LevelId.valueOf(it) }.getOrNull() }
            .toSet()
            .ifEmpty { setOf(LevelId.LEVEL_0) }

        val rawTierStr = prefs[Keys.SEC_BAN_TIER]
        val parsedTier = rawTierStr?.let { runCatching { BanTier.valueOf(it) }.getOrNull() } ?: BanTier.NONE
        val invalidTierTamper = rawTierStr != null && runCatching { BanTier.valueOf(rawTierStr) }.isFailure

        val unbanHackDetected = invalidTierTamper || prefs.asMap().keys.any { k ->
            val name = k.name.lowercase()
            name.contains("unban") || name.contains("bypass") || name.contains("cheat_free")
        }

        val rawViolationType = prefs[Keys.SEC_LAST_VIOLATION_TYPE]
            ?.takeIf { it.isNotEmpty() && it != "NONE" }
            ?.let { runCatching { HackViolationType.valueOf(it) }.getOrNull() }

        val rawRecord = SecurityRecord(
            banTier = parsedTier,
            reason = prefs[Keys.SEC_REASON] ?: "",
            violationCount = prefs[Keys.SEC_VIOLATION_COUNT] ?: 0,
            banStartedMs = prefs[Keys.SEC_BAN_STARTED_MS] ?: 0L,
            banUntilMs = prefs[Keys.SEC_BAN_UNTIL_MS] ?: 0L,
            appealUnlockAtMs = prefs[Keys.SEC_APPEAL_UNLOCK_MS] ?: 0L,
            usedHourAppeal = prefs[Keys.SEC_USED_HOUR_APPEAL] ?: false,
            levelListBlockedByHack = prefs[Keys.SEC_LEVEL_LIST_BLOCKED] ?: false,
            lastKnownEpochMs = prefs[Keys.SEC_LAST_EPOCH_MS] ?: 0L,
            lastViolationType = rawViolationType,
            usedFalsePositiveReview = prefs[Keys.SEC_USED_FALSE_POSITIVE_REVIEW] ?: false,
            signature = prefs[Keys.SEC_SIGNATURE] ?: ""
        )

        val verifiedRecord = AntiCheatEngine.verifyRecordIntegrity(
            record = rawRecord,
            nowMs = System.currentTimeMillis(),
            unbanHackKeyDetected = unbanHackDetected
        )

        val savedAccounts = decodeAccounts(prefs[Keys.SAVED_ACCOUNTS_JSON])
        val activeKey = prefs[Keys.ACTIVE_ACCOUNT_KEY].orEmpty()
        val activeAccount = savedAccounts.firstOrNull { it.accountKey == activeKey }

        val highGraphicsOverride = when (prefs[Keys.HIGH_GRAPHICS_OVERRIDE]) {
            "true" -> true
            "false" -> false
            else -> null
        }

        GameProgress(
            unlockedEndings = endings,
            discoveredLevels = levels,
            bestExclamationKm = prefs[Keys.BEST_EXCLAMATION_KM] ?: 0f,
            audioMuted = prefs[Keys.AUDIO_MUTED] ?: false,
            vhsFilterEnabled = prefs[Keys.VHS_FILTER] ?: true,
            lookSensitivity = prefs[Keys.LOOK_SENSITIVITY] ?: 1.0f,
            highGraphicsOverride = highGraphicsOverride,
            securityRecord = verifiedRecord,
            activeAccount = activeAccount,
            savedAccounts = savedAccounts
        )
    }

    suspend fun upsertAndSelectAccount(account: LocalPlayerAccount) {
        context.backroomsDataStore.edit { prefs ->
            val list = decodeAccounts(prefs[Keys.SAVED_ACCOUNTS_JSON]).toMutableList()
            val idx = list.indexOfFirst {
                it.accountKey == account.accountKey ||
                    it.username.equals(account.username, ignoreCase = true)
            }
            if (idx >= 0) {
                list[idx] = account
            } else {
                list.add(account)
            }
            prefs[Keys.SAVED_ACCOUNTS_JSON] = encodeAccounts(list)
            prefs[Keys.ACTIVE_ACCOUNT_KEY] = account.accountKey
        }
    }

    suspend fun clearActiveAccount() {
        context.backroomsDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_ACCOUNT_KEY] = ""
        }
    }

    suspend fun setHighGraphicsOverride(enabled: Boolean?) {
        context.backroomsDataStore.edit { prefs ->
            prefs[Keys.HIGH_GRAPHICS_OVERRIDE] = enabled?.toString() ?: "auto"
        }
    }

    suspend fun recordLevelDiscovered(levelId: LevelId) {
        context.backroomsDataStore.edit { prefs ->
            val current = prefs[Keys.DISCOVERED_LEVELS] ?: setOf(LevelId.LEVEL_0.name)
            prefs[Keys.DISCOVERED_LEVELS] = current + levelId.name
        }
    }

    suspend fun recordEnding(ending: EndingType) {
        context.backroomsDataStore.edit { prefs ->
            val current = prefs[Keys.UNLOCKED_ENDINGS] ?: emptySet()
            prefs[Keys.UNLOCKED_ENDINGS] = current + ending.name
        }
    }

    suspend fun recordExclamationDistance(km: Float) {
        context.backroomsDataStore.edit { prefs ->
            val prev = prefs[Keys.BEST_EXCLAMATION_KM] ?: 0f
            if (km > prev) {
                prefs[Keys.BEST_EXCLAMATION_KM] = km
            }
        }
    }

    suspend fun setAudioMuted(muted: Boolean) {
        context.backroomsDataStore.edit { prefs ->
            prefs[Keys.AUDIO_MUTED] = muted
        }
    }

    suspend fun setVhsFilter(enabled: Boolean) {
        context.backroomsDataStore.edit { prefs ->
            prefs[Keys.VHS_FILTER] = enabled
        }
    }

    suspend fun setLookSensitivity(sensitivity: Float) {
        context.backroomsDataStore.edit { prefs ->
            prefs[Keys.LOOK_SENSITIVITY] = sensitivity.coerceIn(0.4f, 2.2f)
        }
    }

    suspend fun saveSecurityRecord(record: SecurityRecord) {
        val signed = AntiCheatEngine.sign(record)
        context.backroomsDataStore.edit { prefs ->
            prefs[Keys.SEC_BAN_TIER] = signed.banTier.name
            prefs[Keys.SEC_REASON] = signed.reason
            prefs[Keys.SEC_VIOLATION_COUNT] = signed.violationCount
            prefs[Keys.SEC_BAN_STARTED_MS] = signed.banStartedMs
            prefs[Keys.SEC_BAN_UNTIL_MS] = signed.banUntilMs
            prefs[Keys.SEC_APPEAL_UNLOCK_MS] = signed.appealUnlockAtMs
            prefs[Keys.SEC_USED_HOUR_APPEAL] = signed.usedHourAppeal
            prefs[Keys.SEC_LEVEL_LIST_BLOCKED] = signed.levelListBlockedByHack
            prefs[Keys.SEC_LAST_EPOCH_MS] = signed.lastKnownEpochMs
            prefs[Keys.SEC_LAST_VIOLATION_TYPE] = signed.lastViolationType?.name ?: "NONE"
            prefs[Keys.SEC_USED_FALSE_POSITIVE_REVIEW] = signed.usedFalsePositiveReview
            prefs[Keys.SEC_SIGNATURE] = signed.signature
        }
    }

    private fun decodeAccounts(raw: String?): List<LocalPlayerAccount> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val by = obj.optInt("birthYear", 2010)
                    val bm = obj.optInt("birthMonth", 1)
                    val bd = obj.optInt("birthDay", 1)
                    val age = AgePolicy.computeAge(by, bm, bd)
                    val tier = AgePolicy.tierForAge(age)
                    val field = AgePolicy.fieldForTier(tier)
                    add(
                        LocalPlayerAccount(
                            accountKey = obj.optString("accountKey", ""),
                            username = obj.optString("username", ""),
                            passwordHash = obj.optString("passwordHash", ""),
                            gender = PlayerGender.safeFrom(obj.optString("gender")),
                            birthYear = by,
                            birthMonth = bm,
                            birthDay = bd,
                            age = age,
                            ageTier = tier,
                            ageField = field,
                            ageVerifiedWithCamera = obj.optBoolean("ageVerifiedWithCamera", false),
                            playedWithoutVerification = obj.optBoolean("playedWithoutVerification", false),
                            chatApprovedByCreator = obj.optBoolean("chatApprovedByCreator", false),
                            firebaseUid = obj.optString("firebaseUid", "")
                        )
                    )
                }
            }.filter { it.username.isNotBlank() && it.accountKey.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    private fun encodeAccounts(accounts: List<LocalPlayerAccount>): String {
        val arr = JSONArray()
        for (acc in accounts) {
            val obj = JSONObject().apply {
                put("accountKey", acc.accountKey)
                put("username", acc.username)
                put("passwordHash", acc.passwordHash)
                put("gender", acc.gender.name)
                put("birthYear", acc.birthYear)
                put("birthMonth", acc.birthMonth)
                put("birthDay", acc.birthDay)
                put("age", acc.age)
                put("ageTier", acc.ageTier.name)
                put("ageField", acc.ageField.name)
                put("ageVerifiedWithCamera", acc.ageVerifiedWithCamera)
                put("playedWithoutVerification", acc.playedWithoutVerification)
                put("chatApprovedByCreator", acc.chatApprovedByCreator)
                put("firebaseUid", acc.firebaseUid)
            }
            arr.put(obj)
        }
        return arr.toString()
    }
}
