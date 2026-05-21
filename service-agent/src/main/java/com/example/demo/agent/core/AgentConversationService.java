package com.example.demo.agent.core;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AgentConversationService {
    private final Map<String, List<String>> messages = new ConcurrentHashMap<>();

    public void append(String conversationId, String role, String message) {
        if (conversationId == null || conversationId.isBlank()) {
            return;
        }
        messages.computeIfAbsent(conversationId, ignored -> new ArrayList<>())
                .add(role + ": " + message);
    }
}
