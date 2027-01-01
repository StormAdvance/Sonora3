package com.example.core.audio.dsp

/**
 * Built-in EQ preset definition (10-band ISO centers:
 * 31.5, 63, 125, 250, 500, 1k, 2k, 4k, 8k, 16k Hz).
 */
data class BuiltInEqPreset(
    val id: String,
    val name: String,
    val gains10Db: List<Float>,
    val preampDb: Float = 0f,
    val genreAliases: List<String> = emptyList()
) {
    /** Resamples the 10-band curve linearly in log-frequency space for 10, 15, or 31 bands. */
    fun gainsForBandCount(bandCount: Int): List<Float> {
        if (bandCount == 10 || gains10Db.size != 10) return gains10Db.take(bandCount).let {
            if (it.size == bandCount) it else List(bandCount) { i -> gains10Db.getOrElse(i) { 0f } }
        }
        return List(bandCount) { idx ->
            val pos = (idx.toFloat() / (bandCount - 1).coerceAtLeast(1)) * 9f
            val lo = pos.toInt().coerceIn(0, 9)
            val hi = (lo + 1).coerceIn(0, 9)
            val frac = pos - lo
            gains10Db[lo] + (gains10Db[hi] - gains10Db[lo]) * frac
        }
    }
}

object BuiltInEqPresets {
    val ALL: List<BuiltInEqPreset> = listOf(
        BuiltInEqPreset(
            id = "flat",
            name = "Flat",
            gains10Db = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
            preampDb = 0f
        ),
        BuiltInEqPreset(
            id = "pop",
            name = "Pop",
            gains10Db = listOf(-1.5f, 1.5f, 3.0f, 3.5f, 2.0f, 0f, -1.0f, -1.0f, 1.0f, 2.0f),
            preampDb = -2.0f,
            genreAliases = listOf("pop", "synthpop", "synth-pop", "k-pop", "kpop", "j-pop", "jpop", "indie pop", "electropop", "dream pop", "dance pop", "disco", "arabic pop")
        ),
        BuiltInEqPreset(
            id = "rock",
            name = "Rock",
            gains10Db = listOf(4.0f, 3.0f, 1.5f, -0.5f, -1.5f, 0.5f, 2.5f, 3.5f, 4.0f, 4.0f),
            preampDb = -2.5f,
            genreAliases = listOf("rock", "alt rock", "alternative rock", "alternative", "indie rock", "indie", "classic rock", "hard rock", "punk", "post-punk", "grunge", "shoegaze", "psychedelic rock", "progressive rock", "prog rock")
        ),
        BuiltInEqPreset(
            id = "hip_hop",
            name = "Hip-Hop",
            gains10Db = listOf(5.0f, 4.5f, 2.5f, 0.5f, -1.0f, -0.5f, 1.0f, 1.5f, 2.5f, 3.0f),
            preampDb = -3.0f,
            genreAliases = listOf("hip-hop", "hip hop", "hiphop", "rap", "trap", "boom bap", "drill", "conscious rap", "gangsta rap", "old school rap")
        ),
        BuiltInEqPreset(
            id = "rnb",
            name = "R&B",
            gains10Db = listOf(3.0f, 4.5f, 3.0f, 0.5f, -1.0f, 0.5f, 1.5f, 2.0f, 2.5f, 2.0f),
            preampDb = -2.5f,
            genreAliases = listOf("r&b", "rnb", "rhythm and blues", "soul", "neo soul", "neo-soul", "funk", "motown", "contemporary r&b")
        ),
        BuiltInEqPreset(
            id = "electronic",
            name = "Electronic",
            gains10Db = listOf(4.5f, 4.0f, 1.5f, 0f, -1.5f, 0.5f, 1.5f, 3.0f, 4.0f, 4.5f),
            preampDb = -3.0f,
            genreAliases = listOf("electronic", "electronica", "edm", "techno", "trance", "dubstep", "dnb", "drum and bass", "ambient", "idm", "downtempo", "lo-fi", "lofi", "synthwave", "chillwave")
        ),
        BuiltInEqPreset(
            id = "dance",
            name = "Dance",
            gains10Db = listOf(5.0f, 4.0f, 2.0f, 0f, -0.5f, 1.0f, 2.5f, 3.5f, 3.0f, 2.0f),
            preampDb = -3.0f,
            genreAliases = listOf("dance", "house", "deep house", "tech house", "club", "eurodance", "garage", "uk garage")
        ),
        BuiltInEqPreset(
            id = "jazz",
            name = "Jazz",
            gains10Db = listOf(2.5f, 2.0f, 1.0f, 1.5f, -1.0f, -0.5f, 0.5f, 1.5f, 2.5f, 3.0f),
            preampDb = -1.5f,
            genreAliases = listOf("jazz", "bebop", "smooth jazz", "bossa nova", "swing", "blues", "fusion", "cool jazz", "vocal jazz")
        ),
        BuiltInEqPreset(
            id = "classical",
            name = "Classical",
            gains10Db = listOf(3.0f, 2.5f, 1.5f, 0f, -1.0f, 0f, 1.5f, 2.5f, 3.0f, 3.5f),
            preampDb = -2.0f,
            genreAliases = listOf("classical", "orchestra", "orchestral", "symphony", "chamber", "opera", "baroque", "soundtrack", "score", "piano", "instrumental", "film score")
        ),
        BuiltInEqPreset(
            id = "acoustic",
            name = "Acoustic",
            gains10Db = listOf(2.0f, 1.5f, 1.0f, 0.5f, 1.0f, 1.5f, 2.0f, 2.5f, 2.0f, 1.5f),
            preampDb = -1.5f,
            genreAliases = listOf("acoustic", "folk", "singer-songwriter", "singer songwriter", "country", "americana", "bluegrass", "unplugged", "indie folk")
        ),
        BuiltInEqPreset(
            id = "metal",
            name = "Metal",
            gains10Db = listOf(4.0f, 3.5f, 1.5f, -1.5f, -2.5f, -1.0f, 2.0f, 3.5f, 4.0f, 4.5f),
            preampDb = -3.0f,
            genreAliases = listOf("metal", "heavy metal", "thrash", "death metal", "black metal", "metalcore", "nu metal", "doom", "power metal", "hardcore")
        ),
        BuiltInEqPreset(
            id = "vocal",
            name = "Vocal",
            gains10Db = listOf(-2.0f, -1.5f, -0.5f, 1.0f, 3.0f, 4.0f, 3.5f, 2.0f, 0.5f, -0.5f),
            preampDb = -2.0f,
            genreAliases = listOf("vocal", "a cappella", "acappella", "podcast", "audiobook", "spoken word", "speech", "lecture", "nasheed", "choir", "choral", "ballad")
        ),
        BuiltInEqPreset(
            id = "bass_boost",
            name = "Bass boost",
            gains10Db = listOf(6.0f, 5.5f, 4.0f, 2.0f, 0.5f, 0f, 0f, 0f, 0f, 0f),
            preampDb = -3.5f
        ),
        BuiltInEqPreset(
            id = "treble_boost",
            name = "Treble boost",
            gains10Db = listOf(0f, 0f, 0f, 0f, 0f, 0.5f, 2.0f, 4.0f, 5.5f, 6.0f),
            preampDb = -3.0f
        )
    )

