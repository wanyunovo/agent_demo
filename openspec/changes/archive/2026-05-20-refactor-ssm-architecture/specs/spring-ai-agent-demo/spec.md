## ADDED Requirements

### Requirement: Agent 服务适配 SSM 商品服务边界
Agent 服务 SHALL 继续通过商品 HTTP API 调用商品能力，不直接依赖商品 Mapper 或数据库层。

#### Scenario: Agent 查询商品
- **WHEN** Agent 工具需要查询商品
- **THEN** Agent 通过 ProductServiceClient 调用 `/api/products`，而不是直接调用 ProductMapper

#### Scenario: Agent 执行商品写操作
- **WHEN** Agent 工具需要修改、上架或下架商品
- **THEN** Agent 通过 ProductServiceClient 调用商品 HTTP API，并保持工具返回结果与重构前兼容

### Requirement: Agent 模块保持独立分层
Agent 服务 SHALL 保持 api、core、tools、client、config 分层结构，并避免与商品 SSM 内部层产生反向耦合。

#### Scenario: 商品服务内部重构
- **WHEN** 商品服务从 JDBC Repository 重构为 MyBatis Mapper
- **THEN** Agent 模块无需引用商品 Mapper 或 Entity，只需要保持 HTTP DTO 兼容
