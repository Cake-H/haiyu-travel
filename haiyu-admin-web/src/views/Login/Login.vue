<template>
  <LoginFrame>
    <LoginForm />
    <MobileForm />
    <QrCodeForm />
    <RegisterForm />
    <SSOLoginVue />
    <ForgetPasswordForm />
  </LoginFrame>
</template>

<script lang="ts" setup>
import LoginFrame from './components/LoginFrame.vue'
import {
  LoginForm,
  MobileForm,
  QrCodeForm,
  RegisterForm,
  SSOLoginVue,
  ForgetPasswordForm
} from './components'
import { LoginStateEnum, useLoginState } from './components/useLogin'

defineOptions({ name: 'Login' })

// 登录状态为模块级共享：每次进入登录页先回到账号登录，避免登出后仍停留在上次的注册、找回密码等表单。
// SSO 授权页由 SSOLogin 子组件在其后切换为 SSO 状态
useLoginState().setLoginState(LoginStateEnum.LOGIN)
</script>
