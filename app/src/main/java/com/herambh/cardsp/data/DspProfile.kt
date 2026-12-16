package com.herambh.cardsp.data

import com.herambh.cardsp.dsp.DspSpec
import org.json.JSONArray
import org.json.JSONObject

enum class AudioBackendMode(val displayName: String) {
    AUTO_SESSION_0("Session 0 (Global Mix)"),
    PER_APP_SESSION("Per-App Session Attach")
}

data class DspParameters(
    val inputGainDb: Float = 0f,
    val eqBandsDb: List<Float> = List(DspSpec.NUM_EQ_BANDS) { 0f },
    val bassDb: Float = 0f,
    val midDb: Float = 0f,
    val trebleDb: Float = 0f,
    val outputGainDb: Float = 0f,
    val balanceLeftRight: Float = 0f, // -1.0 (Full Left) .. 0.0 (Center) .. +1.0 (Full Right)
    val limiterEnabled: Boolean = true,
    val limiterThresholdDb: Float = -0.5f,
    val limiterReleaseMs: Float = 80f,
    val mbcEnabled: Boolean = false,
    val mbcThresholdDb: Float = -14f,
    val mbcRatio: Float = 2.5f
) {
    fun clamped(): DspParameters {
        val safeBands = if (eqBandsDb.size == DspSpec.NUM_EQ_BANDS) {
            eqBandsDb.map { it.coerceIn(-12f, 12f) }
        } else {
            List(DspSpec.NUM_EQ_BANDS) { idx -> eqBandsDb.getOrElse(idx) { 0f }.coerceIn(-12f, 12f) }
        }
        return copy(
            inputGainDb = inputGainDb.coerceIn(-15f, 12f),
            eqBandsDb = safeBands,
            bassDb = bassDb.coerceIn(-12f, 12f),
            midDb = midDb.coerceIn(-12f, 12f),
            trebleDb = trebleDb.coerceIn(-12f, 12f),
            outputGainDb = outputGainDb.coerceIn(-15f, 12f),
            balanceLeftRight = balanceLeftRight.coerceIn(-1f, 1f),
            limiterThresholdDb = limiterThresholdDb.coerceIn(-6f, -0.1f),
            limiterReleaseMs = limiterReleaseMs.coerceIn(20f, 300f),
            mbcThresholdDb = mbcThresholdDb.coerceIn(-30f, -2f),
            mbcRatio = mbcRatio.coerceIn(1.2f, 8f)
        )
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("inputGainDb", inputGainDb.toDouble())
        put("eqBandsDb", JSONArray(eqBandsDb.map { it.toDouble() }))
        put("bassDb", bassDb.toDouble())
        put("midDb", midDb.toDouble())
        put("trebleDb", trebleDb.toDouble())
        put("outputGainDb", outputGainDb.toDouble())
        put("balanceLeftRight", balanceLeftRight.toDouble())
        put("limiterEnabled", limiterEnabled)
        put("limiterThresholdDb", limiterThresholdDb.toDouble())
        put("limiterReleaseMs", limiterReleaseMs.toDouble())
        put("mbcEnabled", mbcEnabled)
        put("mbcThresholdDb", mbcThresholdDb.toDouble())
        put("mbcRatio", mbcRatio.toDouble())
    }

    companion object {
        fun fromJson(obj: JSONObject?): DspParameters {
            if (obj == null) return DspParameters()
            val arr = obj.optJSONArray("eqBandsDb")
            val bands = List(DspSpec.NUM_EQ_BANDS) { i ->
                arr?.optDouble(i, 0.0)?.toFloat() ?: 0f
            }
            return DspParameters(
                inputGainDb = obj.optDouble("inputGainDb", 0.0).toFloat(),
                eqBandsDb = bands,
                bassDb = obj.optDouble("bassDb", 0.0).toFloat(),
                midDb = obj.optDouble("midDb", 0.0).toFloat(),
                trebleDb = obj.optDouble("trebleDb", 0.0).toFloat(),
                outputGainDb = obj.optDouble("outputGainDb", 0.0).toFloat(),
                balanceLeftRight = obj.optDouble("balanceLeftRight", 0.0).toFloat(),
                limiterEnabled = obj.optBoolean("limiterEnabled", true),
                limiterThresholdDb = obj.optDouble("limiterThresholdDb", -0.5).toFloat(),
                limiterReleaseMs = obj.optDouble("limiterReleaseMs", 80.0).toFloat(),
                mbcEnabled = obj.optBoolean("mbcEnabled", false),
                mbcThresholdDb = obj.optDouble("mbcThresholdDb", -14.0).toFloat(),
                mbcRatio = obj.optDouble("mbcRatio", 2.5).toFloat()
            ).clamped()
        }
    }
}

