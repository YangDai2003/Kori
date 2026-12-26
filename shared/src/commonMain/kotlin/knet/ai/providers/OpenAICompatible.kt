package knet.ai.providers

import ai.koog.prompt.llm.LLMProvider
import androidx.compose.runtime.Stable

/**
 * Generic provider for any OpenAI-compatible API (SiliconFlow, OpenRouter, vLLM, Dify, ...).
 * Requests are sent through Koog's [ai.koog.prompt.executor.clients.openai.OpenAILLMClient],
 * so the model's provider must be [LLMProvider.OpenAI] internally; this object is only used as
 * the settings/UI identity.
 */
@Stable
data object OpenAICompatible : LLMProvider("openai_compatible", "OpenAI Compatible")
