package knet.ai.providers

import ai.koog.prompt.executor.clients.deepseek.DeepSeekModels
import ai.koog.prompt.llm.LLMProvider
import androidx.compose.runtime.Stable

@Stable
object DeepSeek {
    val deepSeekModelMap = DeepSeekModels.models.associateBy { it.id }

    fun getModel(id: String) = deepSeekModelMap[id]
        ?: customLLModel(
            provider = LLMProvider.DeepSeek,
            id = id,
            capabilities = defaultChatCapabilities
        )
}