data class DspProfile(
    val id: String,
    val name: String,
    val description: String,
    val isBuiltIn: Boolean,
    val schemaVersion: Int = SCHEMA_VERSION,
    val parameters: DspParameters,
    val category: String = "Custom"
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("schemaVersion", schemaVersion)
        put("id", id)
        put("name", name)
        put("description", description)
        put("isBuiltIn", isBuiltIn)
        put("category", category)
        put("parameters", parameters.toJson())
    }

    companion object {
        const val SCHEMA_VERSION = 1

        fun fromJson(obj: JSONObject): DspProfile? {
            val id = obj.optString("id").takeIf { it.isNotBlank() } ?: return null
            val name = obj.optString("name").takeIf { it.isNotBlank() } ?: return null
            return DspProfile(
                id = id,
                name = name,
                description = obj.optString("description", "Custom user profile"),
                isBuiltIn = obj.optBoolean("isBuiltIn", false),
                schemaVersion = obj.optInt("schemaVersion", SCHEMA_VERSION),
                parameters = DspParameters.fromJson(obj.optJSONObject("parameters")),
                category = obj.optString("category", "Custom")
            )
        }
    }
}

object BuiltInProfiles {
    val FLAT = DspProfile(
        id = "flat",
        name = "Flat",
        description = "Reference neutral response (0 dB across all bands)",
        isBuiltIn = true,
        category = "Reference",
        parameters = DspParameters()
    )

    val NORMAL = DspProfile(
        id = "normal",
        name = "Normal",
        description = "Balanced automotive cabin curve for daily listening",
        isBuiltIn = true,
        category = "Reference",
        parameters = DspParameters(
            inputGainDb = -1f,
            eqBandsDb = listOf(2f, 2f, 1f, 0f, 0f, 0f, 0.5f, 1.5f, 2f, 1.5f),
            limiterEnabled = true
        )
    )

    val BASS_BOOST = DspProfile(
        id = "bass_boost",
        name = "Bass Boost",
        description = "Deep sub-bass and mid-bass punch with headroom guard",
        isBuiltIn = true,
        category = "Bass & Dynamics",
        parameters = DspParameters(
            inputGainDb = -3.5f,
            eqBandsDb = listOf(7f, 8.5f, 6.5f, 3f, 0f, -1f, 0f, 1f, 2f, 2f),
            bassDb = 2f,
            limiterEnabled = true,
            limiterThresholdDb = -0.5f
        )
    )

    val DEEP_BASS = DspProfile(
        id = "deep_bass",
        name = "Deep Bass",
        description = "Maximum sub-octave weight and chesty low-end extension",
        isBuiltIn = true,
        category = "Bass & Dynamics",
        parameters = DspParameters(
            inputGainDb = -4.5f,
            eqBandsDb = listOf(9.5f, 8.5f, 5f, 1.5f, -0.5f, -1f, 0f, 1f, 2f, 1.5f),
            bassDb = 3f,
            limiterEnabled = true,
            limiterThresholdDb = -0.5f
        )
    )

