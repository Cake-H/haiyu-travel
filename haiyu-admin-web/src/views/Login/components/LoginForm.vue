<template>
  <el-form
    v-show="getShow"
    ref="formLogin"
    :model="loginData.loginForm"
    :rules="LoginRules"
    class="login-form account-form"
    label-position="top"
    hide-required-asterisk
    size="large"
    @submit.prevent="getCode"
  >
    <div class="heading">
      <h1>{{ t('login.welcomeTitle') }}</h1>
      <button
        v-if="loginMode === 'enterprise'"
        type="button"
        class="secondary-action"
        @click="setLoginState(LoginStateEnum.REGISTER)"
      >
        {{ t('login.createAccount') }}<Icon icon="ep:arrow-right" :size="13" />
      </button>
    </div>
    <el-radio-group
      v-if="platformTenantId && loginData.tenantEnable === 'true'"
      v-model="loginMode"
      :aria-label="t('login.entry')"
      class="mode"
      :disabled="loginLoading"
      @change="clearIdentity"
    >
      <el-radio-button value="enterprise"
        ><Icon icon="ep:office-building" :size="17" />{{ t('login.companyLogin') }}</el-radio-button
      >
      <el-radio-button value="platform"
        ><Icon icon="ep:monitor" :size="17" />{{ t('login.platformLogin') }}</el-radio-button
      >
    </el-radio-group>
    <el-form-item
      v-if="loginData.tenantEnable === 'true' && loginMode === 'enterprise'"
      :label="t('login.tenantname')"
      prop="tenantName"
    >
      <el-input
        v-model="loginData.loginForm.tenantName"
        :placeholder="t('login.tenantNamePlaceholder')"
        autocomplete="organization"
        :prefix-icon="iconHouse"
        clearable
      />
    </el-form-item>
    <el-form-item :label="t('login.username')" prop="username">
      <el-input
        v-model="loginData.loginForm.username"
        :placeholder="t('login.usernamePlaceholder')"
        autocomplete="username"
        :prefix-icon="iconAvatar"
        clearable
      />
    </el-form-item>
    <el-form-item :label="t('login.password')" prop="password">
      <el-input
        v-model="loginData.loginForm.password"
        :placeholder="t('login.passwordPlaceholder')"
        autocomplete="current-password"
        :prefix-icon="iconLock"
        show-password
        type="password"
      />
    </el-form-item>
    <div class="options">
      <el-checkbox v-model="loginData.loginForm.rememberMe">{{ t('login.remember') }}</el-checkbox>
      <button
        type="button"
        class="secondary-action"
        @click="setLoginState(LoginStateEnum.RESET_PASSWORD)"
        >{{ t('login.forgetPassword') }}</button
      >
    </div>
    <el-button class="sign-in" native-type="submit" :loading="loginLoading" type="primary">
      {{ t('login.login') }} <Icon v-if="!loginLoading" icon="ep:right" :size="19" />
    </el-button>
    <Verify
      v-if="loginData.captchaEnable === 'true'"
      ref="verify"
      :captchaType="captchaType"
      :imgSize="{ width: '400px', height: '200px' }"
      mode="pop"
      @success="handleLogin"
    />
    <template v-if="loginMode === 'enterprise'">
      <div class="divider">{{ t('login.otherLogin') }}</div>
      <div class="alternatives">
        <button type="button" @click="setLoginState(LoginStateEnum.MOBILE)">
          <Icon icon="ep:iphone" :size="19" />{{ t('login.shortMobile') }}
        </button>
        <button type="button" @click="handleQrcodeLogin">
          <Icon icon="ant-design:qrcode-outlined" :size="19" />{{ t('login.shortQr') }}
        </button>
        <button
          v-for="item in socialList"
          :key="item.type"
          type="button"
          @click="doSocialLogin(item.type)"
        >
          <Icon :icon="item.icon" :size="20" :color="item.color" />{{ t(item.label) }}
        </button>
      </div>
    </template>
  </el-form>
