package ai.skydive.agent.brain

/**
 * Loads the verified read-only Google Maven liblitertlm_jni.so extract on demand.
 */
internal object NativeRuntimeLoader {
    fun loadDownloaded(path: String) {
        System.load(path)
    }
}
