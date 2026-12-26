package knet.ai.providers

import ai.koog.prompt.executor.clients.dashscope.DashscopeModels
import ai.koog.prompt.llm.LLMProvider
import androidx.compose.runtime.Stable

@Stable
object Alibaba {
    val alibabaModelMap = DashscopeModels.models.associateBy { it.id }

    fun getModel(id: String) = alibabaModelMap[id]
        ?: customLLModel(
            provider = LLMProvider.Alibaba,
            id = id,
            capabilities = defaultChatCapabilities
        )
}