    val DYNAMIC_BASS = DspProfile(
        id = "dynamic_bass",
        name = "Dynamic Bass",
        description = "Tight, controlled low-end punch shaped by 3-band MBC",
        isBuiltIn = true,
        category = "Bass & Dynamics",
        parameters = DspParameters(
            inputGainDb = -4f,
            eqBandsDb = listOf(7f, 8f, 5.5f, 2f, 0f, 0.5f, 1.5f, 2.5f, 2f, 1.5f),
            bassDb = 2f,
            limiterEnabled = true,
            limiterThresholdDb = -0.5f,
            mbcEnabled = true,
            mbcThresholdDb = -15f,
            mbcRatio = 2.8f
        )
    )

    val VOCAL = DspProfile(
        id = "vocal",
        name = "Vocal",
        description = "Clear voice presence and reduced cabin boom",
        isBuiltIn = true,
        category = "Voice & Clarity",
        parameters = DspParameters(
            inputGainDb = -1.5f,
            eqBandsDb = listOf(-2f, -1.5f, 0f, 1f, 3f, 4f, 3.5f, 2f, 1f, 0f),
            midDb = 1.5f,
            limiterEnabled = true
        )
    )

    val ROCK = DspProfile(
        id = "rock",
        name = "Rock",
        description = "Tight kick drum, sculpted mids, and crisp guitars",
        isBuiltIn = true,
        category = "Music Genres",
        parameters = DspParameters(
            inputGainDb = -2.5f,
            eqBandsDb = listOf(4f, 4.5f, 2f, -1f, -2f, 0.5f, 3f, 4f, 3.5f, 2.5f),
            limiterEnabled = true
        )
    )

    val POP = DspProfile(
        id = "pop",
        name = "Pop",
        description = "Energetic low-end and bright vocal/synth detail",
        isBuiltIn = true,
        category = "Music Genres",
        parameters = DspParameters(
            inputGainDb = -2f,
            eqBandsDb = listOf(2f, 4f, 2.5f, 0f, -1f, 1f, 3f, 4f, 3f, 2f),
            limiterEnabled = true
        )
    )

    val CLASSICAL = DspProfile(
        id = "classical",
        name = "Classical",
        description = "Warm acoustic lows with natural string and hall air",
        isBuiltIn = true,
        category = "Music Genres",
        parameters = DspParameters(
            inputGainDb = -1.5f,
            eqBandsDb = listOf(2.5f, 1.5f, 0.5f, 0f, 0f, -0.5f, 0.5f, 2f, 3f, 3f),
            limiterEnabled = true
        )
    )

    val JAZZ = DspProfile(
        id = "jazz",
        name = "Jazz",
        description = "Warm upright bass, smooth mids, and airy brass shimmer",
        isBuiltIn = true,
        category = "Music Genres",
        parameters = DspParameters(
            inputGainDb = -1.5f,
            eqBandsDb = listOf(2.5f, 3f, 1.5f, 1f, -1f, 0.5f, 2f, 3f, 2.5f, 2f),
            limiterEnabled = true
        )
    )

    val HIP_HOP_RAP = DspProfile(
        id = "hip_hop_rap",
        name = "Hip-Hop / Rap",
        description = "Heavy 808 sub-bass with crisp snare and vocal cut-through",
        isBuiltIn = true,
        category = "Music Genres",
        parameters = DspParameters(
            inputGainDb = -4f,
            eqBandsDb = listOf(7.5f, 8f, 5.5f, 1.5f, -1.5f, 0.5f, 2.5f, 3.5f, 2.5f, 2f),
            bassDb = 1.5f,
            limiterEnabled = true,
            limiterThresholdDb = -0.5f
        )
    )

