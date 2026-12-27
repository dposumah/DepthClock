package com.depthclock.wallpaper.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class DecorationType(val displayName: String) {
    ICON("Ikon"),
    PNG_STICKER("PNG"),
    TEXT_EMOJI("Teks/Emoji")
}

enum class DecorDepthLayer(val displayName: String) {
    BEHIND_SUBJECT("Belakang Objek"),
    IN_FRONT("Depan Objek")
}

enum class DecorTargetScreen(val displayName: String) {
    LOCK_ONLY("Lock"),
    HOME_ONLY("Home"),
    BOTH("Keduanya")
}

enum class DecorIconCategory(val displayName: String) {
    SKY_NATURE("Langit & Alam"),
    PERSONAL("Lucu & Personal"),
    AESTHETIC("Estetik")
}

/**
 * Curated lightweight vector icons inspired by SF Symbols / Phosphor / HyperOS lock screen aesthetics.
 * Rendered procedurally on Canvas so APK stays tiny and edges stay razor-sharp at any resolution.
 */
enum class DecorIconPreset(
    val displayName: String,
    val category: DecorIconCategory
) {
    // Langit & Alam
    SPARKLE("Kilau", DecorIconCategory.SKY_NATURE),
    MOON("Bulan", DecorIconCategory.SKY_NATURE),
    STAR_FIVE("Bintang", DecorIconCategory.SKY_NATURE),
    CLOUD("Awan", DecorIconCategory.SKY_NATURE),
    SUN("Matahari", DecorIconCategory.SKY_NATURE),
    SNOWFLAKE("Salju", DecorIconCategory.SKY_NATURE),
    LEAF("Daun", DecorIconCategory.SKY_NATURE),
    FLOWER("Bunga", DecorIconCategory.SKY_NATURE),
    BOLT("Petir", DecorIconCategory.SKY_NATURE),

    // Lucu & Personal
    HEART("Hati", DecorIconCategory.PERSONAL),
    CROWN("Mahkota", DecorIconCategory.PERSONAL),
    BUTTERFLY("Kupu-kupu", DecorIconCategory.PERSONAL),
    RIBBON("Pita", DecorIconCategory.PERSONAL),
    MUSIC_NOTE("Musik", DecorIconCategory.PERSONAL),
    TREE("Pohon", DecorIconCategory.PERSONAL),

    // Estetik & Bentuk
    HALO_RING("Halo", DecorIconCategory.AESTHETIC),
    PAPER_PLANE("Pesawat", DecorIconCategory.AESTHETIC),
    CAMERA("Kamera", DecorIconCategory.AESTHETIC),
    DIAMOND("Berlian", DecorIconCategory.AESTHETIC),
    COMPASS("Kompas", DecorIconCategory.AESTHETIC)
}

data class DecorationItem(
    val id: String = UUID.randomUUID().toString().take(8),
    val type: DecorationType = DecorationType.ICON,
    val iconPreset: DecorIconPreset = DecorIconPreset.SPARKLE,
    val text: String = "✨",
    val imageFileName: String = "",
    val posX: Float = 0.50f,
    val posY: Float = 0.28f,
    val sizeScale: Float = 1.0f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 0.92f,
    val colorArgb: Int = 0xFFFDE68A.toInt(),
    val shadowStrength: Float = 0.35f,
    val depthLayer: DecorDepthLayer = DecorDepthLayer.BEHIND_SUBJECT,
    val targetScreen: DecorTargetScreen = DecorTargetScreen.LOCK_ONLY
) {
    val label: String
        get() = when (type) {
            DecorationType.ICON -> iconPreset.displayName
            DecorationType.PNG_STICKER -> "Stiker PNG"
            DecorationType.TEXT_EMOJI -> text.ifBlank { "Teks" }.take(10)
        }

    fun appliesTo(isHomeScreen: Boolean): Boolean {
        return when (targetScreen) {
            DecorTargetScreen.LOCK_ONLY -> !isHomeScreen
            DecorTargetScreen.HOME_ONLY -> isHomeScreen
            DecorTargetScreen.BOTH -> true
        }
    }

    fun toJsonObject(): JSONObject {
        return JSONObject().apply {
            put("id", id)
            put("type", type.name)
            put("iconPreset", iconPreset.name)
            put("text", text)
            put("imageFileName", imageFileName)
            put("posX", posX.toDouble())
            put("posY", posY.toDouble())
            put("sizeScale", sizeScale.toDouble())
            put("rotationDeg", rotationDeg.toDouble())
            put("opacity", opacity.toDouble())
            put("colorArgb", colorArgb)
            put("shadowStrength", shadowStrength.toDouble())
            put("depthLayer", depthLayer.name)
            put("targetScreen", targetScreen.name)
        }
    }

    companion object {
        fun fromJsonObject(obj: JSONObject): DecorationItem {
            return DecorationItem(
                id = obj.optString("id").ifBlank { UUID.randomUUID().toString().take(8) },
                type = enumOrDefault(obj.optString("type"), DecorationType.ICON),
                iconPreset = enumOrDefault(obj.optString("iconPreset"), DecorIconPreset.SPARKLE),
                text = obj.optString("text", "✨"),
                imageFileName = obj.optString("imageFileName", ""),
                posX = obj.optDouble("posX", 0.5).toFloat().coerceIn(0.05f, 0.95f),
                posY = obj.optDouble("posY", 0.28).toFloat().coerceIn(0.05f, 0.95f),
                sizeScale = obj.optDouble("sizeScale", 1.0).toFloat().coerceIn(0.25f, 3.0f),
                rotationDeg = obj.optDouble("rotationDeg", 0.0).toFloat().coerceIn(-180f, 180f),
                opacity = obj.optDouble("opacity", 0.92).toFloat().coerceIn(0.15f, 1.0f),
                colorArgb = obj.optInt("colorArgb", 0xFFFDE68A.toInt()),
                shadowStrength = obj.optDouble("shadowStrength", 0.35).toFloat().coerceIn(0.0f, 1.0f),
                depthLayer = enumOrDefault(obj.optString("depthLayer"), DecorDepthLayer.BEHIND_SUBJECT),
                targetScreen = enumOrDefault(obj.optString("targetScreen"), DecorTargetScreen.LOCK_ONLY)
            )
        }

        fun listToJsonString(items: List<DecorationItem>): String {
            val arr = JSONArray()
            items.forEach { arr.put(it.toJsonObject()) }
            return arr.toString()
        }

        fun listFromJsonString(json: String?): List<DecorationItem> {
            if (json.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(json)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        add(fromJsonObject(obj))
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T {
            if (name.isNullOrBlank()) return default
            return try {
                enumValueOf<T>(name)
            } catch (_: Exception) {
                default
            }
        }

        val QUICK_EMOJIS: List<String> = listOf(
            "🎄", "🎅", "✨", "⭐", "❄️", "🦋", "👑", "❤️", "🌙", "🎀", "🌸", "🔥", "💫", "🐾", "🎵", "☁️"
        )
    }
}
