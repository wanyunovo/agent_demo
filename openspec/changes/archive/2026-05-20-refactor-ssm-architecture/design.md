## Context

当前后端是在快速 demo 基础上演进出来的结构：商品相关类集中在 `product` 包下，`ProductRepository` 直接使用 `JdbcClient` 执行 SQL；Agent 模块已经有 api/core/tools/client/config 的初步分层。现在需要把后端重构成更标准的 SSM 架构，便于后续扩展商品业务、拆分微服务和维护 Mapper SQL。

这里的 SSM 按当前 Spring Boot 项目语境理解为：

- Spring：Bean 管理、事务、配置、业务 Service。
- Spring MVC：Controller 暴露 HTTP API。
- MyBatis：Mapper 作为持久层入口，负责 SQL 映射。

## Goals / Non-Goals

**Goals:**

- 商品服务改成 Controller -> Service -> Mapper -> Database 的标准路径。
- 使用 MyBatis Mapper 替代当前 `JdbcClient` Repository。
- 拆分 Entity/Model 和 DTO，避免持久化对象直接暴露给 HTTP 层。
- 保持现有 API、数据库表、初始化数据、Agent 调用方式兼容。
- 保持 Agent 通过 HTTP client 调商品服务，不直接依赖商品 Mapper。

**Non-Goals:**

- 不改变商品业务范围，不新增订单、库存流水、审计等表。
- 不改变前端/API 调用路径。
- 不在本次重构中拆成多 Maven module 或多 Spring Boot 应用。
- 不强制引入复杂统一返回体，除非实现时已有明确必要。

## Decisions

### SSM 包结构

采用按业务域 + 标准分层的结构，优先保持可读性：

```text
com.example.demo
  product
    controller
      ProductController
    service
      ProductService
      impl.ProductServiceImpl
    mapper
      ProductMapper
    entity
      ProductEntity
      ProductStatus
    dto
      ProductUpdateRequest
      ProductResponse
      ProductListResponse
    exception
      ProductNotFoundException
  agent
    api
    core
    tools
    client
    config
  common
    exception
      GlobalExceptionHandler
```

理由：按业务域收拢可避免大型项目中 controller/service/mapper 顶层包过度膨胀，同时每个域内仍保持标准 SSM 层次。

### MyBatis 数据访问

引入 `mybatis-spring-boot-starter`，使用 `ProductMapper` 取代 `ProductRepository`。SQL 可以采用 XML 或注解方式。为了 demo 易读和便于排查 SQL，优先使用 XML：

```text
src/main/resources/mapper/ProductMapper.xml
```

配置：

```properties
mybatis.mapper-locations=classpath*:mapper/**/*.xml
mybatis.configuration.map-underscore-to-camel-case=true
```

理由：XML 对动态查询条件更清晰，也更接近传统 SSM 项目习惯。

### Service 边界

`ProductService` 定义接口，`ProductServiceImpl` 实现业务逻辑和事务边界：

- 查询：组装查询条件，调用 Mapper。
- 修改：校验商品是否存在，调用 Mapper 更新，返回最新 DTO。
- 上下架：只改 status，商品不存在时抛出业务异常。

Controller 只处理 HTTP 注解、参数校验、调用 Service、返回 DTO。

### Agent 兼容

Agent 继续通过 `ProductServiceClient` 访问 `/api/products`。商品内部重构为 MyBatis 后，Agent 的工具层不应直接引用 `ProductMapper` 或 `ProductEntity`。

理由：Agent 服务未来可能拆成独立微服务，HTTP API 是更稳定的边界。

## Risks / Trade-offs

- [Risk] 包路径迁移会导致 import 大量变化 -> Mitigation: 先迁移商品域，再调整 Agent 引用和测试。
- [Risk] MyBatis XML 字段映射错误导致接口返回空字段 -> Mitigation: 开启驼峰映射，并用接口验证覆盖查询、修改、上下架。
- [Risk] 重构时误改 API 行为 -> Mitigation: 保持 `demo-requests.http` 请求不变，重构后逐条验证。
- [Risk] 当前 H2 初始化 SQL 与 MyBatis 查询不一致 -> Mitigation: 保持 `product` 表字段不变，Mapper SQL 直接映射现有字段。

## Migration Plan

1. 添加 MyBatis 依赖和配置。
2. 创建标准 SSM 包结构。
3. 将商品模型拆分为 Entity、DTO、Status。
4. 新增 ProductMapper 和 XML SQL。
5. 将 ProductRepository 逻辑迁移到 ProductServiceImpl + ProductMapper。
6. 移动 ProductController 到 controller 包并调整引用。
7. 调整 Agent 中对商品 DTO 的 import，保持 HTTP 调用不变。
8. 删除旧 ProductRepository。
9. 运行 `mvn test`，并用 demo 请求验证商品 API 和 Agent API。

## Open Questions

- 是否要求包结构使用传统横向顶层包 `controller/service/mapper/entity/dto`，还是接受当前设计的“业务域内 SSM 分层”？
- Mapper SQL 是否必须全部 XML 化，还是允许简单查询使用注解？
