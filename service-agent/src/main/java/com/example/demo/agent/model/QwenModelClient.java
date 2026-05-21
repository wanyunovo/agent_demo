package com.example.demo.agent.model;

import com.example.demo.agent.config.QwenProperties;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

@Component
public class QwenModelClient {
    private final QwenProperties properties;
    private final ObjectMapper objectMapper;
    private final WebClient webClient;

    public QwenModelClient(QwenProperties properties, ObjectMapper objectMapper, WebClient.Builder builder) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.webClient = builder.baseUrl(properties.baseUrl()).build();
    }

    public QwenAction classifyProductAction(String userMessage) {
        String prompt = """
                你是商品管理 Agent 的意图识别器。只返回 JSON，不要 Markdown。
                支持 action:
                - query_products: 查询商品列表
                - get_product: 查询商品详情
                - update_product: 修改商品
                - list_product: 上架商品
                - delist_product: 下架商品
                - unsupported: 非商品管理请求

                JSON 字段:
                action, id, productCode, keyword, status, name, description, price, stockQuantity

                规则:
                1. 上架状态用 ON_SHELF，下架状态用 OFF_SHELF。
                2. 写操作必须提取 id 或 productCode；无法提取则对应字段为 null。
                3. 不确定字段填 null。
                4. 用户说“查询上架商品”时 action=query_products,status=ON_SHELF,keyword=null。

                用户消息：
                """ + userMessage;
        String content = chat(List.of(
                new ChatMessage("system", "你只输出可解析 JSON。"),
                new ChatMessage("user", prompt)
        ));
        try {
            return objectMapper.readValue(extractJson(content), QwenAction.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("千问意图识别结果不是合法 JSON: " + content, exception);
        }
    }

    public String summarizeToolResult(String userMessage, Object toolResult) {
        return chat(summaryMessages(userMessage, toolResult));
    }

    public String streamSummarizeToolResult(String userMessage, Object toolResult, Consumer<String> deltaConsumer) {
        return streamChat(summaryMessages(userMessage, toolResult), deltaConsumer);
    }

    private List<ChatMessage> summaryMessages(String userMessage, Object toolResult) {
        String toolJson;
        try {
            toolJson = objectMapper.writeValueAsString(toolResult);
        } catch (JsonProcessingException exception) {
            toolJson = String.valueOf(toolResult);
        }
        return List.of(
                new ChatMessage("system", "你是商品管理助手。根据工具结果用中文简洁回答用户，不要编造工具结果之外的信息。"),
                new ChatMessage("user", "用户问题：" + userMessage + "\n工具结果：" + toolJson)
        );
    }

    private String chat(List<ChatMessage> messages) {
        ChatRequest request = new ChatRequest(properties.model(), messages, 0.1, null);
        ChatResponse response = webClient.post()
                .uri("/chat/completions")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + properties.apiKey())
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(request)
                .retrieve()
                .bodyToMono(ChatResponse.class)
                .block();
        if (response == null || response.choices() == null || response.choices().isEmpty()) {
            throw new IllegalStateException("千问没有返回有效结果");
        }
        return response.choices().get(0).message().content();
    }

    private String streamChat(List<ChatMessage> messages, Consumer<String> deltaConsumer) {
        ChatRequest request = new ChatRequest(properties.model(), messages, 0.1, true);
        StringBuilder answer = new StringBuilder();
        webClient.post()
                .uri("/chat/completions")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + properties.apiKey())
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_EVENT_STREAM)
                .bodyValue(request)
                .retrieve()
                .bodyToFlux(String.class)
                .doOnNext(chunk -> {
                    for (String delta : extractDeltaContents(chunk)) {
                        answer.append(delta);
                        deltaConsumer.accept(delta);
                    }
                })
                .blockLast();
        if (answer.isEmpty()) {
            throw new IllegalStateException("千问流式响应没有返回有效文本");
        }
        return answer.toString();
    }

    List<String> extractDeltaContents(String chunk) {
        List<String> deltas = new ArrayList<>();
        for (String line : chunk.split("\\R")) {
            String data = line.trim();
            if (data.isEmpty()) {
                continue;
            }
            if (data.startsWith("data:")) {
                data = data.substring("data:".length()).trim();
            }
            if (data.isEmpty() || "[DONE]".equals(data)) {
                continue;
            }
            try {
                JsonNode root = objectMapper.readTree(data);
                JsonNode error = root.path("error");
                if (!error.isMissingNode() && !error.isNull()) {
                    String message = error.path("message").asText("千问流式响应返回错误");
                    throw new IllegalStateException(message);
                }
                JsonNode choices = root.path("choices");
                if (!choices.isArray() || choices.isEmpty()) {
                    continue;
                }
                JsonNode content = choices.get(0).path("delta").path("content");
                if (content.isTextual() && !content.asText().isEmpty()) {
                    deltas.add(content.asText());
                }
            } catch (JsonProcessingException exception) {
                throw new IllegalStateException("千问流式响应不是合法 JSON: " + data, exception);
            }
        }
        return deltas;
    }

    private String extractJson(String content) throws JsonProcessingException {
        String cleaned = content.trim();
        if (cleaned.startsWith("```")) {
            cleaned = cleaned.replaceFirst("^```(?:json)?", "").replaceFirst("```$", "").trim();
        }
        int start = cleaned.indexOf('{');
        int end = cleaned.lastIndexOf('}');
        if (start >= 0 && end > start) {
            cleaned = cleaned.substring(start, end + 1);
        }
        JsonNode jsonNode = objectMapper.readTree(cleaned);
        return objectMapper.writeValueAsString(jsonNode);
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private record ChatRequest(String model, List<ChatMessage> messages, double temperature, Boolean stream) {
    }

    private record ChatMessage(String role, String content) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ChatResponse(List<Choice> choices) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Choice(ChatMessage message) {
    }
}
