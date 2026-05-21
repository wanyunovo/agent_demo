package com.example.demo.agent.model;

import com.example.demo.agent.config.QwenProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QwenModelClientTests {
    private final QwenModelClient client = new QwenModelClient(
            new QwenProperties("test-key", "http://localhost", "qwen3.6-plus"),
            new ObjectMapper(),
            WebClient.builder()
    );

    @Test
    void extractsDeltaContentsFromOpenAiCompatibleChunks() {
        String chunk = """
                data: {"choices":[{"delta":{"content":"为你"}}]}
                data: {"choices":[{"delta":{"content":"查询"}}]}
                data: {"choices":[{"delta":{}}]}
                data: [DONE]
                """;

        assertThat(client.extractDeltaContents(chunk)).containsExactly("为你", "查询");
    }

    @Test
    void rejectsMalformedChunkJson() {
        assertThatThrownBy(() -> client.extractDeltaContents("data: {not-json}"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("千问流式响应不是合法 JSON");
    }
}
