## Purpose
定义项目拆分为父 Maven 工程和两个独立 Spring Boot 微服务后的模块边界、服务发现和远程调用方式。

## Requirements

### Requirement: 项目采用父子 Maven 微服务模块结构
系统 SHALL 将当前单模块 Spring Boot 项目重构为父 Maven 工程，并包含 `service-agent` 和 `service-product` 两个独立子模块。

#### Scenario: 父工程声明子模块
- **WHEN** 开发者查看根目录 `pom.xml`
- **THEN** 根工程声明 `service-agent` 和 `service-product` 模块，并统一管理项目公共版本

#### Scenario: 子模块可独立构建
- **WHEN** 开发者执行 Maven 子模块构建命令
- **THEN** `service-agent` 和 `service-product` 都可以作为独立模块完成编译和测试

### Requirement: 商品服务作为独立 Spring Boot 微服务
`service-product` SHALL 是独立 Spring Boot 应用，负责商品查询、修改、上架、下架 API 和商品数据库访问。

#### Scenario: 商品服务独立启动
- **WHEN** 开发者启动 `service-product`
- **THEN** 服务以独立进程启动，并暴露 `/api/products/**` 商品接口

#### Scenario: 商品服务独占商品数据库访问
- **WHEN** 系统需要访问 `product` 表
- **THEN** 只有 `service-product` 通过 MyBatis Mapper 访问数据库

### Requirement: Agent 服务作为独立 Spring Boot 微服务
`service-agent` SHALL 是独立 Spring Boot 应用，负责 Agent 对话接口、SSE 接口、意图识别、工具编排和商品服务远程调用。

#### Scenario: Agent 服务独立启动
- **WHEN** 开发者启动 `service-agent`
- **THEN** 服务以独立进程启动，并暴露 `/api/agent/**` Agent 接口

#### Scenario: Agent 服务不访问商品数据库
- **WHEN** Agent 需要查询、修改、上架或下架商品
- **THEN** Agent 服务通过远程商品服务接口完成操作，而不是直接访问商品 Mapper 或数据库

### Requirement: 微服务注册到 Nacos
`service-agent` 和 `service-product` SHALL 支持注册到 Nacos 服务发现中心。

#### Scenario: 服务注册
- **WHEN** Nacos 可用且两个微服务启动
- **THEN** Nacos 服务列表中存在 `service-agent` 和 `service-product`

#### Scenario: 服务名用于远程调用
- **WHEN** `service-agent` 调用商品服务
- **THEN** 调用目标使用 `service-product` 服务名进行发现，而不是硬编码商品服务主机地址

### Requirement: Agent 使用 OpenFeign 调用商品服务
`service-agent` SHALL 使用 OpenFeign 声明式客户端调用 `service-product` 的商品 API。

#### Scenario: Feign 查询商品
- **WHEN** Agent 工具需要查询商品
- **THEN** OpenFeign client 调用 `service-product` 的 `GET /api/products` 接口并返回商品列表

#### Scenario: Feign 执行商品写操作
- **WHEN** Agent 工具需要修改、上架或下架商品
- **THEN** OpenFeign client 调用 `service-product` 的对应商品写接口，并把响应返回给 Agent 编排层

### Requirement: 微服务拆分保持对外 API 兼容
系统 SHALL 在拆分为微服务后保持现有商品 API 和 Agent API 的路径、请求体和响应体兼容。

#### Scenario: 商品 API 兼容
- **WHEN** 客户端调用拆分前已支持的商品查询、详情、修改、上架或下架接口
- **THEN** `service-product` 返回与拆分前兼容的响应结构

#### Scenario: Agent API 兼容
- **WHEN** 客户端调用拆分前已支持的 Agent chat 或 Agent SSE 接口
- **THEN** `service-agent` 返回与拆分前兼容的响应结构和事件类型