</template>
<script lang="ts" setup>
import { ElLoading } from 'element-plus'
import type { RouteLocationNormalizedLoaded } from 'vue-router'

import { useIcon } from '@/hooks/web/useIcon'

import * as authUtil from '@/utils/auth'
import { buildSocialRedirectUri } from '@/utils/social'
import * as LoginApi from '@/api/login'
import { LoginStateEnum, resolveLoginRedirect, useFormValid, useLoginState } from './useLogin'

defineOptions({ name: 'LoginForm' })

const { t } = useI18n()
const message = useMessage()
const iconHouse = useIcon({ icon: 'ep:office-building' })
const iconAvatar = useIcon({ icon: 'ep:user' })
const iconLock = useIcon({ icon: 'ep:lock' })
const formLogin = ref()
const { validForm } = useFormValid(formLogin)
const { setLoginState, getLoginState } = useLoginState()
const { currentRoute, push, resolve } = useRouter()
const redirect = ref<string>('')
const loginLoading = ref(false)
const verify = ref()
const captchaType = ref('blockPuzzle') // blockPuzzle 滑块 clickWord 点击文字 pictureWord 文字验证码

const getShow = computed(() => unref(getLoginState) === LoginStateEnum.LOGIN)

const LoginRules = {
  tenantName: [required],
  username: [required],
  password: [required]
}
const loginData = reactive({
  isShowPassword: false,
  captchaEnable: import.meta.env.VITE_APP_CAPTCHA_ENABLE,
  tenantEnable: import.meta.env.VITE_APP_TENANT_ENABLE,
  loginForm: {
    tenantName: import.meta.env.VITE_APP_DEFAULT_LOGIN_TENANT || '',
    username: import.meta.env.VITE_APP_DEFAULT_LOGIN_USERNAME || '',
    password: import.meta.env.VITE_APP_DEFAULT_LOGIN_PASSWORD || '',
    captchaVerification: '',
    rememberMe: true // 默认记录我。如果不需要，可手动修改
  }
})

const platformTenantId = Number(import.meta.env.VITE_HAIYU_PLATFORM_TENANT_ID) || 0
const loginMode = ref<'platform' | 'enterprise'>('enterprise')
function clearIdentity() {
  loginData.loginForm.username = ''
  loginData.loginForm.password = ''
  loginData.loginForm.tenantName = ''
  formLogin.value?.clearValidate()
}

const socialList = [
  { icon: 'ant-design:wechat-filled', type: 30, label: 'login.wechat', color: '#18ad66' },
  { icon: 'ant-design:dingtalk-circle-filled', type: 20, label: 'login.dingtalk', color: '#2887ec' }
]

