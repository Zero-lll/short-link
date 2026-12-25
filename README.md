# LinkScope 短链路由与访问分析

LinkScope 提供短链创建、HTTP 302 重定向和访问统计。系统按分组管理链接，访客请求却只携带域名和短码。**如何在不知道分组键的情况下定位短链？** 服务优先查 Redis。需要回源时，先用完整短链查到 `gid`，再按 `gid` 定位业务分表，避免逐表查找。

[系统架构](#系统架构) · [技术选型](#技术选型) · [项目结构](#项目结构) · [创建时序](#短链创建) · [分表路由](#分表路由) · [跳转流程](#跳转与缓存) · [统计链路](#访问统计链路) · [验证结果](#本版本的改动与验证) · [本地启动](#构建与启动)

本仓库基于 [nageoffer/shortlink](https://gitee.com/nageoffer/shortlink) 二次开发，沿用上游的短码生成、分片、缓存和统计消费。主要改动包括[有效期校验与错误传递](docs/expiry.md)、[到期提醒与控制台重构](https://github.com/Zero-lll/short-link/commit/7dbf587a179303d102ef253fb7ace0efc6e4a9d8)和[路由详情](console-vue/src/views/links/components/LinkDetails.vue)。

## 系统架构

下图展示仓库默认的**聚合部署**。管理请求和短链访问走不同入口，只有管理请求经过网关。端口取自仓库配置，可在部署时覆盖。

```mermaid
flowchart TB
    UI["Vue 3 控制台"] -->|管理 API| GW["Gateway · 8000"]
    Nacos["Nacos"] -. 服务发现 .-> GW
    GW --> Admin
    Visitor["短链访客"] -->|GET /短码| Core
    subgraph App["aggregation · 8003 · 同一 JVM"]
        Admin["admin · 管理接口"] -->|OpenFeign| Core["project · 创建与跳转"]
        Worker["统计消费者"]
    end
    Core -->|缓存与去重| KV[("Redis")]
    Core -->|访问事件| Queue["Redis Streams"]
    Queue --> Worker
    Admin --> SQL
    Core --> SQL
    Worker --> SQL
    SQL["ShardingSphere-JDBC"] --> DB[("MySQL · ds_0")]
    classDef service fill:#e2f4ef,stroke:#138172,color:#103e38
    classDef data fill:#ebf2fd,stroke:#41649a,color:#18345e
    class Admin,Core,Worker,GW service
    class KV,Queue,SQL,DB data
    style App fill:#f5f9fa,stroke:#789398,color:#233d48
```

- **管理入口**使用 [Gateway 路由](gateway/src/main/resources/application-aggregation.yaml)和 [TokenValidate 过滤器](gateway/src/main/java/com/nageoffer/shortlink/gateway/filter/TokenValidateGatewayFilterFactory.java)。登录、注册等公开路径按过滤器规则放行。
- **跳转入口**接收 `GET /{shortUri}`。服务依据请求的主机名、端口和短码构造路由键，部署时需确保外部访问地址与生成短链的域名配置一致。
- **进程边界**由 [aggregation 的模块依赖](aggregation/pom.xml)决定。聚合配置将 [Feign 客户端](admin/src/main/java/com/nageoffer/shortlink/admin/remote/ShortLinkActualRemoteService.java)的服务地址设为本机端口。图中的 Redis 缓存和 Streams 使用同一套 Redis 配置。

## 技术选型

下表按具体问题列出组件及其使用边界。版本取自 [Maven 配置](pom.xml)和 [前端依赖锁文件](console-vue/package-lock.json)。

| 关注点 | 选型 | 在本项目中的作用与取舍 |
| --- | --- | --- |
| 应用组织 | Java 17、Spring Boot 3.0.7 | 管理与跳转代码分模块维护。聚合启动减少部署进程，两者共享 JVM 资源。 |
| 路由与调用 | Spring Cloud 2022.0.3、Gateway、OpenFeign、Nacos | 网关集中校验管理请求。聚合部署仍会发生 HTTP 序列化和调用开销。 |
| 数据访问 | MySQL 8、MyBatis-Plus 3.5.3.1、ShardingSphere-JDBC 5.3.2 | 分组查询按 `gid` 定位分表。额外维护路由映射，使短链回源可定向查询。 |
| 缓存与并发 | Redis、Redisson 3.27.2 | 字符串缓存跳转地址，布隆过滤器筛除不存在的键，按短链加锁抑制并发回源。热点键可能产生锁等待。 |
| 访问统计 | Redis Set、Redis Streams | 请求线程判断标识是否首次出现，消费者异步更新多张统计表。列表读数可能滞后。 |
| 流量控制 | Sentinel | [普通创建入口](project/src/main/java/com/nageoffer/shortlink/project/controller/ShortLinkController.java)配置了 [1 QPS 的限流规则](project/src/main/java/com/nageoffer/shortlink/project/config/SentinelRuleConfig.java)。该值是资源阈值，不能代表跳转吞吐量。 |
| 管理控制台 | Vue 3.3.4、Element Plus 2.4.0、Vite 4.4.11、ECharts 4.8.0 | 表单共享有效期规则，列表使用一个定时器刷新状态，图表通过统计接口读取数据。 |

## 项目结构

下面的箭头表示目录归属。定位业务代码时，先按入口找到模块，再沿 Controller、Service 和 Mapper 查看实现。

```mermaid
flowchart LR
    Root["short-link"] --> Web["console-vue"]
    Web --> Views["src/views/links<br/>分组与路由详情"]
    Web --> Expiry["src/features/expiry<br/>日期规则与状态"]
    Root --> Gate["gateway"]
    Gate --> Filter["filter · 管理接口鉴权"]
    Root --> Admin["admin"]
    Admin --> Manage["service · 用户与分组"]
    Admin --> Client["remote · Feign 接口"]
    Root --> Project["project"]
    Project --> Route["service/impl · 创建与跳转"]
    Project --> MQ["mq · 事件生产与消费"]
    Project --> Data["dao · 实体与 Mapper"]
    Root --> Deploy["aggregation"]
    Deploy --> Config["src/main/resources<br/>聚合与分片配置"]
    Root --> Assets["resources/database<br/>建表脚本"]
    Root --> Docs["docs · 设计记录与截图"]
    classDef module fill:#e2f4ef,stroke:#138172,color:#103e38
    class Web,Gate,Admin,Project,Deploy,Assets,Docs module
```

启动类见 [GatewayServiceApplication](gateway/src/main/java/com/nageoffer/shortlink/gateway/GatewayServiceApplication.java) 和 [AggregationServiceApplication](aggregation/src/main/java/com/nageoffer/shortlink/aggregation/AggregationServiceApplication.java)。前端入口与开发命令见[控制台说明](console-vue/README.md)。

## 短链创建

常规单条创建的主要步骤如下。图中省略网关鉴权、图标获取和响应包装。

```mermaid
sequenceDiagram
    participant A as admin
    participant S as project
    participant R as Redis
    participant D as MySQL
    A->>S: POST /api/short-link/v1/create
    S->>S: 校验有效期及目标域名策略
    loop 有限次数内生成候选短码
        S->>S: 原网址拼接 UUID，再做 MurmurHash32 和 Base62 编码
        S->>R: 判断完整短链是否可能已存在
        R-->>S: 可能存在则重试，否则选用该短码
    end
    S->>D: 插入 t_link 和 t_link_goto
    alt 唯一键冲突
        S-->>A: 返回创建冲突错误
    else 写入成功
        S->>R: 设置跳转缓存和 TTL，登记布隆过滤器
        S-->>A: 返回短链、原网址和 gid
    end
```

[短码算法](project/src/main/java/com/nageoffer/shortlink/project/toolkit/HashUtil.java)使用随机 UUID 参与计算，同一原网址可以生成不同短码。布隆过滤器可能误判，最终还要处理数据库唯一键冲突。[创建服务](project/src/main/java/com/nageoffer/shortlink/project/service/impl/ShortLinkServiceImpl.java)在事务方法内写入两张表并更新 Redis，数据库事务不能保证缓存与数据库原子提交。

## 分表路由

[开发环境分片配置](aggregation/src/main/resources/shardingsphere-config-dev.yaml)中只有一个数据源 `ds_0`。用户、分组、路由和短链四类逻辑表各有 16 张物理表，采用 `HASH_MOD`。下图对比跳转回源与分组分页，连线表示查询依赖。

```mermaid
flowchart LR
    Key["跳转回源<br/>域名与短码"] -->|full_short_url| Map[("t_link_goto_0 … 15")]
    Map -->|取得 gid| Link[("t_link_0 … 15")]
    Page["控制台分页<br/>已知分组"] -->|直接按 gid 路由| Link
    Link -->|单条记录| URL["目标网址与有效期"]
    Link -->|分页记录| List["短链列表"]
    Today[("t_link_stats_today")] -->|按短链与当天日期关联| List
```

| 逻辑表 | 分片键 | 查询或约束 |
| --- | --- | --- |
| `t_user`、`t_group` | `username` | 同一用户名的账户和分组可分别定向查询 |
| `t_link_goto` | `full_short_url` | 唯一索引约束完整短链，返回所属 `gid` |
| `t_link` | `gid` | 回源时再用 `full_short_url`、启用状态与删除标记筛选记录 |
| `t_link_stats_today` | 未配置分表 | 按完整短链和日期记录当日增量 |

这个设计用额外的映射写入换取定向查询。链接跨组迁移时，既要处理业务记录所在分表的变化，又要更新映射中的 `gid`。可对照[表结构](resources/database/link.sql)和[分页 SQL](project/src/main/resources/mapper/LinkMapper.xml)查看。

## 跳转与缓存

```mermaid
flowchart TD
    Q["GET /短码"] --> Hit{"跳转缓存命中？"}
    Hit -->|是| OK["记录访问事件"]
    Hit -->|否| Check{"布隆过滤器判定不存在<br/>或命中空值缓存？"}
    Check -->|是| Fail["302 到失效页"]
    Check -->|否| Lock["按完整短链加锁"]
    Lock --> Again{"锁内复查缓存"}
    Again -->|已有目标| OK
    Again -->|已有空值| Fail
    Again -->|仍未命中| DB["查路由映射与有效记录"]
    DB -->|不存在或已过期| Empty["写入 30 分钟空值缓存"]
    Empty --> Fail
    DB -->|有效| Fill["按有效期回填跳转缓存"]
    Fill --> OK
    OK --> Redirect["302 到目标网址"]
    classDef hit fill:#e2f4ef,stroke:#138172,color:#103e38
    classDef miss fill:#fff0e3,stroke:#c57942,color:#743506
    class OK,Redirect,Fill hit
    class Fail,Empty miss
```

锁内复查可以复用前一个请求刚写入的缓存。进入加锁分支后，方法通过 `finally` 释放锁。正常跳转与失效跳转都可能返回 302，验证时应比较响应头 `Location`。

永久有效描述的是业务记录。Redis 中的映射仍有[默认缓存时长](project/src/main/java/com/nageoffer/shortlink/project/toolkit/LinkUtil.java)。更新有效期或目标地址会删除旧映射缓存，已过期链接恢复有效时还需清理空值缓存。

## 访问统计链路

**异步边界在事件入流之后。** 跳转线程仍需读取 Cookie、执行 Redis 去重并发布事件。浏览器不必等待统计消费者完成 MySQL 写入。

```mermaid
sequenceDiagram
    participant B as 浏览器
    participant S as 跳转服务
    participant R as Redis
    participant C as 统计消费者
    participant D as MySQL
    B->>S: 访问有效短链
    S->>S: 获取或创建 uv Cookie，解析 IP
    S->>R: 按短链写入 UV 和 IP 集合
    R-->>S: 返回首次出现标志
    S->>R: 发布访问事件到 short-link:stats-stream
    par 返回跳转响应
        S-->>B: 302 Location
    and 异步处理
        R-->>C: 消费组读取事件
        C->>C: 按消息 ID 检查处理状态
        C->>D: 写访问明细和维度统计，更新累计与当日指标
        C->>R: 删除已处理事件，记录完成状态
    end
```

[事件生产者](project/src/main/java/com/nageoffer/shortlink/project/mq/producer/ShortLinkStatsSaveProducer.java)与[统计消费者](project/src/main/java/com/nageoffer/shortlink/project/mq/consumer/ShortLinkStatsSaveConsumer.java)通过 Redis Streams 传递访问记录。[消费状态检查](project/src/main/java/com/nageoffer/shortlink/project/mq/idempotent/MessageQueueIdempotentHandler.java)按消息 ID 处理重复消息。[监听器](project/src/main/java/com/nageoffer/shortlink/project/config/RedisStreamConfiguration.java)启用自动确认，不能仅凭去重逻辑推断消费失败后一定重试，或保证每个事件恰好落库一次。

## 控制台与统计口径

![短链路由列表与今日、累计统计](docs/images/workspace.png)

点击行内「详情」可核对完整路由键、分组键、配置目标、截止时间和访问计数。面板复用分页记录，不访问短链，因此查看详情不会增加 PV。它展示查询快照，不推断某次请求是否命中缓存。

[路由详情截图](docs/images/details.png) · [登录页](docs/images/login.png) · [详情组件](console-vue/src/views/links/components/LinkDetails.vue)

| 列表指标 | 计数依据 | 解读限制 |
| --- | --- | --- |
| PV | 每条正常处理的跳转访问事件累加 1 | 不代表目标网站已加载成功 |
| UV | 按短链记录 `uv` Cookie 标识，首次出现时累加 | 同一访客清除 Cookie 后可能再次计数 |
| 独立 IP | 按短链对服务端解析出的 IP 地址去重 | 多名用户可能共用一个出口 IP |

去重集合的键包含完整短链，不含日期。[消费者](project/src/main/java/com/nageoffer/shortlink/project/mq/consumer/ShortLinkStatsSaveConsumer.java)使用同一组首次出现标志更新累计值和当日值。因此列表的今日 UV 和今日独立 IP 反映当天新增的标识和地址，不能据此推算当日全部活跃访客。[列表 SQL](project/src/main/resources/mapper/LinkMapper.xml)通过数据库的 `CURDATE()` 关联当日记录。

## 本版本的改动与验证

### 有效期写入规则

```mermaid
flowchart LR
    In["单条 / 加锁 / 批量 / 编辑"] --> Type{"有效期类型"}
    Type -->|永久| Clear["清除残留截止时间"]
    Type -->|自定义| Date{"日期存在且晚于<br/>服务端当前时间？"}
    Type -->|缺失或未知| Reject["拒绝写入"]
    Date -->|否| Reject
    Date -->|是| Save["继续业务处理"]
    Clear --> Save
    style Save fill:#e2f4ef,stroke:#138172,color:#103e38
    style Reject fill:#fff0e3,stroke:#c57942,color:#743506
```

**写入约束。** 原实现允许自定义类型携带空日期，跳转服务只在日期非空时检查过期。[统一校验](project/src/main/java/com/nageoffer/shortlink/project/common/enums/VailDateTypeEnum.java)要求自定义截止时间严格晚于服务端当前时间，永久类型清空日期。批量入口在逐条处理前校验公共参数。管理端透传编辑失败结果，前端区分批量下载的 Excel 和错误 JSON。

**状态展示。** [前端有效期模块](console-vue/src/features/expiry)按 UTC+8 解析截止时间。当前页共享一个定时器，剩余时间在 (0, 24 小时] 内时提醒，日期与类型冲突时提示核对。客户端时钟只用于展示。历史异常记录未自动回填。

### 本地回归结果

以下结果来自本地单机聚合模式，使用独立 MySQL、Redis 和静态网关路由。测试验证功能行为，不给出吞吐量或延迟承诺。

| 验证场景 | 操作与观测 |
| --- | --- |
| 非法写入 | 单条、加锁、批量、编辑四个入口提交自定义空日期，均返回 HTTP 200、业务码 `A000001`，空分组仍为 0 条 |
| 到期边界 | 20 秒短链到期前后均返回 302，首跳 `Location` 从原网址变为 `/page/notfound`。永久对照组仍指向原网址 |
| 去重与异步落库 | 同一 IP 访问新短链 3 次，第二次携带第一次的 Cookie，第三次不带 Cookie。首次读取累计值为 0 / 0 / 0，随后 PV / UV / 独立 IP 为 **3 / 2 / 1** |
| 控制台 | 40 秒短链在页面停留期间自动变为已过期，未轮询服务。打开详情时路由键、分组键、目标和截止时间均与分页响应一致 |

复核跳转时使用 GET 并查看第一跳响应头。将命令中的地址替换为实际短链，不加自动跟随重定向的参数。

```bash
curl -sS -D - -o /dev/null 'http://127.0.0.1:8003/SHORT_URI'
```


## 构建与启动

构建环境使用 JDK 17、MySQL 8、支持 Streams 的 Redis、Node.js 和 Maven 3.9。后端按聚合模式构建，前端使用 Vue 3 和 Vite。

```bash
mvn -Dproject.build.sourceEncoding=UTF-8 -pl aggregation -am clean package
mvn -Dproject.build.sourceEncoding=UTF-8 -pl gateway -am package
cd console-vue
npm ci --legacy-peer-deps --ignore-scripts
node --test tests/expiry.test.mjs
npm run build
```

### 本地启动

1. 在独立的 MySQL 数据库 link 中导入 [表结构](resources/database/link.sql)。根据本机环境调整 [分片数据源](aggregation/src/main/resources/shardingsphere-config-dev.yaml)。本地配置请勿提交。
2. 在[聚合服务配置](aggregation/src/main/resources/application.yaml)和[网关配置](gateway/src/main/resources/application.yaml)中配置相同的 Redis 和 Nacos。将 short-link.domain.default 设为浏览器能访问的聚合地址，例如 127.0.0.1:8003。使用默认注册发现配置时需要运行 Nacos。
3. 启动 aggregation 模块的 AggregationServiceApplication 和 gateway 模块的 GatewayServiceApplication，默认端口分别为 8003 和 8000。也可以分别运行两个模块 target 下的可执行 JAR。
4. 在 console-vue 执行 npm run dev。浏览器打开终端给出的地址，前端将 /api 请求代理至本机 8000 端口。

本地回归使用独立端口和直连网关路由，未验证 Nacos 集群。页面提醒依赖浏览器时钟，实际跳转由服务端决定。已有异常记录不会自动回填。请使用本地测试环境，部署前替换示例凭据和外部服务配置。

## 许可

本项目遵循 [Apache License 2.0](LICENSE)，保留上游许可及开发者信息。
