package com.example.demo.agent.api;

import com.example.demo.agent.api.dto.AgentChatRequest;
import com.example.demo.agent.api.dto.AgentChatResponse;
import com.example.demo.agent.api.dto.AgentStreamEvent;
import com.example.demo.agent.config.AgentProperties;
import com.example.demo.agent.core.AgentRunResult;
import com.example.demo.agent.core.ProductAgentService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.UUID;

@RestController
@RequestMapping("/api/agent")
public class AgentController {
    private final ProductAgentService productAgentService;
    private final AgentProperties agentProperties;
    private final ObjectMapper objectMapper;

    public AgentController(ProductAgentService productAgentService, AgentProperties agentProperties, ObjectMapper objectMapper) {
        this.productAgentService = productAgentService;
        this.agentProperties = agentProperties;
        this.objectMapper = objectMapper;
    }

    @PostMapping("/chat")
    public AgentChatResponse chat(@Valid @RequestBody AgentChatRequest request) {
        AgentRunResult result = productAgentService.chat(request);
        return new AgentChatResponse(resolveConversationId(request), result.answer());
    }

    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@Valid @RequestBody AgentChatRequest request) {
        SseEmitter emitter = new SseEmitter(agentProperties.sseTimeoutMs());
        Thread emitterThread = new Thread(() -> emitEvents(request, emitter), "agent-sse-emitter");
        emitterThread.start();
        return emitter;
    }

    private void emitEvents(AgentChatRequest request, SseEmitter emitter) {
        try {
            productAgentService.streamChat(request, event -> sendEventUnchecked(emitter, event));
            emitter.complete();
        } catch (Exception exception) {
            try {
                AgentStreamEvent error = AgentStreamEvent.error("Agent 流式响应失败：" + exception.getMessage());
                sendEvent(emitter, error);
            } catch (IOException ignored) {
                // The client may already be gone.
            }
            emitter.complete();
        }
    }

    private void sendEvent(SseEmitter emitter, AgentStreamEvent event) throws IOException {
        emitter.send(SseEmitter.event()
                .name(event.event())
                .data(objectMapper.writeValueAsString(event.data())));
    }

    private void sendEventUnchecked(SseEmitter emitter, AgentStreamEvent event) {
        try {
            sendEvent(emitter, event);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private String resolveConversationId(AgentChatRequest request) {
        if (request.conversationId() != null && !request.conversationId().isBlank()) {
            return request.conversationId();
        }
        return UUID.randomUUID().toString();
    }
}
