package com.example.demo.agent.core;

import com.example.demo.agent.api.dto.AgentChatRequest;
import com.example.demo.agent.api.dto.AgentStreamEvent;
import com.example.demo.agent.config.AgentProperties;
import com.example.demo.agent.client.dto.ProductListResponse;
import com.example.demo.agent.client.dto.ProductResponse;
import com.example.demo.agent.model.QwenAction;
import com.example.demo.agent.model.QwenModelClient;
import com.example.demo.agent.tools.ProductTools;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class ProductAgentService {
    private static final Pattern ID_PATTERN = Pattern.compile("(?:id|ID|编号|商品)\\s*[:：#]?\\s*(\\d+)");
    private static final Pattern CODE_PATTERN = Pattern.compile("P\\d{4,}", Pattern.CASE_INSENSITIVE);

    private final AgentConversationService conversationService;
    private final ProductTools productTools;
    private final AgentProperties agentProperties;
    private final QwenModelClient qwenModelClient;

    public ProductAgentService(
            AgentConversationService conversationService,
            ProductTools productTools,
            AgentProperties agentProperties,
            QwenModelClient qwenModelClient
    ) {
        this.conversationService = conversationService;
        this.productTools = productTools;
        this.agentProperties = agentProperties;
        this.qwenModelClient = qwenModelClient;
    }

    public AgentRunResult chat(AgentChatRequest request) {
        conversationService.append(request.conversationId(), "user", request.message());
        try {
            AgentRunResult result = agentProperties.modelEnabled() ? runWithQwen(request.message()) : runRuleBasedDemo(request.message());
            conversationService.append(request.conversationId(), "assistant", result.answer());
            return result;
        } catch (WebClientResponseException exception) {
            String answer = "商品服务调用失败：" + exception.getStatusCode() + "，请检查商品是否存在或参数是否合法。";
            return new AgentRunResult(answer, List.of(AgentStreamEvent.error(answer), AgentStreamEvent.done(answer)));
        } catch (RuntimeException exception) {
            String answer = "Agent 处理失败：" + exception.getMessage();
            return new AgentRunResult(answer, List.of(AgentStreamEvent.error(answer), AgentStreamEvent.done(answer)));
        }
    }

    public void streamChat(AgentChatRequest request, Consumer<AgentStreamEvent> eventConsumer) {
        conversationService.append(request.conversationId(), "user", request.message());
        AgentRunResult result = agentProperties.modelEnabled()
                ? runWithQwenStream(request.message(), eventConsumer)
                : runRuleBasedDemoStream(request.message(), eventConsumer);
        conversationService.append(request.conversationId(), "assistant", result.answer());
    }

    private AgentRunResult runWithQwen(String message) {
        List<AgentStreamEvent> events = new ArrayList<>();
        events.add(AgentStreamEvent.message("正在调用千问识别商品操作意图..."));
        QwenAction action = qwenModelClient.classifyProductAction(message);
        return executeAction(message, action, events, true, null);
    }

    private AgentRunResult runWithQwenStream(String message, Consumer<AgentStreamEvent> eventConsumer) {
        List<AgentStreamEvent> events = new ArrayList<>();
        emit(events, eventConsumer, AgentStreamEvent.message("正在调用千问识别商品操作意图..."));
        QwenAction action = qwenModelClient.classifyProductAction(message);
        return executeAction(message, action, events, true, eventConsumer);
    }

    private AgentRunResult runRuleBasedDemoStream(String message, Consumer<AgentStreamEvent> eventConsumer) {
        AgentRunResult result = runRuleBasedDemo(message);
        result.events().forEach(eventConsumer);
        return result;
    }

    private AgentRunResult runRuleBasedDemo(String message) {
        String normalized = message.toLowerCase(Locale.ROOT);
        List<AgentStreamEvent> events = new ArrayList<>();
        events.add(AgentStreamEvent.message("正在分析商品操作意图..."));

        if (!isProductScope(normalized)) {
            String answer = "当前 demo 只支持商品查询、修改、上架、下架。";
            events.add(AgentStreamEvent.done(answer));
            return new AgentRunResult(answer, events);
        }

        boolean queryIntent = containsAny(normalized, "查询", "查找", "查看", "搜索", "find", "query", "search");

        if (!queryIntent && containsAny(normalized, "下架", "delist", "off_shelf")) {
            Long id = resolveProductId(message, events);
            if (id == null) {
                return missingIdentity(events);
            }
            events.add(AgentStreamEvent.toolCall("delistProduct", new IdArgument(id)));
            ProductResponse product = productTools.delistProduct(id);
            String answer = "已下架商品：" + formatProduct(product);
            events.add(AgentStreamEvent.done(answer));
            return new AgentRunResult(answer, events);
        }

        if (!queryIntent && containsAny(normalized, "上架", "list", "on_shelf")) {
            Long id = resolveProductId(message, events);
            if (id == null) {
                return missingIdentity(events);
            }
            events.add(AgentStreamEvent.toolCall("listProduct", new IdArgument(id)));
            ProductResponse product = productTools.listProduct(id);
            String answer = "已上架商品：" + formatProduct(product);
            events.add(AgentStreamEvent.done(answer));
            return new AgentRunResult(answer, events);
        }

        if (!queryIntent && containsAny(normalized, "修改", "更新", "改价", "库存")) {
            Long id = resolveProductId(message, events);
            if (id == null) {
                return missingIdentity(events);
            }
            ProductResponse current = productTools.getProduct(id);
            BigDecimal price = extractPrice(message, current.price());
            Integer stockQuantity = extractStock(message, current.stockQuantity());
            events.add(AgentStreamEvent.toolCall("updateProduct", new UpdateArgument(id, current.name(), price, stockQuantity)));
            ProductResponse product = productTools.updateProduct(
                    id,
                    current.name(),
                    current.description(),
                    price,
                    stockQuantity
            );
            String answer = "已修改商品：" + formatProduct(product);
            events.add(AgentStreamEvent.done(answer));
            return new AgentRunResult(answer, events);
        }

        String status = null;
        if (containsAny(normalized, "上架", "on_shelf")) {
            status = "ON_SHELF";
        } else if (containsAny(normalized, "下架", "off_shelf")) {
            status = "OFF_SHELF";
        }
        String productCode = extractProductCode(message);
        String keyword = productCode == null && status == null ? extractKeyword(message) : null;
        events.add(AgentStreamEvent.toolCall("queryProducts", new QueryArgument(keyword, productCode, status)));
        ProductListResponse products = productTools.queryProducts(keyword, productCode, status);
        String answer = summarizeProducts(products);
        events.add(AgentStreamEvent.done(answer));
        return new AgentRunResult(answer, events);
    }

    private AgentRunResult executeAction(
            String message,
            QwenAction action,
            List<AgentStreamEvent> events,
            boolean summarizeWithModel,
            Consumer<AgentStreamEvent> eventConsumer
    ) {
        String actionName = action.action() == null ? "unsupported" : action.action();
        Object toolResult;
        switch (actionName) {
            case "query_products" -> {
                emit(events, eventConsumer, AgentStreamEvent.toolCall("queryProducts", new QueryArgument(action.keyword(), action.productCode(), action.status())));
                toolResult = productTools.queryProducts(action.keyword(), action.productCode(), normalizeStatus(action.status()));
            }
            case "get_product" -> {
                Long id = resolveActionProductId(action, events, eventConsumer);
                if (id == null) {
                    return missingIdentity(events, eventConsumer);
                }
                emit(events, eventConsumer, AgentStreamEvent.toolCall("getProduct", new IdArgument(id)));
                toolResult = productTools.getProduct(id);
            }
            case "update_product" -> {
                Long id = resolveActionProductId(action, events, eventConsumer);
                if (id == null) {
                    return missingIdentity(events, eventConsumer);
                }
                ProductResponse current = productTools.getProduct(id);
                BigDecimal price = action.price() == null ? current.price() : action.price();
                Integer stockQuantity = action.stockQuantity() == null ? current.stockQuantity() : action.stockQuantity();
                String name = isBlank(action.name()) ? current.name() : action.name();
                String description = action.description() == null ? current.description() : action.description();
                emit(events, eventConsumer, AgentStreamEvent.toolCall("updateProduct", new UpdateArgument(id, name, price, stockQuantity)));
                toolResult = productTools.updateProduct(id, name, description, price, stockQuantity);
            }
            case "list_product" -> {
                Long id = resolveActionProductId(action, events, eventConsumer);
                if (id == null) {
                    return missingIdentity(events, eventConsumer);
                }
                emit(events, eventConsumer, AgentStreamEvent.toolCall("listProduct", new IdArgument(id)));
                toolResult = productTools.listProduct(id);
            }
            case "delist_product" -> {
                Long id = resolveActionProductId(action, events, eventConsumer);
                if (id == null) {
                    return missingIdentity(events, eventConsumer);
                }
                emit(events, eventConsumer, AgentStreamEvent.toolCall("delistProduct", new IdArgument(id)));
                toolResult = productTools.delistProduct(id);
            }
            default -> {
                String answer = "当前 demo 只支持商品查询、修改、上架、下架。";
                emit(events, eventConsumer, AgentStreamEvent.done(answer));
                return new AgentRunResult(answer, events);
            }
        }
        String answer;
        if (summarizeWithModel && eventConsumer != null) {
            answer = qwenModelClient.streamSummarizeToolResult(message, toolResult, delta ->
                    emit(events, eventConsumer, AgentStreamEvent.message(delta)));
        } else {
            answer = summarizeWithModel ? qwenModelClient.summarizeToolResult(message, toolResult) : summarizeToolResult(toolResult);
        }
        emit(events, eventConsumer, AgentStreamEvent.done(answer));
        return new AgentRunResult(answer, events);
    }

    private boolean isProductScope(String normalized) {
        return containsAny(normalized, "商品", "product", "p100", "上架", "下架", "库存", "价格", "查询", "修改", "更新");
    }

    private boolean containsAny(String text, String... candidates) {
        for (String candidate : candidates) {
            if (text.contains(candidate.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private Long resolveProductId(String message, List<AgentStreamEvent> events) {
        Matcher idMatcher = ID_PATTERN.matcher(message);
        if (idMatcher.find()) {
            return Long.parseLong(idMatcher.group(1));
        }
        String productCode = extractProductCode(message);
        if (productCode == null) {
            return null;
        }
        events.add(AgentStreamEvent.toolCall("queryProducts", new QueryArgument(null, productCode, null)));
        ProductListResponse response = productTools.queryProducts(null, productCode, null);
        if (response.items().isEmpty()) {
            return null;
        }
        return response.items().get(0).id();
    }

    private String extractProductCode(String message) {
        Matcher matcher = CODE_PATTERN.matcher(message);
        return matcher.find() ? matcher.group().toUpperCase(Locale.ROOT) : null;
    }

    private String extractKeyword(String message) {
        String cleaned = message
                .replace("帮我", "")
                .replace("请", "")
                .replace("查询", "")
                .replace("查找", "")
                .replace("查看", "")
                .replace("商品", "")
                .replace("上架", "")
                .replace("下架", "")
                .replace("的", "")
                .trim();
        return cleaned.isBlank() ? null : cleaned;
    }

    private BigDecimal extractPrice(String message, BigDecimal fallback) {
        Matcher matcher = Pattern.compile("(?:价格|改价|price)\\D*(\\d+(?:\\.\\d+)?)").matcher(message);
        return matcher.find() ? new BigDecimal(matcher.group(1)) : fallback;
    }

    private Integer extractStock(String message, Integer fallback) {
        Matcher matcher = Pattern.compile("(?:库存|stock)\\D*(\\d+)").matcher(message);
        return matcher.find() ? Integer.parseInt(matcher.group(1)) : fallback;
    }

    private AgentRunResult missingIdentity(List<AgentStreamEvent> events) {
        return missingIdentity(events, null);
    }

    private AgentRunResult missingIdentity(List<AgentStreamEvent> events, Consumer<AgentStreamEvent> eventConsumer) {
        String answer = "写操作需要明确的商品 id 或商品编码，例如：上架商品 P1002。";
        emit(events, eventConsumer, AgentStreamEvent.done(answer));
        return new AgentRunResult(answer, events);
    }

    private Long resolveActionProductId(QwenAction action, List<AgentStreamEvent> events, Consumer<AgentStreamEvent> eventConsumer) {
        if (action.id() != null) {
            return action.id();
        }
        if (isBlank(action.productCode())) {
            return null;
        }
        emit(events, eventConsumer, AgentStreamEvent.toolCall("queryProducts", new QueryArgument(null, action.productCode(), null)));
        ProductListResponse response = productTools.queryProducts(null, action.productCode(), null);
        if (response.items().isEmpty()) {
            return null;
        }
        return response.items().get(0).id();
    }

    private String normalizeStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        String normalized = status.trim().toUpperCase(Locale.ROOT);
        if ("ON_SHELF".equals(normalized) || "OFF_SHELF".equals(normalized)) {
            return normalized;
        }
        return null;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private void emit(List<AgentStreamEvent> events, Consumer<AgentStreamEvent> eventConsumer, AgentStreamEvent event) {
        events.add(event);
        if (eventConsumer != null) {
            eventConsumer.accept(event);
        }
    }

    private String summarizeToolResult(Object toolResult) {
        if (toolResult instanceof ProductListResponse products) {
            return summarizeProducts(products);
        }
        if (toolResult instanceof ProductResponse product) {
            return formatProduct(product);
        }
        return String.valueOf(toolResult);
    }

    private String summarizeProducts(ProductListResponse products) {
        if (products.items().isEmpty()) {
            return "没有查询到匹配的商品。";
        }
        StringBuilder builder = new StringBuilder("查询到 ").append(products.total()).append(" 个商品：");
        products.items().forEach(product -> builder.append("\n- ").append(formatProduct(product)));
        return builder.toString();
    }

    private String formatProduct(ProductResponse product) {
        return "%s(%s)，价格 %s，库存 %d，状态 %s".formatted(
                product.name(),
                product.productCode(),
                product.price(),
                product.stockQuantity(),
                product.status()
        );
    }

    private record IdArgument(Long id) {
    }

    private record QueryArgument(String keyword, String productCode, String status) {
    }

    private record UpdateArgument(Long id, String name, BigDecimal price, Integer stockQuantity) {
    }
}
