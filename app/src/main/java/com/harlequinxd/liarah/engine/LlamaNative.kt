package com.harlequinxd.liarah.engine

/** Receives streamed UTF-8 pieces from native code. Return false to stop generating. */
fun interface TokenCallback {
    fun onToken(bytes: ByteArray): Boolean
}

/** Raw JNI bindings to liarah_jni.cpp. Use [LlamaEngine] instead of calling these directly. */
object LlamaNative {
    init {
        System.loadLibrary("liarah")
    }

    external fun init(nativeLibDir: String)
    external fun load(path: String, nCtx: Int, nThreads: Int): Boolean
    external fun unload()
    external fun contextSize(): Int
    external fun modelDescription(): ByteArray
    external fun formatChat(roles: Array<ByteArray>, contents: Array<ByteArray>, addAssistant: Boolean): ByteArray?
    external fun countTokens(text: ByteArray): Int
    external fun stop()
    external fun clearSeq(seq: Int)
    external fun generate(
        seq: Int,
        prompt: ByteArray,
        maxTokens: Int,
        temp: Float,
        topP: Float,
        minP: Float,
        topK: Int,
        repeatPenalty: Float,
        presencePenalty: Float,
        dryMultiplier: Float,
        callback: TokenCallback,
    ): Int
}
