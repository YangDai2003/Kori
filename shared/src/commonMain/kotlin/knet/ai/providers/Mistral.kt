package knet.ai.providers

import ai.koog.prompt.executor.clients.mistralai.MistralAIModels
import ai.koog.prompt.llm.LLMProvider
import androidx.compose.runtime.Stable

@Stable
object Mistral {
    val mistralModelMap = MistralAIModels.models.associateBy { it.id }

    fun getModel(id: String) = mistralModelMap[id]
        ?: customLLModel(
            provider = LLMProvider.MistralAI,
            id = id,
            capabilities = defaultChatCapabilities
        )
}