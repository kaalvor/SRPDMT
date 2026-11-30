package com.example.data.local

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import com.example.data.model.AudioSourceMode
import com.example.data.model.ButtonPosition
import com.example.data.model.FloatingButtonId
import com.example.data.model.FloatingControlsConfig
import com.example.data.model.FrameRateOption
import com.example.data.model.VideoResolution
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

data class InstalledAppShortcut(
    val label: String,
    val packageName: String,
    val isLikelyGame: Boolean
)

class GameToolsRepository(
    private val context: Context,
    private val gameProfileDao: GameProfileDao,
    private val controlLayoutDao: ControlLayoutDao
) {
    val gameProfiles: Flow<List<GameProfileEntity>> = gameProfileDao.observeAllProfiles()
    val controlLayouts: Flow<List<ControlLayoutEntity>> = controlLayoutDao.observeAllLayouts()

    suspend fun ensureSeeded() {
        if (controlLayoutDao.getLayoutCount() == 0) {
            val defaultPositions = FloatingControlsConfig.defaultButtonPositions()
            val rightEdgePositions = FloatingButtonId.entries.associateWith { id ->
                ButtonPosition(0.86f, id.defaultY, visible = true)
            }
            val minimalistPositions = FloatingButtonId.entries.associateWith { id ->
                val show = id == FloatingButtonId.RECORD || id == FloatingButtonId.STOP ||
                    id == FloatingButtonId.SCREENSHOT || id == FloatingButtonId.MINIMIZE
                ButtonPosition(0.03f, id.defaultY, visible = show)
            }
            controlLayoutDao.insertAll(
                listOf(
                    ControlLayoutEntity(
                        name = "Esports Left Rail",
                        buttonSizeDp = 50,
                        opacity = 0.88f,
                        positionsEncoded = LayoutPositionsCodec.encode(defaultPositions),
                        isActive = true
                    ),
                    ControlLayoutEntity(
                        name = "FPS Right Claw HUD",
                        buttonSizeDp = 46,
                        opacity = 0.75f,
                        positionsEncoded = LayoutPositionsCodec.encode(rightEdgePositions),
                        isActive = false
                    ),
                    ControlLayoutEntity(
                        name = "Minimal Streamer Bar",
                        buttonSizeDp = 44,
                        opacity = 0.70f,
                        positionsEncoded = LayoutPositionsCodec.encode(minimalistPositions),
                        isActive = false
                    )
                )
            )
        }

        if (gameProfileDao.getProfileCount() == 0) {
            gameProfileDao.insertAll(
                listOf(
                    GameProfileEntity(
                        name = "Free Fire",
                        packageName = "com.dts.freefireth",
                        resolution = VideoResolution.P720.name,
                        fps = FrameRateOption.FPS_60.fps,
                        bitrateMbps = 8,
                        audioMode = AudioSourceMode.INTERNAL_AND_MIC.name,
                        facecamEnabled = false,
                        layoutId = 1L,
                        isPinned = true
                    ),
                    GameProfileEntity(
                        name = "BGMI",
                        packageName = "com.pubg.imobile",
                        resolution = VideoResolution.P1080.name,
                        fps = FrameRateOption.FPS_60.fps,
                        bitrateMbps = 10,
                        audioMode = AudioSourceMode.INTERNAL_AND_MIC.name,
                        facecamEnabled = false,
                        layoutId = 2L,
                        isPinned = true
                    ),
                    GameProfileEntity(
                        name = "Call of Duty: Mobile",
                        packageName = "com.activision.callofduty.shooter",
                        resolution = VideoResolution.P720.name,
                        fps = FrameRateOption.FPS_60.fps,
                        bitrateMbps = 8,
                        audioMode = AudioSourceMode.INTERNAL.name,
                        facecamEnabled = false,
                        layoutId = 2L,
                        isPinned = false
                    ),
                    GameProfileEntity(
                        name = "Mobile Legends",
                        packageName = "com.mobile.legends",
                        resolution = VideoResolution.P720.name,
                        fps = FrameRateOption.FPS_30.fps,
                        bitrateMbps = 6,
                        audioMode = AudioSourceMode.INTERNAL_AND_MIC.name,
                        facecamEnabled = true,
                        layoutId = 3L,
                        isPinned = false
                    )
                )
            )
        }
    }

    suspend fun saveProfile(profile: GameProfileEntity): Long = gameProfileDao.insertProfile(profile)

    suspend fun updateProfile(profile: GameProfileEntity) = gameProfileDao.updateProfile(profile)

    suspend fun deleteProfile(id: Long) = gameProfileDao.deleteById(id)

    suspend fun markProfileLaunched(profile: GameProfileEntity) {
        gameProfileDao.updateProfile(profile.copy(lastPlayedAt = System.currentTimeMillis()))
    }

    suspend fun saveControlLayout(layout: ControlLayoutEntity): Long = controlLayoutDao.insertLayout(layout)

    suspend fun activateControlLayout(id: Long): ControlLayoutEntity? {
        controlLayoutDao.setActiveLayout(id)
        return controlLayoutDao.getLayoutById(id)
    }

    suspend fun deleteControlLayout(id: Long) = controlLayoutDao.deleteById(id)

    fun isPackageInstalled(packageName: String): Boolean {
        if (packageName.isBlank()) return false
        return runCatching {
            context.packageManager.getLaunchIntentForPackage(packageName) != null
        }.getOrDefault(false)
    }

    fun launchGame(packageName: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    suspend fun queryInstalledApps(): List<InstalledAppShortcut> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = pm.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL)
        val gameKeywords = listOf(
            "freefire", "pubg", "bgmi", "cod", "callofduty", "legends", "genshin",
            "roblox", "brawl", "clash", "asphalt", "minecraft", "valorant", "game"
        )
        resolveInfos
            .asSequence()
            .filter { it.activityInfo.packageName != context.packageName }
            .map { info ->
                val appInfo = info.activityInfo.applicationInfo
                val pkg = info.activityInfo.packageName
                val label = info.loadLabel(pm).toString()
                val isCatGame = appInfo.category == ApplicationInfo.CATEGORY_GAME
                val matchesKeyword = gameKeywords.any {
                    pkg.contains(it, ignoreCase = true) || label.contains(it, ignoreCase = true)
                }
                InstalledAppShortcut(
                    label = label,
                    packageName = pkg,
                    isLikelyGame = isCatGame || matchesKeyword
                )
            }
            .distinctBy { it.packageName }
            .sortedWith(compareByDescending<InstalledAppShortcut> { it.isLikelyGame }.thenBy { it.label })
            .toList()
    }
}
