package com.example.demo.agent.core;

import org.springframework.stereotype.Component;

@Component
public class AgentPromptFactory {
    public String systemPrompt() {
        return """
                你是商品服务 demo 的业务 Agent。
                你只能处理商品查询、商品详情查看、商品修改、商品上架、商品下架。
                写操作必须先确认明确的商品 id 或商品编码。
                调用工具后，用中文简洁总结结果。
                如果用户提出非商品范围请求，说明当前 demo 只支持商品查询、修改、上架、下架。
                """;
    }
}