    val EDM_ELECTRONIC = DspProfile(
        id = "edm_electronic",
        name = "EDM / Electronic",
        description = "Club-tuned sub punch and shimmering synth highs",
        isBuiltIn = true,
        category = "Music Genres",
        parameters = DspParameters(
            inputGainDb = -3.5f,
            eqBandsDb = listOf(6.5f, 7f, 4f, 0f, -2f, -1f, 2f, 4.5f, 5f, 4f),
            limiterEnabled = true
        )
    )

    val DANCE = DspProfile(
        id = "dance",
        name = "Dance",
        description = "Driving mid-bass kick and upbeat high-frequency energy",
        isBuiltIn = true,
        category = "Music Genres",
        parameters = DspParameters(
            inputGainDb = -3f,
            eqBandsDb = listOf(4.5f, 6.5f, 5f, 1f, -1f, 0.5f, 3f, 4f, 3.5f, 2.5f),
            limiterEnabled = true
        )
    )

    val RNB_SOUL = DspProfile(
        id = "rnb_soul",
        name = "R&B / Soul",
        description = "Velvet low end with lush vocal body and gentle sparkle",
        isBuiltIn = true,
        category = "Music Genres",
        parameters = DspParameters(
            inputGainDb = -3f,
            eqBandsDb = listOf(5.5f, 6f, 3.5f, 1f, 0f, 1.5f, 2.5f, 2f, 2.5f, 1.5f),
            limiterEnabled = true
        )
    )

    val ACOUSTIC = DspProfile(
        id = "acoustic",
        name = "Acoustic",
        description = "Natural instrument resonance and delicate string detail",
        isBuiltIn = true,
        category = "Music Genres",
        parameters = DspParameters(
            inputGainDb = -1.5f,
            eqBandsDb = listOf(1f, 1.5f, 1f, 0.5f, 1f, 1.5f, 2.5f, 3f, 3.5f, 2.5f),
            limiterEnabled = true
        )
    )

    val COUNTRY = DspProfile(
        id = "country",
        name = "Country",
        description = "Balanced rhythm lows with forward vocals and acoustic twang",
        isBuiltIn = true,
        category = "Music Genres",
        parameters = DspParameters(
            inputGainDb = -2f,
            eqBandsDb = listOf(2f, 3f, 2f, 0.5f, 0.5f, 2f, 3.5f, 3f, 2.5f, 1.5f),
            limiterEnabled = true
        )
    )

    val METAL = DspProfile(
        id = "metal",
        name = "Metal",
        description = "Fast double-kick punch, scooped mud, and sharp guitar bite",
        isBuiltIn = true,
        category = "Music Genres",
        parameters = DspParameters(
            inputGainDb = -3f,
            eqBandsDb = listOf(4f, 5.5f, 3f, -1.5f, -3f, 0f, 3.5f, 5f, 4f, 2.5f),
            limiterEnabled = true
        )
    )

    val HIGHWAY = DspProfile(
        id = "highway",
        name = "Highway",
        description = "Overcomes cabin road & wind noise with bass & vocal lift",
        isBuiltIn = true,
        category = "Cabin & Driving",
        parameters = DspParameters(
            inputGainDb = -3f,
            eqBandsDb = listOf(5.5f, 6.5f, 4.5f, 1.5f, 0.5f, 2f, 3.5f, 3f, 2f, 1f),
            limiterEnabled = true,
            mbcEnabled = true,
            mbcThresholdDb = -16f,
            mbcRatio = 2.2f
        )
    )

    val LOUDNESS = DspProfile(
        id = "loudness",
        name = "Loudness",
        description = "Equal-loudness contour boost for full sound at lower volume",
        isBuiltIn = true,
        category = "Cabin & Driving",
        parameters = DspParameters(
            inputGainDb = -3.5f,
            eqBandsDb = listOf(6.5f, 6f, 3.5f, 0.5f, -1f, 0f, 1.5f, 3.5f, 5f, 4.5f),
            bassDb = 1.5f,
            trebleDb = 1.5f,
            limiterEnabled = true
        )
    )

