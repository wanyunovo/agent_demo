## ADDED Requirements

### Requirement: 商品表支持 demo 商品操作
系统 SHALL 使用单张 `product` 表支撑 demo 商品域，并且表结构 SHALL 保持简单，只覆盖商品查询、修改、上架、下架所需字段，不引入额外商品表。

#### Scenario: 初始化商品表
- **WHEN** 创建 demo 数据库结构
- **THEN** `product` 表存在，并包含 id、商品编码、商品名称、商品描述、价格、库存数量、上下架状态、创建时间、更新时间字段

#### Scenario: 商品状态支持上下架流程
- **WHEN** 商品被上架或下架
- **THEN** 商品状态被保存为 `ON_SHELF` 或 `OFF_SHELF`

### Requirement: 商品查询 API 返回过滤后的商品数据
商品服务 SHALL 提供 HTTP API，支持按 id、商品编码、名称关键字、上下架状态查询商品。

#### Scenario: 查询商品列表
- **WHEN** 客户端携带可选过滤条件查询商品列表
- **THEN** 服务返回匹配商品的 id、商品编码、商品名称、价格、库存数量、上下架状态、更新时间

#### Scenario: 查询单个商品
- **WHEN** 客户端按 id 查询商品
- **THEN** 服务返回商品详情，或在商品不存在时返回 not-found 响应

### Requirement: 商品修改 API 更新可编辑字段
商品服务 SHALL 提供 HTTP API，用于修改商品名称、商品描述、价格、库存数量。

#### Scenario: 成功修改商品
- **WHEN** 客户端为已存在商品提交合法的可编辑字段
- **THEN** 服务持久化修改并返回更新后的商品

#### Scenario: 拒绝非法修改
- **WHEN** 客户端提交非法价格或非法库存数量
- **THEN** 服务返回参数校验错误

### Requirement: 商品上下架 API 修改商品状态
商品服务 SHALL 提供 HTTP API，用于上架和下架商品。

#### Scenario: 上架商品
- **WHEN** 客户端请求上架一个已存在商品
- **THEN** 服务将商品状态修改为 `ON_SHELF` 并返回更新后的商品

#### Scenario: 下架商品
- **WHEN** 客户端请求下架一个已存在商品
- **THEN** 服务将商品状态修改为 `OFF_SHELF` 并返回更新后的商品
