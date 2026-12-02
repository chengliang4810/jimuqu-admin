# 后端依赖核查（2026-12-02）

本次检查以当前工作区 POM、已打包 JAR、Maven Central 元数据和上游源码为依据。表中“当前”指项目实际使用版本，“候选”指本次查询到的稳定发布版本，不表示已经完成升级或兼容性验证。排除 alpha、beta、M、RC、snapshot 等预发布版本。

初次核查更新了 AGENTS.md 中两处过期的 Solon 版本。随后按用户指示分批实施升级；下表保留核查时的版本快照，实施情况见文末，当前实际版本以根 POM 与 AGENTS.md 为准。

## 有稳定更新的直接依赖和构建工具

| 依赖 | 核查时版本 | 候选 | 调整或验证重点 |
|---|---|---|---|
| Hutool 5 BOM | 5.8.47 | 5.8.48 | 同系列补丁；日期、加解密及 HTTP 工具回归 |
| Lombok | 1.18.46 | 1.18.48 | 注解处理器与编译期依赖一致；JDK 21 全量重新编译 |
| MapStruct Plus | 1.4.3 | 1.5.4 | 处理器、运行时、object-convert 一起对齐；重新生成映射器 |
| MapStruct Plus Solon 插件 | 0.1.3 | 0.1.5 | 新插件自身仍声明 MapStruct Plus 1.4.3，不能假定插件更新会自动带入 1.5.4 |
| Jackson BOM | 2.21.5 | 2.23.0 | 保留统一 BOM；验证 MinIO、Redis codec、日期与 JSON 行为；本次不迁移 Jackson 3 |
| OkHttp | 5.3.2 | 5.5.1 | 由 MinIO 等组件间接使用，验证上传、下载和连接释放 |
| MySQL Connector/J | 9.7.0 | 26.10.0 | 官方要求 MySQL Server 8.4+；实际服务器版本尚未确认 |
| SQLite JDBC | 3.53.2.1 | 3.54.1.0 | JDBC、原生库加载、事务与建表回归 |
| Redisson | 3.52.0 | 4.8.0 | 已确认存在源码不兼容；详见下文 |
| Xbatis core / annotation / Solon 插件 | 1.10.7 | 1.10.15 | 三者对齐；验证分页、条件、数据权限与 DDL 行为 |
| Sa-Token BOM / snack4 | 1.45.0 | 1.46.0 | 插件与序列化扩展对齐；登录、客户端授权、权限与续期回归 |
| AutoTable Solon 插件 | 2.6.1 | 2.7.1 | 核心及 strategy-all 已有 2.7.2，但 Solon 插件没有同版发布；不要机械统一为 2.7.2 |
| MinIO | 9.0.3 | 9.0.4 | 上传、下载、预签名 URL、分片及错误处理回归 |
| AWS S3 SDK | 2.49.0 | 2.59.15 | 当前在 OSS 子模块硬编码；升级时移至根 POM，按实际依赖树检查 SDK 各模块一致性 |
| SMS4J Solon 插件 | 3.3.5 | 3.3.6 | 配置绑定、厂商参数和发送结果处理；单元测试应隔离真实短信发送 |
| ip2region | 3.3.7 | 3.3.8 | 数据库文件格式及检索结果回归 |
| therapi runtime-javadoc / scribe | 0.15.0 | 0.16.0 | 运行时和注解处理器一起更新；检查生成的注释元数据 |
| java-cron | 1.0.3 | 1.0.4 | 当前由 Solon 父 POM 管理；触发时间、时区和边界表达式回归 |
| maven-compiler-plugin | 3.14.1 | 3.16.0 | JDK 21 与注解处理器；不选 4.0.0-beta-5 |
| flatten-maven-plugin | 1.7.3 | 1.10.1 | revision 展开、reactor、发布 POM 与 profile 行为 |

