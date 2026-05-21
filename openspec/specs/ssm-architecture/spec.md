## ADDED Requirements

### Requirement: 后端采用标准 SSM 分层
系统 SHALL 采用标准 SSM 分层结构组织后端代码，Controller 只负责 HTTP 入参出参，Service 只负责业务编排和事务边界，Mapper 只负责数据库访问，Model/Entity 和 DTO SHALL 分离。

#### Scenario: 请求按 SSM 分层流转
- **WHEN** 客户端调用任意商品 HTTP API
- **THEN** 请求流转路径为 Controller -> Service -> Mapper -> 数据库，并且 Controller 不直接访问 Mapper 或数据库

#### Scenario: 业务逻辑不进入 Mapper
- **WHEN** 商品查询、修改、上架、下架需要业务判断
- **THEN** 判断逻辑位于 Service 层，Mapper 只执行 SQL 映射和数据读写

### Requirement: MyBatis Mapper 作为持久层入口
系统 SHALL 使用 MyBatis Mapper 接口作为商品持久层入口，并通过 XML 或注解 SQL 映射 `product` 表。

#### Scenario: Mapper 查询商品
- **WHEN** Service 需要按条件查询商品
- **THEN** Service 调用 ProductMapper，ProductMapper 返回 Entity 或持久化对象

#### Scenario: Mapper 修改商品
- **WHEN** Service 需要修改商品字段或上下架状态
- **THEN** Service 调用 ProductMapper 的 update 方法，并根据影响行数判断商品是否存在

### Requirement: 包结构体现 SSM 职责边界
系统 SHALL 使用明确包名表达分层职责，至少包含 controller、service、mapper、entity/model、dto、config 包。

#### Scenario: 新增业务代码
- **WHEN** 新增后端业务能力
- **THEN** 新代码放入对应 SSM 分层包，而不是混入同一个领域根包

#### Scenario: 配置和模型分离
- **WHEN** 增加 MyBatis、WebClient、Spring AI 或数据源配置
- **THEN** 配置类放入 config 包，业务模型和传输 DTO 放入各自模型包

### Requirement: 重构保持对外行为兼容
系统 SHALL 在 SSM 重构后保持现有 HTTP API 路径、请求体、响应体和数据库表结构兼容。

#### Scenario: 商品 API 重构后仍可调用
- **WHEN** SSM 重构完成后调用现有商品查询、详情、修改、上架、下架接口
- **THEN** 接口路径、请求参数、响应字段与重构前保持兼容

#### Scenario: Agent API 重构后仍可调用商品能力
- **WHEN** SSM 重构完成后调用 Agent chat 或 SSE 接口
- **THEN** Agent 仍能通过商品服务 API 完成查询、修改、上架、下架工具调用
