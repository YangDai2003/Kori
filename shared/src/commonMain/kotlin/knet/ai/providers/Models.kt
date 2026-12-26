package knet.ai.providers

import ai.koog.prompt.llm.LLMCapability
import ai.koog.prompt.llm.LLMProvider
import ai.koog.prompt.llm.LLModel

/**
 * Capabilities assumed for user-specified model IDs that are not part of the built-in
 * Koog model registry. Every text chat model is expected to support plain completion,
 * temperature.
 */
internal val defaultChatCapabilities: List<LLMCapability> = listOf(
    LLMCapability.Completion,
    LLMCapability.Temperature,
    LLMCapability.Tools,
    LLMCapability.ToolChoice
)

/**
 * Capabilities for models served through an OpenAI-compatible chat completions endpoint.
 * Only the chat completions endpoint is advertised so Koog does not try the Responses API,
 * which most third-party compatible servers (SiliconFlow, LM Studio, vLLM, ...) do not implement.
 */
internal val openAICompatibleCapabilities: List<LLMCapability> =
    defaultChatCapabilities + LLMCapability.OpenAIEndpoint.Completions

internal fun customLLModel(
    provider: LLMProvider,
    id: String,
    capabilities: List<LLMCapability> = defaultChatCapabilities
): LLModel = LLModel(
    provider = provider,
    id = id,
    capabilities = capabilities
)