版本来源：各 artifact 的 Maven Central `maven-metadata.xml`，例如 [Redisson](https://repo.maven.apache.org/maven2/org/redisson/redisson/maven-metadata.xml)、[Xbatis 插件](https://repo.maven.apache.org/maven2/cn/xbatis/xbatis-solon-plugin/maven-metadata.xml)、[AutoTable 插件](https://repo.maven.apache.org/maven2/org/dromara/autotable/auto-table-solon-plugin/maven-metadata.xml)、[MapStruct Plus](https://repo.maven.apache.org/maven2/io/github/linpeilie/mapstruct-plus/maven-metadata.xml)、[MapStruct Plus Solon 插件](https://repo.maven.apache.org/maven2/org/dromara/solon-plugins/mapstruct-plus-solon-plugin/maven-metadata.xml)。

## 未发现更新的稳定版

HikariCP 7.1.0、FastExcel 1.3.0、JustAuth 3.0.1（当前坐标 `io.github.windtool:JustAuth`）、x-file-storage 2.3.0、P6Spy 3.9.1、lombok-mapstruct-binding 0.2.0 均与本次查询到的稳定版一致。

Jakarta Mail API 最新稳定版仍为 2.1.5，Angus Jakarta Mail 最新稳定版仍为 2.0.5；2.2.0-M1 / 2.1.0-M1 属于预发布，不列入升级建议。

## 已确认的 API 迁移

### Redisson 4

[官方变更记录](https://github.com/redisson/redisson/blob/master/CHANGELOG.md)明确移除了旧节点 API，并更名脚本返回类型。本次也用 4.8.0 JAR 的公开签名核实了新接口。

- `jimuqu-modules/jimuqu-system/src/main/java/com/jimuqu/system/controller/CacheController.java` 使用 `org.redisson.api.Node` 和 `client.getNodesGroup()`。应迁移到 `org.redisson.api.redisnode.RedisNode`、`client.getRedisNodes(...)`。需要依据实际单机、集群、哨兵或主从模式选择 `RedisNodes` 类型，保留 INFO 与 COMMANDSTATS 数据格式。
- `jimuqu-modules/jimuqu-system/src/main/java/com/jimuqu/system/service/ScheduledJobInterceptor.java` 有 7 处 `RScript.ReturnType.INTEGER` 和 1 处 `MULTI`。4.x 对应 `LONG` 和 `LIST`。除了编译，应验证脚本结果的 Java 类型、服务端时钟、租约续期、分片认领、集群故障接管和幂等行为。
- 上次构建在缺失 `Node` 时首先失败，不能据此认为只有缓存监控一处需要修改。
- 应验证现存缓存值、codec、分布式锁及 Sa-Token Redisson 集成能否与升级前数据共存；编译通过不能覆盖这些运行时条件。

初次核查时保留 3.52.0；后续已升级为 4.8.0，并完成上述节点 API 与 8 处脚本返回类型迁移。

### MapStruct Plus

对比 1.4.3 与 1.5.4 的源码后，项目 `MapstructUtil` 使用的 `Converter.convert` 对象、列表、Map 重载及 `Converter(ConverterFactory)` 仍存在，未发现必须直接改写这些调用的证据。

但运行时来自 Solon 插件的传递依赖，而处理器使用根 POM 的 `mapstruct-plus.version`。只修改处理器属性不足以保证运行时同步升级。当前打包 JAR 证实运行时为 1.4.3；插件 0.1.5 的 POM 仍声明 1.4.3。应在根依赖管理中明确对齐，并重新生成和验证映射器，不能仅做增量编译。

来源：[插件 0.1.5 POM](https://repo.maven.apache.org/maven2/org/dromara/solon-plugins/mapstruct-plus-solon-plugin/0.1.5/mapstruct-plus-solon-plugin-0.1.5.pom)、[MapStruct Plus 发布记录](https://github.com/linpeilie/mapstruct-plus/releases)。

### Xbatis 与 AutoTable

Xbatis 插件 1.10.15 源码包含 `.mode(item.getMode())`，确认 DDL 模式向底层传播；不能把它视为当前 AutoTable 自定义元数据、数据源适配和 SQL 记录链路的等价替代。

AutoTable 插件 2.7.1 上游 `SolonDataSourceHandler` 已使用 Solon 4 的 `DynamicDs`、`DynamicDsKey` 和 `DynamicDataSource`，仓库中的同全限定名兼容类需要重新逐项比对。上游在多个动态数据源时记录警告并选择第一个，本地也选择第一个但没有该警告；不能仅凭这一差异断言其数据源选择语义不兼容。升级时应核实本地覆盖是否仍有必要，再通过数据源切换测试决定是否移除。

这两组升级需在隔离数据源上验证空库、已有表、索引、幂等、MySQL 与 SQLite；本次未执行任何 DDL 或更改数据库。

源码证据：[Xbatis 插件 1.10.15 sources](https://repo.maven.apache.org/maven2/cn/xbatis/xbatis-solon-plugin/1.10.15/xbatis-solon-plugin-1.10.15-sources.jar)、[AutoTable 插件 2.7.1 sources](https://repo.maven.apache.org/maven2/org/dromara/autotable/auto-table-solon-plugin/2.7.1/auto-table-solon-plugin-2.7.1-sources.jar)。

### MySQL Connector/J

26.10.0 是正式 GA 版本，采用新版本编号，不应仅凭数字认为它是不存在的“26 代数据库”。但官方明确要求服务端 MySQL 8.4 及以上，因此不能在未知生产数据库版本时直接替换。

来源：[26.10.0 官方说明](https://dev.mysql.com/doc/relnotes/connector-j/en/news-26-10-0.html)。

## 建议顺序与验证边界

先处理工具库和构建工具补丁升级；再分别处理 MapStruct Plus、Redisson、Xbatis/AutoTable，以及依赖数据库服务端版本的 JDBC 升级。每批独立构建和验证，避免把生成代码、缓存数据和表结构变化合并成一次难以定位的升级。

初次核查只验证了候选版本和关键 API；后续实施以实际构建及测试为准，不把版本号变化当作兼容性验证，也不将本次工作视为完整漏洞审计。

## 升级实施（2026-12-03）

首轮除 MySQL Connector/J 外，上表候选写入根 POM；远端合并后的兼容性修正见下文。AWS SDK 使用根 BOM；MapStruct Plus 的插件、处理器与运行时明确对齐；移除已被 AutoTable 2.7.1 上游覆盖的本地 `SolonDataSourceHandler`。

MySQL 握手确认本机现有服务为 8.0.43，低于 Connector/J 26.10.0 官方要求的 8.4，因此保留 9.7.0。没有升级数据库服务端。

Sa-Token 1.46 还包含初次核查时尚未确认的运行时变化：

- 显式设置 `allow-login-id-colon: true`，保留现有 `userType:userId` 标识。
- `SaTokenDaoForRedisson` 改为显式传入原有客户端 codec，避免默认改用 StringCodec 后无法读取历史缓存。
- 通过 `META-INF/satoken/sa-json-type.list` 精确允许 `LoginUser`、`RoleDTO`、`PostDTO`。新测试同时验证会话往返与未登记类型的拒绝，不关闭全局类型检查。
- 修正配置注释中残留的 Snack3 描述为实际使用的 Snack4。

真实 HTTP 验证发现 FeatHttp 4.1.1 在 `Upgrade: h2c` 且无正文时创建无限长输入流。新增前置过滤器恢复空正文，并缓存空 `bodyNew`；不改变 WebSocket、有 Content-Length 正文或分块正文。该处理覆盖空表单解析、日志读取与异常响应，未通过强制测试客户端使用 HTTP/1.1 来规避问题。

最终使用 JDK 21、独立数据库 `dependency_upgrade_final` 和 Redis 键前缀执行 `mvn -B -ntp -Pdev -Dsolon.env=test -DskipTests=false -DforkCount=0 clean verify`：25 个 Maven 模块全部成功，144 个测试类、419 项测试全部通过，无失败、错误或跳过。

覆盖 MapStruct 实际转换、Redisson 节点选择与任务锁、双 JVM 集群租约与接管、Sa-Token 会话 codec/类型检查，以及认证、安全、RBAC、配置消息和资源监控的真实 HTTP 契约。SQLite 验证建表、旧表增加列、数据和唯一索引保留、重复执行不产生 DDL；已有临时 MySQL 库升级前后 388 行列与索引元数据完全一致，不等同于验证所有数据库属性。

最终 JAR 核对 Solon 4.2.0、官方管理的 FeatHttp 服务端 4.1.1、Redisson 4.8.0、Sa-Token 1.46.0、Xbatis 1.10.15、AutoTable 2.7.1、MapStruct Plus 1.5.4、Jackson 2.23.0 和 AWS SDK 2.59.15 均已生效。文档站构建成功（40 页），`git diff --check` 通过。

本次未执行前端完整栈、生产部署或真实第三方短信、邮件、社交授权及远程 S3/MinIO 服务验证，也不将这些测试当作完整安全审计。文档中的旧技术基线已同步；源码注释中的 Snack3 已修正为 Snack4，残留 SmartHTTP 容器描述已修正为通用容器描述。未提交或推送本轮工作。

验证环境说明：采用临时 MySQL 8.0.43（13317）和 Redis（16317），后续手工运行补齐仓库完整栈脚本中的 `JIMU_REDIS_*`、JustAuth 和 OSS 环境变量别名，并增加 Redis 地址断言。初期缺少这些别名的手工试跑不能作为完全隔离环境的证据；最终结果仅采用补齐配置后的验证。

## 远端合并修正（2026-12-03）

合入 `80d8ee9ed` 及此前三个远端提交，保留 Fory JSON 迁移、Sa-Token 嵌套 Map 类型处理、Windows HTTP 传输修复和新增兼容测试。Sa-Token 自身仍使用 Snack4，不等同于应用 JSON 序列化实现。

MinIO 修正为 8.6.0：远端新增的离线签名测试覆盖真实 x-file-storage 适配器，证明其仍调用 9.x 已移除的 `io.minio.http.Method`。首轮 419 项测试没有覆盖该调用，不能据其成功断言 MinIO 9.0.4 兼容。上文首轮 JAR 版本与测试统计保留为历史记录，不是合并后交付版本。

保留远端依赖管理和修正后的 Maven 编译器属性名；在此基础上更新 Solon、MapStruct Plus、Jackson、OkHttp、SQLite、Xbatis、AWS SDK 等版本。缓存节点监控兼容所有既有测试，空正文过滤器额外保留 WebSocket 输入流。工作区原有 JustAuth 迁移、登录事件重构等改动不属于本次提交。

仅保留本次待提交内容后，使用全新隔离库 `dependency_upgrade_delivery` 和独立 Redis 键前缀执行同样的 `clean verify`：25 个模块成功，153 个测试类、455 项测试全部通过，无失败、错误或跳过。文档站使用远端锁文件重新安装并构建成功（40 页），暂存区 `git diff --check` 通过。

最终 JAR 额外确认 Fory 1.7.7、MinIO 8.6.0、AWS S3 2.59.15、MapStruct Plus 1.5.4；AutoTable 保留远端插件 2.7.1 / core 2.7.2 的明确依赖管理，并通过 SQLite 迁移和 MySQL 集成测试。JustAuth 保留远端 2.0.0，工作区原有 3.0.1 迁移单独恢复、不随本次提交发布。Windows 容器关闭阶段有 `AsynchronousCloseException` 输出，但发生在 BUILD SUCCESS 后，不属于测试失败；本次未扩展到容器关闭日志治理。
