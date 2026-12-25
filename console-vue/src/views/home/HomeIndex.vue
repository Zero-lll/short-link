<template>
  <header class="topbar">
    <RouterLink to="/home/space" class="brand"><img src="/mark.svg" width="32" alt="">LinkScope</RouterLink>
    <RouterLink to="/home/space" class="nav">短链管理控制台</RouterLink>
    <el-dropdown>
      <button class="profile">{{ username }} <el-icon><ArrowDown /></el-icon></button>
      <template #dropdown>
        <el-dropdown-menu>
          <el-dropdown-item @click="toMine">个人信息</el-dropdown-item>
          <el-dropdown-item divided @click="logout">退出</el-dropdown-item>
        </el-dropdown-menu>
      </template>
    </el-dropdown>
  </header>
  <main><RouterView /></main>
</template>

<script setup>
import { getCurrentInstance } from 'vue'
import { useRouter } from 'vue-router'
import { removeKey, removeUsername, getToken, getUsername } from '@/core/auth.js'
import { ElMessage } from 'element-plus'
const { proxy } = getCurrentInstance()
const API = proxy.$API
// 当当前路径和菜单不匹配时，菜单不会被选中
const router = useRouter()
const username = getUsername()
const toMine = () => router.push('/home/account')
const logout = async () => {
  const token = getToken()
  // 请求登出的接口
  await API.user.logout({ token, username })
  // 删除cookies中的token和username
  removeUsername()
  removeKey()
  localStorage.removeItem('token')
  localStorage.removeItem('username')
  router.push('/login')
  ElMessage.success('成功退出！')
}
</script>

<style scoped>
.topbar,.brand,.profile {display:flex;align-items:center;gap:10px}
.topbar {height:64px;padding:0 26px;background:#122e35;color:white;gap:36px}
.brand {font-size:21px;font-weight:700;letter-spacing:-.6px}
.nav {margin-right:auto;font-size:14px;color:#b9f1df}
a {color:white;text-decoration:none}
.profile {background:#25454b;color:#fff;border:0;border-radius:20px;padding:8px 14px;cursor:pointer}
main {height:calc(100vh - 64px)}
</style>