    val NIGHT_MODE = DspProfile(
        id = "night_mode",
        name = "Night Mode",
        description = "Tamed sub-bass boom and leveled dynamics for late drives",
        isBuiltIn = true,
        category = "Cabin & Driving",
        parameters = DspParameters(
            inputGainDb = -1f,
            eqBandsDb = listOf(-4f, -2.5f, 0f, 1f, 2f, 2.5f, 2f, 1f, -1f, -2.5f),
            limiterEnabled = true,
            limiterThresholdDb = -1.5f,
            mbcEnabled = true,
            mbcThresholdDb = -20f,
            mbcRatio = 3.5f
        )
    )

    val CLEAR_SOUND = DspProfile(
        id = "clear_sound",
        name = "Clear Sound",
        description = "Cuts boxy cabin resonance for crisp, articulate clarity",
        isBuiltIn = true,
        category = "Voice & Clarity",
        parameters = DspParameters(
            inputGainDb = -2f,
            eqBandsDb = listOf(1f, 1.5f, 0f, -2f, -1f, 1.5f, 3.5f, 4.5f, 4f, 3.5f),
            trebleDb = 1f,
            limiterEnabled = true
        )
    )

    val SURROUND_WIDE = DspProfile(
        id = "surround_wide",
        name = "Surround / Wide",
        description = "Expansive soundstage curve with airy highs and deep base",
        isBuiltIn = true,
        category = "Cabin & Driving",
        parameters = DspParameters(
            inputGainDb = -2.5f,
            eqBandsDb = listOf(4f, 3.5f, 1.5f, -1.5f, -1.5f, 1f, 3.5f, 4.5f, 5.5f, 5f),
            limiterEnabled = true
        )
    )

    val CINEMA_MOVIE = DspProfile(
        id = "cinema_movie",
        name = "Cinema / Movie",
        description = "Deep LFE rumble, crisp dialogue, and controlled theatrical peaks",
        isBuiltIn = true,
        category = "Media & Speech",
        parameters = DspParameters(
            inputGainDb = -3f,
            eqBandsDb = listOf(6.5f, 5.5f, 2.5f, 0f, 1f, 3f, 3.5f, 2.5f, 3f, 2.5f),
            limiterEnabled = true,
            mbcEnabled = true,
            mbcThresholdDb = -16f,
            mbcRatio = 2.5f
        )
    )

    val PODCAST_SPEECH = DspProfile(
        id = "podcast_speech",
        name = "Podcast / Speech",
        description = "Rumble reduction and focused vocal intelligibility with leveling",
        isBuiltIn = true,
        category = "Voice & Clarity",
        parameters = DspParameters(
            inputGainDb = -2f,
            eqBandsDb = listOf(-7f, -5f, -2f, 0f, 2.5f, 4.5f, 5f, 3.5f, 1f, -2f),
            midDb = 2f,
            limiterEnabled = true,
            mbcEnabled = true,
            mbcThresholdDb = -18f,
            mbcRatio = 3f
        )
    )

    val CUSTOM_DEFAULT = DspProfile(
        id = "custom",
        name = "Custom",
        description = "Editable user tuning profile",
        isBuiltIn = true,
        category = "Custom",
        parameters = DspParameters()
    )

    val ALL: List<DspProfile> = listOf(
        FLAT,
        NORMAL,
        BASS_BOOST,
        DEEP_BASS,
        DYNAMIC_BASS,
        VOCAL,
        CLEAR_SOUND,
        PODCAST_SPEECH,
        ROCK,
        POP,
        CLASSICAL,
        JAZZ,
        HIP_HOP_RAP,
        EDM_ELECTRONIC,
        DANCE,
        RNB_SOUL,
        ACOUSTIC,
        COUNTRY,
        METAL,
        HIGHWAY,
        LOUDNESS,
        NIGHT_MODE,
        SURROUND_WIDE,
        CINEMA_MOVIE,
        CUSTOM_DEFAULT
    )
}
