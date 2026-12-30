package ai.skydive.agent

/**
 * Compatibility BuildConfig object for the embedded deepx-jarvis backend.
 * Keeps deepx-jarvis code intact without colliding with ai.antigem.BuildConfig.
 */
object BuildConfig {
    const val ENABLE_SCREEN_CONTROL: Boolean = true
    const val ALLOW_DYNAMIC_SO_DOWNLOAD: Boolean = true
    const val VERSION_NAME: String = "1.0.0"
}
