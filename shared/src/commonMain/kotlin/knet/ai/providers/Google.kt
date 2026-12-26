package knet.ai.providers

import ai.koog.prompt.executor.clients.google.GoogleModels
import ai.koog.prompt.llm.LLMProvider
import androidx.compose.runtime.Stable

@Stable
object Google {
    val googleModelMap = GoogleModels.models.associateBy { it.id }

    fun getModel(id: String) = googleModelMap[id]
        ?: customLLModel(
            provider = LLMProvider.Google,
            id = id,
            capabilities = defaultChatCapabilities
        )
}