    fun byId(id: String?): BuiltInEqPreset? =
        ALL.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) }

    fun byIdOrFlat(id: String?): BuiltInEqPreset = byId(id) ?: ALL.first()

    /**
     * Matches a raw (possibly multi-valued, e.g. "Alt Rock; Indie / Electronic") genre string
     * against built-in presets case-insensitively with alias support.
     * Falls back to [fallbackPresetId] (defaults to Flat) if nothing matches.
     */
    fun matchGenre(rawGenre: String?, fallbackPresetId: String = "flat"): BuiltInEqPreset {
        val fallback = byIdOrFlat(fallbackPresetId)
        val raw = rawGenre?.trim().orEmpty()
        if (raw.isBlank()) return fallback

        val tokens = raw.split(Regex("[,;/&|]+"))
            .map { it.trim().lowercase() }
            .filter { it.isNotBlank() }

        // Pass 1: exact alias or preset name match
        for (token in tokens) {
            for (preset in ALL) {
                if (preset.genreAliases.isEmpty()) continue
                if (preset.name.equals(token, ignoreCase = true) ||
                    preset.genreAliases.any { it.equals(token, ignoreCase = true) }
                ) {
                    return preset
                }
            }
        }

        // Pass 2: substring match (prefer longer alias matches first so "indie rock" beats "pop")
        val scoredAliases = ALL
            .filter { it.genreAliases.isNotEmpty() }
            .flatMap { p -> p.genreAliases.map { alias -> alias to p } }
            .sortedByDescending { it.first.length }

        for (token in tokens) {
            for ((alias, preset) in scoredAliases) {
                if (token.contains(alias)) {
                    return preset
                }
            }
        }
        return fallback
    }
}
