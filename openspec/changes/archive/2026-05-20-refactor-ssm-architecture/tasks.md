## 1. 依赖与配置

- [x] 1.1 添加 MyBatis Spring Boot Starter 依赖，并保留现有 Web、Validation、WebClient、Spring AI、MySQL/H2 依赖。
- [x] 1.2 添加 MyBatis 配置，包括 mapper XML 扫描路径和下划线转驼峰映射。
- [x] 1.3 确认 `schema.sql`、`data.sql` 和 H2/MySQL 配置在 SSM 重构后仍可启动。

## 2. 商品服务 SSM 包结构

- [x] 2.1 创建 `product.controller`、`product.service`、`product.service.impl`、`product.mapper`、`product.entity`、`product.dto`、`product.exception` 包。
- [x] 2.2 将商品 Controller 移动到 `product.controller`。
- [x] 2.3 将商品业务接口和实现拆分为 `ProductService` 与 `ProductServiceImpl`。
- [x] 2.4 将商品持久化模型移动或重命名为 `ProductEntity`，并保留 `ProductStatus`。
- [x] 2.5 将商品异常移动到 `product.exception`，并保证 not-found 响应不变。

## 3. MyBatis Mapper 迁移

- [x] 3.1 新增 `ProductMapper` 接口，定义查询列表、计数、按 id 查询、修改商品、修改状态方法。
- [x] 3.2 新增 `src/main/resources/mapper/ProductMapper.xml`，迁移原 `JdbcClient` SQL。
- [x] 3.3 在 Service 层使用 ProductMapper 替代 ProductRepository。
- [x] 3.4 删除旧 `ProductRepository`，确保 Controller 和 Agent 不再引用直接 JDBC Repository。

## 4. DTO 与层间边界

- [x] 4.1 保持 HTTP 请求/响应 DTO 字段与当前 API 兼容。
- [x] 4.2 在 Service 层完成 Entity -> DTO 转换，Controller 不直接暴露 Entity。
- [x] 4.3 确认 Mapper 只返回 Entity 或基础计数，不返回 HTTP DTO。

## 5. Agent 兼容性调整

- [x] 5.1 调整 Agent 中商品 DTO、异常或包路径引用，适配商品 SSM 包结构。
- [x] 5.2 确认 `ProductServiceClient` 仍通过 `/api/products` HTTP API 调用商品服务。
- [x] 5.3 确认 Agent 工具不引用 ProductMapper 或 ProductEntity。

## 6. 验证

- [x] 6.1 运行 `mvn test`，确保 Spring 上下文和编译通过。
- [x] 6.2 使用 demo 请求验证商品查询、详情、修改、上架、下架接口。
- [x] 6.3 使用 demo 请求验证 Agent chat 可以继续查询商品。
- [x] 6.4 使用 demo 请求验证 Agent SSE 仍返回 message、tool_call、done 事件。
- [x] 6.5 检查 OpenSpec 规格中要求的 SSM 分层路径已经落地。
