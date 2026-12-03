package com.micon.domain.settings

/**
 * How fast the app speaks. [rate] is the value for the text-to-speech
 * engine: 1.0 is its normal speed, 0.5 is half speed.
 */
enum class SpeechSpeed(val rate: Float, val label: String) {
    VERY_SLOW(0.6f, "Very slow"),
    SLOW(0.8f, "Slow"),
    NORMAL(1.0f, "Normal"),
    FAST(1.2f, "Fast"),
    ;

    companion object {
        val DEFAULT = NORMAL

        /** The speed that was saved under [name]. Unknown or missing names give the default. */
        fun fromName(name: String?): SpeechSpeed = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}
