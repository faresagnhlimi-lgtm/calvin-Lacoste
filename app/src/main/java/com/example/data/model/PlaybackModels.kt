package com.example.data.model

enum class ThemeMode {
    DARK,
    LIGHT,
    SYSTEM
}

enum class AppThemePack(val isPremium: Boolean) {
    VIOLET_CORE(isPremium = false),
    MIDNIGHT_AURORA(isPremium = false),
    OCEAN_SAPPHIRE(isPremium = false),
    SUNSET_CORAL(isPremium = false),
    ROSE_VELVET(isPremium = true),
    SOLAR_AMBER(isPremium = true),
    CRIMSON_NEBULA(isPremium = true)
}

enum class AppLanguage(val tag: String) {
    SYSTEM(""),
    ENGLISH("en"),
    ARABIC("ar")
}

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

sealed interface SleepTimerMode {
    data object Off : SleepTimerMode
    data object EndOfTrack : SleepTimerMode
    data class Countdown(val remainingSeconds: Long) : SleepTimerMode
}

data class EqualizerBandUi(
    val index: Short,
    val centerFreqHz: Int,
    val levelMb: Short,
    val minLevelMb: Short,
    val maxLevelMb: Short
) {
    val label: String
        get() = if (centerFreqHz >= 1000) {
            val khz = centerFreqHz / 1000f
            if (khz % 1f == 0f) "${khz.toInt()}k" else String.format(java.util.Locale.US, "%.1fk", khz)
        } else {
            "${centerFreqHz}"
        }
}

data class EqualizerUiState(
    val isSupported: Boolean = false,
    val isAttached: Boolean = false,
    val isEnabled: Boolean = false,
    val bands: List<EqualizerBandUi> = emptyList(),
    val presets: List<String> = emptyList(),
    val selectedPresetIndex: Int = -1,
    val bassBoostStrength: Int = 0, // 0..1000
    val virtualizerStrength: Int = 0 // 0..1000
)

data class PlaybackUiState(
    val isConnected: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val currentQueueIndex: Int = -1,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val playbackSpeed: Float = 1.0f,
    val sleepTimer: SleepTimerMode = SleepTimerMode.Off,
    val audioSessionId: Int = 0,
    val errorMessage: String? = null
)

data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val themePack: AppThemePack = AppThemePack.VIOLET_CORE,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val lastSpeed: Float = 1.0f,
    val lastShuffle: Boolean = false,
    val lastRepeat: RepeatMode = RepeatMode.OFF
)

data class BillingPlanInfo(
    val productId: String,
    val title: String,
    val formattedPrice: String,
    val billingPeriod: String
)

enum class BillingStoreStatus {
    CONNECTING,
    READY,
    PRODUCTS_UNAVAILABLE,
    BILLING_UNAVAILABLE,
    ERROR
}

data class BillingUiState(
    val status: BillingStoreStatus = BillingStoreStatus.CONNECTING,
    val isPremium: Boolean = false,
    val isProcessingPurchase: Boolean = false,
    val monthlyPlan: BillingPlanInfo? = null,
    val yearlyPlan: BillingPlanInfo? = null,
    val message: String? = null
)
