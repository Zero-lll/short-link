# LinkScope 短链工作台

活动报名页要按时关闭，帮助中心链接则需要长期可用。LinkScope 把截止时间放进短链的创建、编辑和列表展示流程，让维护者能及时发现即将到期的链接。

![工作台中已过期、即将到期、有效期内和永久有效的短链](docs/images/workspace.png)

[登录页预览](docs/images/login.png) · [有效期设计与回归记录](docs/expiry.md) · [控制台开发](console-vue/README.md)

## 本版本的改动

- **防止限时链接意外长期生效。** 单条创建、加锁创建、批量创建和编辑共用服务端规则。自定义日期必须晚于服务器当前时间，改为永久时清除残留日期。管理端传递真实的业务错误，批量下载区分 JSON 和 Excel。
- **列表提前 24 小时提醒。** 根据接口返回的截止时间在浏览器计算状态，不轮询服务器。日期缺失或类型冲突的记录显示“日期待核对”，由维护者编辑确认。
- **重整控制台。** 重写登录和注册页，简化导航，收起尚未实现的随机跳转入口。自动获取的网页标题只填入空描述，切换网址后忽略过时的请求结果。

## 如何验证

1. 注册并登录，在“创建短链”中选择“自定义”，留空日期提交。表单应提示“请选择未来的失效时间”。
2. 设置当天稍晚的时间并保存。列表显示“24 小时内到期”，悬停可查看北京时间。
3. 保持页面打开。过期后标签自动变化。直接访问原短链地址，检查第一次响应的 Location 是否转向 /page/notfound。
4. 编辑另一条限时短链，改成永久并刷新。确认日期为空，短链仍跳转到原网址。

本机使用 JDK 17、MySQL 8、支持 Streams 的 Redis、Node.js 和 Maven 3.9。后端按聚合模式构建，前端使用 Vue 3 和 Vite。

```bash
mvn -Dproject.build.sourceEncoding=UTF-8 -pl aggregation -am clean package
mvn -Dproject.build.sourceEncoding=UTF-8 -pl gateway -am package
cd console-vue
npm ci --legacy-peer-deps --ignore-scripts
node --test tests/expiry.test.mjs
npm run build
```

## 本地启动

1. 在独立的 MySQL 数据库 link 中导入 [表结构](resources/database/link.sql)。根据本机环境调整 [分片数据源](aggregation/src/main/resources/shardingsphere-config-dev.yaml)。本地配置请勿提交。
2. 在[聚合服务配置](aggregation/src/main/resources/application.yaml)和[网关配置](gateway/src/main/resources/application.yaml)中配置相同的 Redis 和 Nacos。将 short-link.domain.default 设为浏览器能访问的聚合地址，例如 127.0.0.1:8003。使用默认注册发现配置时需要运行 Nacos。
3. 启动 aggregation 模块的 AggregationServiceApplication 和 gateway 模块的网关启动类，默认端口分别为 8003 和 8000。也可以分别运行两个模块 target 下的可执行 JAR。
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

## 来源与许可

本仓库基于 [nageoffer/shortlink](https://gitee.com/nageoffer/shortlink) 二次开发，沿用其短码生成、分片、缓存、访问统计等基础实现。上述有效期改造和控制台调整可通过提交记录查看。代码遵循 [Apache License 2.0](LICENSE)。
