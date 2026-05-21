## ADDED Requirements

### Requirement: 商品服务使用 SSM 持久层
商品服务 SHALL 将当前直接 JDBC Repository 数据访问迁移为 MyBatis Mapper 数据访问，并保持商品查询、修改、上架、下架 API 行为不变。

#### Scenario: 商品查询经过 Mapper
- **WHEN** 客户端调用商品列表或详情查询接口
- **THEN** ProductService 调用 ProductMapper 获取数据，并返回与重构前兼容的响应

#### Scenario: 商品修改经过 Mapper
- **WHEN** 客户端调用商品修改、上架或下架接口
- **THEN** ProductService 调用 ProductMapper 执行更新，并在商品不存在时返回 not-found 响应

### Requirement: 商品对象分离 Entity 和 DTO
商品服务 SHALL 将数据库 Entity 与 HTTP DTO 分离，避免 Controller 直接暴露持久化对象。

#### Scenario: Controller 返回 DTO
- **WHEN** Controller 返回商品查询、详情、修改或上下架结果
- **THEN** 响应对象使用 DTO，而不是 Mapper Entity

#### Scenario: Mapper 返回 Entity
- **WHEN** Mapper 查询数据库
- **THEN** Mapper 返回与 `product` 表字段对应的 Entity
