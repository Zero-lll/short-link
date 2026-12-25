<template>
  <main class="access">
    <section>
      <div class="intro">
        <strong><img src="/mark.svg" width="36" alt=""> LinkScope</strong>
        <h1>短链工作台</h1>
        <p>创建短链，查看访问趋势，及时处理即将到期的链接。</p>
        <div class="sample">
          <small>有效期预览</small>
          <div>活动报名页 <b>24 小时内到期</b></div>
          <div>产品帮助中心 <b>永久有效</b></div>
        </div>
      </div>
      <div class="panel">
        <h2>{{ isLogin ? '登录工作台' : '创建账号' }}</h2>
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
const fields = reactive({ username: '', password: '', phone: '', mail: '', realName: '' })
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
    const { username, password } = fields
    if (!isLogin.value) {
      const { data } = await api.addUser(fields)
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
section {display:grid;grid-template-columns:1fr 1fr;width:min(880px,100%);border-radius:24px;overflow:hidden;background:white;box-shadow:0 22px 70px #133a341a}
.intro,.panel {padding:48px;display:flex;flex-direction:column;justify-content:center}
.intro {background:linear-gradient(135deg,#102d35,#125951);color:white}
strong,.sample div {display:flex;align-items:center;gap:12px}
strong {font-size:22px;letter-spacing:-.6px}
h1 {font-size:36px;margin:52px 0 10px}
p,small {color:#c0dfda;line-height:1.8}
.sample {margin-top:44px;padding:18px;background:#ffffff0a;border:1px solid #ffffff30;border-radius:14px}
.sample div {justify-content:space-between;margin-top:16px;font-size:14px}
b {font-weight:500;font-size:12px;color:#a6efd7}
.sample div:first-of-type b {color:#ffcf80}
h2 {font-size:24px;margin-bottom:24px;color:#153940}
.el-button {width:100%;margin-top:8px}
.switch {margin-top:24px;background:none;border:none;color:#087469;cursor:pointer}
@media(max-width:720px){section{grid-template-columns:1fr}.intro,.panel{padding:24px}.sample,h1,p{display:none}}
</style>
