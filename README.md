# LinkScope 短链路由与访问分析

LinkScope 提供短链创建、HTTP 302 重定向和访问统计。系统按分组管理链接，但一次跳转请求只携带域名和短码。为避免跨分表扫描，服务在缓存未命中时先用完整短链找到分组键 `gid`，再定位链接记录。

**本仓库的二次开发**集中在有效期一致性、管理接口错误传递和路由详情。短码生成、分表、缓存与统计消费沿用 [nageoffer/shortlink](https://gitee.com/nageoffer/shortlink) 的实现。下文分别说明系统设计与本版本的验证结果。

[路由详情](#控制台与统计口径) · [有效期设计](docs/expiry.md) · [构建与启动](#构建与启动) · [前端开发](console-vue/README.md)

## 请求路径

```mermaid
flowchart LR
  UI[Vue 3 控制台] --> GW[Spring Cloud Gateway]
  GW --> Admin[管理接口 admin]
  Admin -->|OpenFeign| Core[短链服务 project]
  Client[浏览器] -->|GET /shortUri| Core
  Core -->|查询跳转缓存| Cache[(Redis)]
  Core -->|回源或写入| DB[(MySQL / ShardingSphere)]
  Core -->|写入访问事件| Stream[Redis Streams]
  Stream --> Consumer[统计消费者]
  Consumer -->|更新累计与当日数据| DB
  Core -->|302 Location| Client
```

图中按逻辑模块划分。聚合模式将 `admin` 与 `project` 装入同一应用，网关单独运行。浏览器访问短链时直连跳转服务，管理接口才走网关的鉴权与路由。

### 创建与分表

1. 常规创建将原网址与 UUID 拼接，经 [MurmurHash32 和 Base62 编码](project/src/main/java/com/nageoffer/shortlink/project/toolkit/HashUtil.java)生成候选短码。布隆过滤器用于筛选候选值，仍需处理数据库唯一键冲突。
2. [分片配置](aggregation/src/main/resources/shardingsphere-config-dev.yaml)使用一个数据源。`t_link_goto` 按 `full_short_url` 分为 16 张路由表，`t_link` 按 `gid` 分为 16 张业务表。分组分页可以直接用 `gid` 查询，跳转回源则多一次路由查询。
3. [创建服务](project/src/main/java/com/nageoffer/shortlink/project/service/impl/ShortLinkServiceImpl.java)写入业务记录和路由映射，预热跳转缓存并登记布隆过滤器。数据库与 Redis 分别写入，跨存储失败恢复仍需独立验证。

### 跳转与缓存

| 条件 | 服务行为 |
| --- | --- |
| Redis 命中 | 生成访问事件，返回指向原网址的 302 |
| 布隆过滤器判定不存在，或命中空值缓存 | 转向 `/page/notfound`，减少无效回源 |
| 需要回源 | 按完整短链获取 Redisson 锁，锁内复查缓存，再查路由表和业务表 |
| 记录有效 | 按剩余有效期或默认缓存时长回填 Redis，并跳转到目标地址 |
| 缺少映射、查无启用记录或已过期 | 写入 30 分钟的空值缓存，转向失效页 |

永久有效描述的是业务记录。Redis 中的映射仍有[默认缓存时长](project/src/main/java/com/nageoffer/shortlink/project/toolkit/LinkUtil.java)。更新有效期或目标地址会删除旧映射缓存，已过期链接恢复有效时还需清理空值缓存。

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

跳转线程负责构建事件并写入 Redis Streams，统计落库异步执行。[监听器](project/src/main/java/com/nageoffer/shortlink/project/config/RedisStreamConfiguration.java)启用自动确认，消费异常后的恢复需要额外机制。当前验证不覆盖消息丢失、重复交付或故障切换。

## 本版本的改动与验证

**写入约束。** 原实现允许自定义类型携带空日期，跳转服务只在日期非空时检查过期。[统一校验](project/src/main/java/com/nageoffer/shortlink/project/common/enums/VailDateTypeEnum.java)要求自定义截止时间严格晚于服务端当前时间，永久类型清空日期。批量入口在逐条处理前校验公共参数。管理端透传编辑失败结果，前端区分批量下载的 Excel 和错误 JSON。

**状态展示。** [前端有效期模块](console-vue/src/features/expiry)按 UTC+8 解析截止时间。当前页共享一个定时器，剩余时间在 (0, 24 小时] 内时提醒，日期与类型冲突时提示核对。客户端时钟只用于展示。历史异常记录未自动回填。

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
3. 启动 aggregation 模块的 AggregationServiceApplication 和 gateway 模块的GatewayServiceApplication，默认端口分别为 8003 和 8000。也可以分别运行两个模块 target 下的可执行 JAR。
4. 在 console-vue 执行 npm run dev。浏览器打开终端给出的地址，前端将 /api 请求代理至本机 8000 端口。

本地回归使用独立端口和直连网关路由，未验证 Nacos 集群。页面提醒依赖浏览器时钟，实际跳转由服务端决定。已有异常记录不会自动回填。请使用本地测试环境，部署前替换示例凭据和外部服务配置。

## 代码导航

| 目录 | 职责 |
| --- | --- |
| [console-vue/src/features/expiry](console-vue/src/features/expiry) | 截止时间解析、表单规则与状态标签 |
| [console-vue/src/views/links](console-vue/src/views/links) | 分组、列表、编辑、统计和回收站 |
| [gateway](gateway) | 路由和登录校验 |
| [admin](admin) | 用户、分组、管理接口和批量导出 |
| [project](project) | 短码、跳转、缓存、有效期与访问统计 |
| [aggregation](aggregation) | 聚合启动 admin 和 project |
| [resources/database](resources/database) | 数据库表结构与示例数据 |

## 许可

本项目遵循 [Apache License 2.0](LICENSE)，保留上游许可及开发者信息。