// 登录进行中的同步锁：Enter 与点击、验证码 success 重复回调只触发一次登录；
// 不复用 loginLoading，避免社交登录失败未复位 loginLoading 时阻塞账号登录
let loginPending = false
// 获取验证码
const getCode = async () => {
  if (loginPending || loginLoading.value) {
    return
  }
  // 情况一，未开启：则直接登录
  if (loginData.captchaEnable === 'false') {
    await handleLogin({})
  } else {
    // 情况二，已开启：则展示验证码；只有完成验证码的情况，才进行登录
    // 弹出验证码
    verify.value.show()
  }
}
// 获取租户 ID
const getTenantId = async () => {
  if (loginData.tenantEnable === 'true') {
    const res =
      loginMode.value === 'platform'
        ? platformTenantId
        : await LoginApi.getTenantIdByName(loginData.loginForm.tenantName)
    authUtil.setTenantId(res)
  }
}
// 扫码登录与账号登录一样，先确定租户。
const handleQrcodeLogin = async () => {
  if (loginData.tenantEnable === 'true' && !loginData.loginForm.tenantName.trim()) {
    await formLogin.value?.validateField('tenantName').catch(() => false)
    return
  }
  await getTenantId()
  setLoginState(LoginStateEnum.QR_CODE)
}
// 记住我
const getLoginFormCache = () => {
  const loginForm = authUtil.getLoginForm()
  if (loginForm) {
    loginData.loginForm = {
      ...loginData.loginForm,
      username: loginForm.username ? loginForm.username : loginData.loginForm.username,
      rememberMe: loginForm.rememberMe,
      tenantName:
        loginForm.tenantName === '芋道源码'
          ? ''
          : loginForm.tenantName || loginData.loginForm.tenantName
    }
  }
}
// 根据域名，获得租户信息
const getTenantByWebsite = async () => {
  if (loginData.tenantEnable === 'true') {
    const website = location.host
    const res = await LoginApi.getTenantByWebsite(website)
    if (
      res &&
      res.id !== platformTenantId &&
      res.name !== '芋道源码' &&
      loginMode.value === 'enterprise'
    ) {
      loginData.loginForm.tenantName = res.name
      authUtil.setTenantId(res.id)
    }
  }
}
const loading = ref() // ElLoading.service 返回的实例
// 登录
const handleLogin = async (params: any) => {
  if (loginPending) {
    return
  }
  loginPending = true
  loginLoading.value = true
  try {
    const data = await validForm().catch(() => false)
    if (!data) {
      return
    }
    await getTenantId()
    const loginDataLoginForm = { ...loginData.loginForm }
    loginDataLoginForm.captchaVerification = params.captchaVerification
    const res = await LoginApi.login(loginDataLoginForm)
    if (!res) {
      return
    }
    loading.value = ElLoading.service({
      lock: true,
      text: '正在进入工作台…',
      background: 'rgba(0, 0, 0, 0.7)'
    })
    if (loginDataLoginForm.rememberMe) {
      authUtil.setLoginForm(loginDataLoginForm)
    } else {
      authUtil.removeLoginForm()
    }
    authUtil.setToken(res)
    if (!redirect.value) {
      redirect.value = '/'
    }
    // 判断是否为SSO登录
    if (redirect.value.indexOf('sso') !== -1) {
      window.location.href = window.location.href.replace('/login?redirect=', '')
    } else {
      // 整串交给路由解析，原样保留 query、hash（{ path } 形式会丢弃 query 并重复编码 hash）；只接受站内绝对路径
      await push(resolveLoginRedirect(redirect.value))
    }
  } finally {
    loginPending = false
    loginLoading.value = false
    // 校验失败、接口无返回或异常时，尚未创建 loading 实例
    loading.value?.close()
    loading.value = undefined
  }
}

// 社交登录
const doSocialLogin = async (type: number) => {
  loginLoading.value = true
  try {
    if (loginData.tenantEnable === 'true') {
      if (loginData.loginForm.tenantName.trim()) {
        await getTenantId()
      } else {
        try {
          const data = await message.prompt('请输入企业名称', t('common.reminder'))
          if (data?.action !== 'confirm' || !data.value?.trim()) return
          loginData.loginForm.tenantName = data.value.trim()
          await getTenantId()
        } catch (error) {
          if (error === 'cancel' || error === 'close') return
          throw error
        }
      }
    }
    // 计算 redirectUri
    // 注意: type、redirect 需要先 encode 一次，否则钉钉回调会丢失。
    // 配合 social-login.vue#getUrlValue() 使用
    const redirectUri = buildSocialRedirectUri(resolve('/social-login').href, {
      type,
      redirect: redirect.value || '/'
    })

    // 进行跳转
    window.location.href = await LoginApi.socialAuthRedirect(type, encodeURIComponent(redirectUri))
  } finally {
    loginLoading.value = false
  }
}
// 取消记住我时，立即清除已缓存的登录信息
watch(
  () => loginData.loginForm.rememberMe,
  (rememberMe) => {
    if (!rememberMe) {
      authUtil.removeLoginForm()
    }
  }
)
watch(
  () => currentRoute.value,
  (route: RouteLocationNormalizedLoaded) => {
    redirect.value = route?.query?.redirect as string
  },
  {
    immediate: true
  }
)
onMounted(() => {
  getLoginFormCache()
  getTenantByWebsite()
})
</script>

