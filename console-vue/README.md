# LinkScope 控制台

使用 Vue 3、Element Plus、Vite。开发时通过 vite.config.js 中的 /api 代理访问网关，无需把管理接口地址写进组件。

```bash
npm ci --legacy-peer-deps --ignore-scripts
npm run dev
node --test tests/expiry.test.mjs
npm run build
```

- [页面入口](src/router/index.js) 连接登录、工作台和账户设置。
- [短链工作台](src/views/links/LinkWorkspace.vue) 管理当前分组、分页、图表和回收站。
- [有效期模块](src/features/expiry) 包含纯时间判断、表单校验和标签。列表共用一个定时器，离开页面时释放。
- [接口封装](src/api/modules) 负责请求网关。生成短链的实际域名由后端配置决定。

[返回项目说明](../README.md)
