package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.AudioSourceMode
import com.example.data.model.ButtonPosition
import com.example.data.model.FloatingButtonId
import com.example.data.model.FloatingControlsConfig
import com.example.data.model.FrameRateOption
import com.example.data.model.VideoResolution

@Entity(tableName = "game_profiles")
data class GameProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val packageName: String,
    val resolution: String = VideoResolution.P720.name,
    val fps: Int = FrameRateOption.FPS_30.fps,
    val bitrateMbps: Int = 6,
    val audioMode: String = AudioSourceMode.INTERNAL_AND_MIC.name,
    val facecamEnabled: Boolean = false,
    val layoutId: Long = 1L,
    val isPinned: Boolean = false,
    val lastPlayedAt: Long = 0L
)

@Entity(tableName = "control_layouts")
data class ControlLayoutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val buttonSizeDp: Int = 50,
    val opacity: Float = 0.88f,
    val positionsEncoded: String = LayoutPositionsCodec.encode(FloatingControlsConfig.defaultButtonPositions()),
    val isActive: Boolean = false
)

object LayoutPositionsCodec {
    fun encode(positions: Map<FloatingButtonId, ButtonPosition>): String {
        return FloatingButtonId.entries.joinToString(";") { id ->
            val pos = positions[id] ?: ButtonPosition(id.defaultX, id.defaultY, true)
            "${id.name}:${pos.xFraction}:${pos.yFraction}:${pos.visible}"
        }
    }

    fun decode(encoded: String): Map<FloatingButtonId, ButtonPosition> {
        val result = FloatingControlsConfig.defaultButtonPositions().toMutableMap()
        if (encoded.isBlank()) return result
        encoded.split(";").forEach { entry ->
            val parts = entry.split(":")
            if (parts.size == 4) {
                val id = runCatching { FloatingButtonId.valueOf(parts[0]) }.getOrNull() ?: return@forEach
                val x = parts[1].toFloatOrNull()?.coerceIn(0f, 0.92f) ?: id.defaultX
                val y = parts[2].toFloatOrNull()?.coerceIn(0.05f, 0.90f) ?: id.defaultY
                val visible = parts[3].toBooleanStrictOrNull() ?: true
                result[id] = ButtonPosition(x, y, visible)
            }
        }
        return result
    }
}
