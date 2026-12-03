# certilearn-server

CertiLearn 后端服务。Spring Boot 3.5 + Java 21 + MyBatis-Plus + MySQL。

## 运行

```bash
# 需要 JDK 21；若本机默认 java 不是 21，显式指定
export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home

mvn spring-boot:run
```

- 服务端口：`8080`
- 统一前缀：`/api`
- 接口文档：http://localhost:8080/api/swagger-ui.html

## 配置

| 文件 | 用途 |
| --- | --- |
| `application.yml` | 公共配置（端口、MyBatis-Plus、Jackson、springdoc） |
| `application-dev.yml` | 开发环境（本地 MySQL / Redis） |
| `application-prod.yml` | 生产环境（全部走环境变量） |
| `application-local.yml` | 本地私有配置，已被 `.gitignore` 忽略，用于覆盖账号密码等 |

## 包结构（模块化单体，按业务领域划分）

```
com.certilearn
├── CertiLearnApplication.java   启动类
├── common/                      跨业务复用的基础能力（统一响应、异常、工具）
├── security/                    认证与授权
├── exam/                        考试体系
├── teaching/                    教学体系
├── product/                     商品与购物车
├── order/                       订单、支付、退款
├── learning/                    课程权益与学习记录
└── system/                      后台账号与 RBAC
```

每个业务模块内部分层：

| 目录 | 职责 |
| --- | --- |
| `controller` | 接收 HTTP 请求，参数校验，调用 service |
| `service` | 业务逻辑（接口 + 实现） |
| `mapper` | 数据库访问（MyBatis-Plus Mapper） |
| `entity` | 数据库实体，与表一一对应 |
| `dto` | 接收前端请求参数 |
| `vo` | 返回给前端的数据 |
| `enums` | 业务枚举 |

约定：

- `common` 只放真正跨业务复用的能力，不要当成"不知道放哪就放这"的垃圾桶。
- 模块之间通过 service 接口调用，不要直接访问对方的 mapper。
- 跨模块共用的实体转换、常量，放在各自模块内，不做跨模块共享 entity。

## 依赖

- Spring Boot 3.5.16
- MyBatis-Plus 3.5.19（`mybatis-plus-spring-boot3-starter` + `mybatis-plus-jsqlparser`）
- MySQL Connector/J（由 Spring Boot 管理版本）
- springdoc-openapi 2.10.1
- Lombok

认证方案（Sa-Token / Spring Security + JWT）尚未引入，接入时在 `security` 模块补全。
