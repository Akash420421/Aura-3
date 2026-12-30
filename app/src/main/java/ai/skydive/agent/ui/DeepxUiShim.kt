package ai.skydive.agent.ui

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Lightweight status data model mirroring deepx-jarvis TaskProgress.kt for OverlayService. */
data class CompanionStatus(
    val label: String = "",
    val percent: Int? = null,
    val isDeepTask: Boolean = false
)

private val _companionStatus = MutableStateFlow<CompanionStatus?>(null)
internal val companionStatus: StateFlow<CompanionStatus?> = _companionStatus.asStateFlow()
