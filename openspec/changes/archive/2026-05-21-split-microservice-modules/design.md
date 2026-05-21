## Context

当前项目是单模块 Spring Boot 应用，商品模块和 Agent 模块在包结构上已经分离，但仍在同一个进程内启动。Agent 通过 `ProductServiceClient` 使用 HTTP 调用本应用中的 `/api/products/**`，从代码边界上模拟了服务间调用，但还不是标准微服务工程结构。

本次重构目标是把项目调整为标准 Maven 父子模块结构：

```text
demo
├── pom.xml                 父工程，统一版本和 dependencyManagement
├── service-product
│   ├── pom.xml
│   └── src/main/...
└── service-agent
    ├── pom.xml
    └── src/main/...
```

`service-product` 负责商品业务和数据库访问，保留 Controller、Service、Mapper、Entity、DTO、Exception 的 SSM 分层。`service-agent` 负责 Agent API、意图识别、工具编排和商品服务客户端，不直接依赖商品 Mapper 或数据库。

## Goals / Non-Goals

**Goals:**

- 将单模块项目拆分为父 Maven 工程和两个独立 Spring Boot 微服务模块。
- `service-product` 可独立启动，暴露现有 `/api/products/**` 商品 API。
- `service-agent` 可独立启动，暴露现有 `/api/agent/**` Agent API。
- 两个服务均可注册到 Nacos。
- `service-agent` 使用 OpenFeign 调用 `service-product`，替代当前基于 base-url 的 `WebClient` 商品客户端。
- 商品服务继续使用 MyBatis + MySQL，并保留 SSM 分层。
- Agent 继续使用当前千问 JSON 意图识别 + Java 工具分发 + 结果总结机制。
- 保持接口路径、请求体和响应体尽量兼容现有 demo。

**Non-Goals:**

- 不在本次引入真实 Spring Cloud Gateway 模块。
- 不在本次改造数据库表结构。
- 不在本次把 Agent 切换成 Spring AI 原生 function calling/tool calling。
- 不在本次实现鉴权、审计、多租户、分布式事务或生产级可观测性。
- 不在本次拆出公共 API SDK 模块，除非实现时发现 DTO 复制成本明显影响编译和维护。

## Decisions

### Decision 1: 使用 Maven 父子模块承载微服务

根 `pom.xml` 改为父工程，统一 Java、Spring Boot、Spring Cloud、Spring Cloud Alibaba、MyBatis 等版本。`service-product` 和 `service-agent` 分别拥有自己的 `pom.xml`、启动类和配置文件。

理由：

- 两个微服务可以独立编译、独立启动。
- 版本管理集中在父工程，减少模块间依赖漂移。
- 符合 Java 微服务项目常见组织方式。

备选方案：

- 保持单模块，仅通过 profile 模拟服务拆分。该方案启动简单，但不能体现真实微服务边界。
- 使用 Gradle 多模块。当前项目已经使用 Maven，切换构建系统不必要。

### Decision 2: `service-product` 保留完整 SSM 分层

商品模块代码迁移到 `service-product`，保留：

```text
controller -> service -> service.impl -> mapper -> database
entity / dto / exception 独立分包
```

理由：

- 已有 SSM 重构结果可以直接迁移。
- 商品服务是唯一访问商品数据库的服务，边界清晰。
- Agent 不需要也不应该依赖商品内部 Mapper。

### Decision 3: `service-agent` 使用 OpenFeign 调用商品服务

将当前 `ProductServiceClient` 的 `WebClient` 实现调整为 OpenFeign 声明式客户端，例如：

```java
@FeignClient(name = "service-product", path = "/api/products")
public interface ProductServiceClient {
    @GetMapping
    ProductListResponse queryProducts(...);
}
```

理由：

- 用户明确允许使用 OpenFeign。
- Feign 更符合 Spring Cloud 微服务间 HTTP 调用习惯。
- 配合 Nacos 服务发现后，`service-agent` 不需要维护固定商品服务 base-url。

备选方案：

- 继续使用 WebClient + 服务发现负载均衡。该方案也可行，但对当前 demo 来说 Feign 更直观。
- 使用 RestTemplate。该方案已不推荐作为新实现首选。

### Decision 4: Nacos 作为服务注册发现中心

两个服务配置 `spring.application.name`，并启用 Nacos Discovery：

```text
service-product -> 注册为 service-product
service-agent   -> 注册为 service-agent
```

理由：

- 符合 Spring Cloud Alibaba 技术栈。
- 便于后续接入 Gateway、配置中心和更多业务服务。

本地开发可提供降级方案：如果不启动 Nacos，允许通过 profile 或配置切换成固定 URL 调用，避免 demo 无法运行。但默认微服务模式应以 Nacos + Feign 为主。

### Decision 5: DTO 复用先采用复制或最小共享

初始实现可以在 `service-agent` 内维护调用商品服务所需的客户端 DTO，避免引入第三个公共模块。若后续 DTO 复制变多，再新增 `common-api` 或 `product-api` 模块。

理由：

- 本次只有商品 demo，DTO 数量少。
- 避免过早抽象公共模块。
- 保持两个业务服务相对独立。

## Risks / Trade-offs

- [Risk] 多模块迁移容易出现包名、启动类、资源路径或 Mapper XML 扫描错误 → Mitigation: 分阶段迁移，先保证 `service-product` 独立启动和 `mvn test` 通过，再迁移 Agent。
- [Risk] Nacos 本地未启动会导致 Feign 无法发现 `service-product` → Mitigation: 文档明确启动 Nacos；必要时提供 local profile 固定 URL 兜底。
- [Risk] DTO 在两个服务间复制导致后续不一致 → Mitigation: 当前 demo 接受复制；当接口数量增加时再抽取公共 API 模块。
- [Risk] 根工程改为父 POM 后原单体启动命令失效 → Mitigation: 更新文档，明确使用 `mvn -pl service-product spring-boot:run` 和 `mvn -pl service-agent spring-boot:run`。
- [Risk] 当前项目已有文档仍描述单体 demo → Mitigation: 本次任务包含更新架构分析文档和接口测试说明。

## Migration Plan

1. 调整 Maven 根工程为父 POM，添加 `modules`。
2. 创建 `service-product` 和 `service-agent` 子模块。
3. 迁移商品相关 Java 代码、Mapper XML、`schema.sql`、`data.sql`、数据库配置到 `service-product`。
4. 迁移 Agent 相关 Java 代码、千问配置、SSE 配置到 `service-agent`。
5. 为两个服务分别添加启动类和 `application.yml`/`application.properties`。
6. 引入 Spring Cloud、Spring Cloud Alibaba Nacos、OpenFeign 依赖和版本管理。
7. 将 Agent 商品客户端改为 OpenFeign client。
8. 调整测试和 demo 请求文档。
9. 分别验证 `service-product` 商品接口、`service-agent` Agent 接口、Feign 调用和 SSE 响应。

回滚策略：保留变更前 Git commit；如微服务拆分失败，可回退到归档前单体结构。

## Open Questions

- 本地开发是否强制依赖 Nacos，还是提供 `local` profile 固定 URL 兜底？
- 是否需要立即新增 Gateway 模块，还是只在文档中保留 Gateway 路由设计？
- 是否需要抽取公共 DTO/API 模块，还是先保持两个服务各自维护 DTO？