<style lang="scss" scoped>
.account-form {
  button.secondary-action,
  .alternatives button {
    display: inline-flex;
    padding: 0;
    font: inherit;
    font-size: 14px;
    color: var(--muted);
    cursor: pointer;
    background: transparent;
    border: 0;
    border-radius: 4px;
    align-items: center;
    gap: 5px;

    &:focus-visible {
      outline: 2px solid var(--accent);
      outline-offset: 4px;
    }

    &:hover,
    &.secondary-action {
      color: var(--accent);
    }

    &.secondary-action:hover {
      text-decoration: underline;
      text-underline-offset: 4px;
    }
  }

  :deep(.el-form-item) {
    margin-bottom: 19px;
  }

  :deep(.el-form-item__label) {
    margin-bottom: 8px;
    font-size: 14px;
    font-weight: 500;
    line-height: 1.45;
    color: var(--ink);
  }
}

.heading,
.options,
.alternatives {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.heading {
  margin-bottom: 24px;

  h1 {
    margin: 0;
    font-size: 28px;
    font-weight: 650;
    line-height: 1.4;
    letter-spacing: 0.03em;
    color: var(--ink);
  }
}

.mode {
  display: flex;
  width: 100%;
  padding: 4px;
  margin-bottom: 24px;
  background: var(--track);
  border-radius: 8px;
  box-sizing: border-box;
  flex-wrap: nowrap;

  :deep(.el-radio-button) {
    flex: 1;
  }

  :deep(.el-radio-button .el-radio-button__inner) {
    display: flex;
    width: 100%;
    height: 38px;
    padding: 0 6px;
    font-size: 15px;
    color: var(--muted);
    background: transparent;
    border: none !important;
    border-radius: 8px;
    box-shadow: none;
    align-items: center;
    justify-content: center;
    gap: 7px;
  }

  :deep(.el-radio-button.is-active .el-radio-button__inner) {
    font-weight: 600;
    color: var(--accent);
    background: var(--field);
    box-shadow: 0 1px 5px #20252f15;
  }

  :deep(.el-radio-button:focus-within .el-radio-button__inner) {
    outline: 1px solid var(--accent);
  }
}

.options {
  margin: 0 0 16px;

  .el-checkbox {
    height: 28px;
  }

  :deep(.el-checkbox__inner) {
    border-radius: 4px;
  }

  :deep(.el-checkbox__label) {
    font-weight: 400;
    color: var(--muted);
  }
}

.sign-in {
  width: 100%;
  height: 48px;
  font-size: 17px;
  font-weight: 600;
  letter-spacing: 0.12em;
  box-shadow: 0 6px 14px #151b2219;

  :deep(> span) {
    gap: 9px;
  }
}

.divider {
  display: flex;
  margin: 24px 0 16px;
  font-size: 13px;
  color: var(--muted);
  gap: 15px;
  align-items: center;

  &::before,
  &::after {
    height: 1px;
    background: var(--line);
    content: '';
    flex: 1;
  }
}

.alternatives {
  min-height: 30px;
  gap: 8px;
  flex-wrap: wrap;
}

@media (width <= 520px), (height <= 790px) {
  .heading {
    margin-bottom: 18px;
  }

  .mode {
    margin-bottom: 17px;
  }

  .heading h1 {
    font-size: 25px;
  }

  .account-form :deep(.el-form-item__label) {
    margin-bottom: 5px;
  }

  .options {
    margin-bottom: 14px;
  }

  .divider {
    margin: 19px 0 12px;
  }
}

@media (width <= 370px) {
  .alternatives button {
    flex-direction: column;
    font-size: 13px;
  }
}
</style>
