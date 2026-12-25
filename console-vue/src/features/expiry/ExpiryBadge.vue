<template>
  <small :class="state" :title="hint">{{ labels[state] }}</small>
</template>

<script setup>
import { computed } from 'vue'
const props = defineProps({ state: String, date: String })
const labels = {
  permanent: '永久有效', active: '有效期内', soon: '24 小时内到期',
  expired: '已过期', unknown: '日期待核对'
}
const hint = computed(() => {
  if (props.state === 'unknown') return '有效期数据不完整或冲突，请编辑核对'
  return props.date ? '到期时间（北京时间） ' + props.date : '无截止时间'
})
</script>

<style scoped>
small {white-space:nowrap;font-size:11px;line-height:19px;padding:0 7px;border-radius:6px;margin-left:9px;cursor:help}
.permanent {color:#486072;background:#edf2f6}
.active {color:#056354;background:#dcf6ed}
.soon {color:#924605;background:#fff0cc}
.expired {color:#a02a3d;background:#ffe4e8}
.unknown {color:#69469b;background:#f1eaff}
</style>
