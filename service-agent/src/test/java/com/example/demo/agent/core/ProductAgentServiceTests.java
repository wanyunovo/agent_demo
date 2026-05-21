package com.example.demo.agent.core;

import com.example.demo.agent.api.dto.AgentChatRequest;
import com.example.demo.agent.api.dto.AgentStreamEvent;
import com.example.demo.agent.client.dto.ProductListResponse;
import com.example.demo.agent.client.dto.ProductResponse;
import com.example.demo.agent.config.AgentProperties;
import com.example.demo.agent.model.QwenAction;
import com.example.demo.agent.model.QwenModelClient;
import com.example.demo.agent.tools.ProductTools;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ProductAgentServiceTests {
    @Test
    void streamChatEmitsModelDeltasAndDoneAnswer() {
        ProductTools productTools = mock(ProductTools.class);
        QwenModelClient qwenModelClient = mock(QwenModelClient.class);
        ProductAgentService service = new ProductAgentService(
                new AgentConversationService(),
                productTools,
                new AgentProperties(true, 60000),
                qwenModelClient
        );
        String message = "帮我查询上架商品";
        ProductListResponse toolResult = new ProductListResponse(List.of(product()), 1, 20, 1);

        when(qwenModelClient.classifyProductAction(message))
                .thenReturn(new QwenAction("query_products", null, null, null, "ON_SHELF", null, null, null, null));
        when(productTools.queryProducts(null, null, "ON_SHELF")).thenReturn(toolResult);
        when(qwenModelClient.streamSummarizeToolResult(eq(message), eq(toolResult), any()))
                .thenAnswer(invocation -> {
                    @SuppressWarnings("unchecked")
                    Consumer<String> consumer = invocation.getArgument(2, Consumer.class);
                    consumer.accept("查询到");
                    consumer.accept("1个商品");
                    return "查询到1个商品";
                });

        List<AgentStreamEvent> events = new ArrayList<>();
        service.streamChat(new AgentChatRequest("test-conversation", message), events::add);

        assertThat(events).extracting(AgentStreamEvent::event)
                .containsExactly("message", "tool_call", "message", "message", "done");
        assertThat(((AgentStreamEvent.Delta) events.get(2).data()).delta()).isEqualTo("查询到");
        assertThat(((AgentStreamEvent.Delta) events.get(3).data()).delta()).isEqualTo("1个商品");
        assertThat(((AgentStreamEvent.Answer) events.get(4).data()).answer()).isEqualTo("查询到1个商品");
    }

    private ProductResponse product() {
        return new ProductResponse(
                1L,
                "P1001",
                "演示手机",
                "支持 Agent 查询和修改的演示商品",
                new BigDecimal("1999.00"),
                100,
                "ON_SHELF",
                LocalDateTime.parse("2026-05-21T10:17:23")
        );
    }
}
