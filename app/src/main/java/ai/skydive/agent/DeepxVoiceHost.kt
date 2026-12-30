package ai.skydive.agent

import android.content.Context
import ai.skydive.agent.agent.PhoneAgentBackend
import ai.skydive.agent.voice.VoiceAssistantEngine

/**
 * Process-scoped holder replacing deepx-jarvis's standalone SkydiveApplication.
 * Allows Aura-3's AntiGemApplication to stay untouched while sharing one
 * PhoneAgentBackend and VoiceAssistantEngine instance across Voice UI & services.
 */
object DeepxVoiceHost {
    private val lock = Any()

    @Volatile
    private var backendInstance: PhoneAgentBackend? = null

    @Volatile
    private var engineInstance: VoiceAssistantEngine? = null

    fun getOrCreateSharedVoice(context: Context): Pair<PhoneAgentBackend, VoiceAssistantEngine> {
        val existingB = backendInstance
        val existingE = engineInstance
        if (existingB != null && existingE != null) return existingB to existingE
        val appCtx = context.applicationContext
        return synchronized(lock) {
            val b = backendInstance ?: PhoneAgentBackend(appCtx).also { backendInstance = it }
            val e = engineInstance ?: VoiceAssistantEngine(appCtx, b).also { engineInstance = it }
            b to e
        }
    }

    fun endJarvisSession() {
        val voice = synchronized(lock) {
            backendInstance = null
            engineInstance.also { engineInstance = null }
        }
        runCatching { voice?.endLiveCall() }
        runCatching { voice?.destroy() }
    }

    fun clearSharedEngineIfSame(target: VoiceAssistantEngine) {
        synchronized(lock) {
            if (engineInstance === target) {
                engineInstance = null
            }
        }
    }
}
