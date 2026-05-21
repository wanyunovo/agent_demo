## MODIFIED Requirements

### Requirement: 包结构体现 SSM 职责边界
系统 SHALL 在微服务模块内使用明确包名表达分层职责；`service-product` 至少包含 controller、service、service.impl、mapper、entity/model、dto、exception、config 包，`service-agent` 至少包含 api、core、tools、client、model、dto、config 包。

#### Scenario: 新增商品业务代码
- **WHEN** 在 `service-product` 新增商品业务能力
- **THEN** 新代码放入对应 SSM 分层包，而不是混入同一个领域根包

#### Scenario: 新增 Agent 业务代码
- **WHEN** 在 `service-agent` 新增 Agent 编排、工具或远程调用能力
- **THEN** 新代码放入 Agent 对应分层包，并且不放入 `service-product` 的内部 SSM 包

#### Scenario: 配置和模型分离
- **WHEN** 增加 MyBatis、OpenFeign、Nacos、WebClient、千问或数据源配置
- **THEN** 配置类放入各微服务自己的 config 包，业务模型和传输 DTO 放入各自模型包

### Requirement: 重构保持对外行为兼容
系统 SHALL 在拆分为 `service-agent` 和 `service-product` 微服务后保持现有 HTTP API 路径、请求体、响应体和数据库表结构兼容。

#### Scenario: 商品 API 拆分后仍可调用
- **WHEN** 微服务拆分完成后调用现有商品查询、详情、修改、上架、下架接口
- **THEN** `service-product` 的接口路径、请求参数、响应字段与拆分前保持兼容

#### Scenario: Agent API 拆分后仍可调用商品能力
- **WHEN** 微服务拆分完成后调用 Agent chat 或 SSE 接口
- **THEN** `service-agent` 仍能通过 `service-product` 商品服务 API 完成查询、修改、上架、下架工具调用
