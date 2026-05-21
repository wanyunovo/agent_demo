package com.example.demo.agent.core;

import com.example.demo.agent.api.dto.AgentStreamEvent;

import java.util.List;

public record AgentRunResult(String answer, List<AgentStreamEvent> events) {
}
