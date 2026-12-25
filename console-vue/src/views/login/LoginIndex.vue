<template>
  <main class="access">
    <section>
      <div class="intro">
        <strong><img src="/mark.svg" width="36" alt=""> LinkScope</strong>
        <h1>短链路由与访问分析</h1>
        <div class="flow">
          <code>GET /{shortUri}</code>
          <ol>
            <li><b>解析路由</b><span>按域名和短码查询 Redis</span></li>
            <li><b>缓存未命中</b><span>通过路由表定位分组，回源查询有效记录</span></li>
            <li><b>返回 302</b><span>Location 指向目标地址或失效页</span></li>
          </ol>
          <footer>访问统计由 Redis Streams 异步汇总</footer>
        </div>
      </div>
      <div class="panel">
        <h2>{{ isLogin ? '登录控制台' : '创建账号' }}</h2>
        <el-form :key="isLogin" ref="form" :model="fields" label-position="top"
          :rules="isLogin ? loginFormRule : addFormRule" @submit.prevent="submit">
          <el-form-item v-for="[key,label] in inputs" :key="key" :label="label" :prop="key">
            <el-input v-model="fields[key]" size="large" :placeholder="'请输入' + label"
              :type="key === 'password' ? 'password' : 'text'" :show-password="key === 'password'"
              :maxlength="key === 'username' ? 11 : undefined" />
          </el-form-item>
          <el-button type="primary" native-type="submit" size="large" :loading="loading">
            {{ isLogin ? '登录' : '注册' }}
          </el-button>
        </el-form>
        <button class="switch" :disabled="loading" @click="isLogin = !isLogin">
          {{ isLogin ? '没有账号？去注册' : '已有账号？去登录' }}
        </button>
      </div>
    </section>
  </main>
</template>

<script setup>
import { computed, getCurrentInstance, ref, reactive } from 'vue'
import { setToken, setUsername } from '@/core/auth.js'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
const api = getCurrentInstance().proxy.$API.user
const router = useRouter()
const isLogin = ref(true)
const loading = ref(false)
const form = ref()
const demo = import.meta.env.MODE === 'demo' && ['localhost', '127.0.0.1'].includes(location.hostname)
const loginFields = reactive({
  username: demo ? import.meta.env.VITE_DEMO_USERNAME : '',
  password: demo ? import.meta.env.VITE_DEMO_PASSWORD : ''
})
const registerFields = reactive({ username: '', password: '', phone: '', mail: '', realName: '' })
const fields = computed(() => isLogin.value ? loginFields : registerFields)
const inputs = computed(() => [
  ['username', '用户名'],
  ...isLogin.value ? [] : [['mail', '邮箱'], ['phone', '手机号'], ['realName', '姓名']],
  ['password', '密码']
])
const addFormRule = reactive({
  phone: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    {
      pattern: /^1[3|5|7|8|9]\d{9}$/,
      message: '请输入正确的手机号',
      trigger: 'blur'
    },
    { min: 11, max: 11, message: '手机号必须是11位', trigger: 'blur' }
  ],
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 8, max: 15, message: '密码长度请在八位以上', trigger: 'blur' }
  ],
  mail: [
    { required: true, message: '请输入邮箱', trigger: 'blur' },
    {
      pattern: /^([a-zA-Z]|[0-9])(\w|\-)+@[a-zA-Z0-9]+\.([a-zA-Z]{2,4})$/,
      message: '请输入正确的邮箱号',
      trigger: 'blur'
    }
  ],
  realName: [
    { required: true, message: '请输入姓名', trigger: 'blur' },
  ]
})
const loginFormRule = reactive({
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 8, max: 15, message: '密码长度请在八位以上', trigger: 'blur' }
  ],
})

async function submit() {
  if (loading.value || !await form.value.validate().catch(() => false)) return
  loading.value = true
  try {
    const { username, password } = fields.value
    if (!isLogin.value) {
      const { data } = await api.addUser(registerFields)
      if (!data.success) return ElMessage.warning(data.message)
    }
    const { data } = await api.login({ username, password })
    const token = data.data?.token
    if (!token) return ElMessage.error(data.message === '用户不存在' ? '请检查用户名和密码' : data.message)
    setToken(token)
    setUsername(username)
    localStorage.setItem('token', token)
    localStorage.setItem('username', username)
    router.push('/home/space')
  } catch {
    ElMessage.error('请求失败，请检查服务连接')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.access {min-height:100vh;display:grid;place-items:center;background:#edf4f2;padding:28px 16px}
section {display:grid;grid-template-columns:1.1fr 1fr;width:min(960px,100%);border-radius:24px;overflow:hidden;background:white;box-shadow:0 22px 70px #133a341a}
.intro,.panel {padding:48px;display:flex;flex-direction:column;justify-content:center}
.intro {background:linear-gradient(135deg,#102d35,#125951);color:white}
strong {display:flex;align-items:center;gap:12px}
strong {font-size:22px;letter-spacing:-.6px}
h1 {font-size:28px;margin:38px 0 22px}
.flow {font-size:14px;color:#d5eeea}
code {color:#88f2d3;font:600 15px Consolas,monospace}
ol {margin:18px 0 24px 5px;padding:0}
li {position:relative;padding:0 0 18px 20px;border-left:1px solid #619c95}
li:last-child {border-color:transparent;padding-bottom:0}
li::before {content:'';position:absolute;left:-5px;top:6px;width:9px;height:9px;border-radius:50%;background:#87e2ca}
b {display:block;color:white;margin-bottom:3px}
span {font-size:13px}
footer {font-size:13px;border-top:1px solid #ffffff30;padding-top:16px}
h2 {font-size:24px;margin-bottom:24px;color:#153940}
.el-button {width:100%;margin-top:8px}
.switch {margin-top:24px;background:none;border:none;color:#087469;cursor:pointer}
@media(max-width:720px){section{grid-template-columns:1fr}.intro,.panel{padding:24px}.flow,h1{display:none}}
</style>
