package org.yangdai.kori

import knet.ai.AI
import kotlin.test.Test
import kotlin.test.assertEquals

class AIBaseUrlNormalizationTest {

    @Test
    fun stripsVersionAndEndpointSuffixes() {
        assertEquals(
            "https://api.siliconflow.cn",
            AI.normalizeOpenAIBaseUrl("https://api.siliconflow.cn/v1")
        )
        assertEquals(
            "https://api.siliconflow.cn",
            AI.normalizeOpenAIBaseUrl("https://api.siliconflow.cn/v1/")
        )
        assertEquals(
            "https://api.siliconflow.cn",
            AI.normalizeOpenAIBaseUrl("https://api.siliconflow.cn")
        )
        assertEquals(
            "https://api.siliconflow.cn",
            AI.normalizeOpenAIBaseUrl("https://api.siliconflow.cn/v1/chat/completions")
        )
        assertEquals(
            "http://127.0.0.1:1234",
            AI.normalizeOpenAIBaseUrl("http://127.0.0.1:1234/v1")
        )
        assertEquals(
            "https://api.openai.com",
            AI.normalizeOpenAIBaseUrl("  https://api.openai.com/v1/  ")
        )
    }
}
