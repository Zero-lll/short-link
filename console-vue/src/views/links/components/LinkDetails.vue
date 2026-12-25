<template>
  <el-drawer :model-value="true" size="min(490px, 95vw)" title="路由详情" @closed="$emit('close')">
    <section>
      <h2>{{ row.describe }} <ExpiryBadge :state="state" :date="row.validDate" /></h2>
      <div class="path">
        <code>GET /{{ row.shortUri }}</code>
        <p>配置的目标地址</p>
        <code>{{ row.originUrl }}</code>
      </div>
      <h3>路由定位</h3>
      <dl>
        <dt>路由键</dt><dd>{{ row.fullShortUrl }}</dd>
        <dt>分组键 gid</dt><dd>{{ row.gid }}</dd>
        <dt>创建时间</dt><dd>{{ row.createTime }}</dd>
        <dt>截止时间</dt><dd>{{ row.validDate || (state === 'permanent' ? '无截止时间' : '待核对') }}</dd>
      </dl>
      <p>时间按 UTC+8 展示。缓存未命中时，服务先用完整短链查找 gid，再按 gid 定位短链分表。</p>
      <h3>访问统计</h3>
      <table>
        <thead><tr><th>指标</th><th>今日</th><th>累计</th></tr></thead>
        <tbody>
          <tr><td>访问量 PV</td><td>{{ row.todayPv ?? '—' }}</td><td>{{ row.totalPv ?? '—' }}</td></tr>
          <tr><td>访客标识 UV</td><td>{{ row.todayUv ?? '—' }}</td><td>{{ row.totalUv ?? '—' }}</td></tr>
          <tr><td>独立 IP</td><td>{{ row.todayUip ?? '—' }}</td><td>{{ row.totalUip ?? '—' }}</td></tr>
        </tbody>
      </table>
      <p>UV 按浏览器 Cookie 去重。今日 UV 和独立 IP 记录当天新增的标识和地址。统计异步写入，刷新列表可获取最新结果。</p>
      <p>本面板展示列表查询结果，未向短链发起访问请求。</p>
    </section>
  </el-drawer>
</template>

<script setup>
import ExpiryBadge from '@/features/expiry/ExpiryBadge.vue'
defineProps({ row: { type: Object, required: true }, state: { type: String, required: true } })
defineEmits(['close'])
</script>

<style scoped>
section {color:#19383d;overflow-wrap:anywhere;font-size:14px}
h2 {font-size:19px;margin:0 0 16px}
h3 {font-size:15px;margin:24px 0 10px}
.path {background:#edf6f5;padding:16px;border-radius:8px;color:#08594f}
code,dd {font-family:Consolas,monospace}
p {color:#546970;font-size:13px;line-height:1.65;margin:12px 0 0}
dl {display:grid;grid-template-columns:110px 1fr;gap:10px}
dt {color:#546970}
table {width:100%;border-collapse:collapse;font-variant-numeric:tabular-nums}
th,td {padding:9px;text-align:right;border-bottom:1px solid #e4ebef}
th {background:#f3f6f7}
th:first-child,td:first-child {text-align:left}
</style>
