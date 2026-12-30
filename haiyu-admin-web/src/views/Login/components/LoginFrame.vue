<template>
  <main class="gateway" :class="{ 'is-night': appStore.getIsDark }">
    <header class="masthead">
      <div class="signature">
        <img alt="" :src="brandMark" width="46" height="46" />
        <div>
          <div class="platform-title">{{ platformTitle }}</div>
          <div class="wordmark" aria-hidden="true">HAIYU TRAVEL</div>
        </div>
      </div>
      <div class="tools">
        <ThemeSwitch
          :model-value="appStore.getIsDark"
          @update:model-value="appStore.setIsDark($event)"
        />
        <span aria-hidden="true"></span>
        <LocaleDropdown color="var(--ink)" />
      </div>
    </header>

    <div class="panorama" aria-hidden="true"></div>
    <div class="motto" aria-hidden="true">{{ t('login.landscape') }}</div>
    <section class="panel" :aria-label="t('login.login')">
      <slot></slot>
    </section>
  </main>
</template>

<script setup lang="ts">
import { useAppStore } from '@/store/modules/app'
import { ThemeSwitch } from '@/layout/components/ThemeSwitch'
import { LocaleDropdown } from '@/layout/components/LocaleDropdown'
import { brandMark, platformTitle } from '@/utils/brand'

const appStore = useAppStore()
const { t } = useI18n()
</script>

<style scoped lang="scss">
.gateway {
  --ink: var(--el-text-color-primary);
  --accent: var(--el-color-primary);
  --muted: var(--el-text-color-secondary);
  --surface: rgb(255 255 255 / 95%);
  --field: var(--el-bg-color);
  --track: var(--el-fill-color-light);
  --line: var(--el-border-color);
  --el-text-color-placeholder: #707f90;

  position: relative;
  display: flex;
  min-height: 100vh;
  min-height: 100dvh;
  padding: 94px clamp(48px, 6vw, 160px) 54px 0;
  font-family: 'PingFang SC', 'Microsoft YaHei UI', 'Microsoft YaHei', system-ui, sans-serif;
  color: var(--ink);
  background: linear-gradient(#e6ebf2, #f6f8fa 60%, #e0e6ed);
  box-sizing: border-box;
  isolation: isolate;
  align-items: center;
  justify-content: flex-end;
}

.panorama {
  position: absolute;
  z-index: -1;
  height: min(100%, 50vw);
  background: url('@/assets/yunxiu/silver.webp') center 62% / 100% auto no-repeat;
  transform: scaleX(-1);
  inset: 7% 0 0;
  mask-image: linear-gradient(transparent, black 32%, black 76%, transparent);
  margin-block: auto;
}

.masthead,
.signature,
.tools {
  display: flex;
  align-items: center;
}

.masthead {
  position: absolute;
  top: clamp(22px, 4.2vh, 60px);
  right: 4.3vw;
  left: 4.3vw;
  justify-content: space-between;
}

.signature {
  gap: 12px;
}

.platform-title {
  font-size: 21px;
  font-weight: 700;
  line-height: 1.35;
  letter-spacing: 0.05em;
}

.wordmark {
  margin-top: 3px;
  font:
    600 10px/1.25 Arial,
    sans-serif;
  letter-spacing: 0.36em;
}

.tools {
  padding: 6px 14px;
  background: #ffffff70;
  border: 1px solid #ffffff85;
  border-radius: 24px;
  gap: 14px;
  backdrop-filter: blur(12px);

  :deep(.el-switch) {
    --el-switch-off-color: #63798e;
    --el-switch-on-color: #91a9c2;
  }

  > span {
    width: 1px;
    height: 16px;
    background: currentcolor;
    opacity: 0.2;
  }
}

.motto {
  position: absolute;
  top: 21%;
  left: 6vw;
  font-family: var(--el-font-family);
  font-size: clamp(30px, 2.85vw, 74px);
  font-weight: 600;
  line-height: 1.3;
  letter-spacing: 0.06em;
  color: var(--ink);
  white-space: nowrap;

  &::after {
    display: block;
    width: 64px;
    height: 3px;
    margin-top: 22px;
    background: linear-gradient(90deg, #657e99, #c0cdd9);
    content: '';
  }
}

.panel {
  width: clamp(424px, 31vw, 476px);
  padding: 38px 42px 32px;
  background: var(--surface);
  border: 1px solid #ffffffba;
  border-radius: 14px;
  box-shadow:
    0 24px 80px #2d323e24,
    0 4px 16px #20242c0d;
  box-sizing: border-box;
  backdrop-filter: blur(20px);

  :deep(.el-input__wrapper) {
    min-height: 46px;
    padding: 0 14px;
    background: var(--field);
    border-radius: 7px;
    box-sizing: border-box;
  }

  :deep(.el-input__prefix-inner) {
    font-size: 18px;
    color: var(--muted);
  }

  :deep(.el-input__inner) {
    font-size: 15px;
  }

  :deep(.el-button) {
    border-radius: 7px;
  }

  :deep(.el-button--primary) {
    min-height: 44px;
  }

  :deep(.el-divider__text) {
    color: var(--muted);
    background: var(--surface);
  }

  :deep(.el-form-item__error) {
    padding-top: 3px;
    font-size: 12px;
  }

  :deep(.el-form-item.is-error .el-input__wrapper) {
    box-shadow: 0 0 0 1px var(--el-color-danger) inset;
  }
}

.is-night {
  --surface: rgb(31 35 44 / 96%);
  --el-text-color-placeholder: #a4adbd;

  background: #161a21;

  .panorama {
    filter: brightness(0.45);
  }

  .tools {
    background: #20242cbc;
    border-color: #ffffff26;
  }

  .panel {
    border-color: #ffffff20;
  }
}

@media (aspect-ratio >= 19/10) {
  .panorama {
    background-position: center 68%;
  }
}

@media (width <= 1140px) {
  .gateway {
    padding-right: 5vw;
  }

  .panel {
    width: 400px;
    padding-inline: 34px;
  }

  .motto {
    left: 6vw;
  }
}

@media (width <= 890px) or (aspect-ratio <= 1/1) {
  .gateway {
    justify-content: center;
    align-items: start;
    padding: clamp(132px, 22vh, 210px) 16px 42px;
  }

  .panel {
    width: min(100%, 434px);
  }

  .motto {
    display: none;
  }

  .masthead {
    right: 5vw;
    left: 5vw;
  }

  .panorama {
    top: 0;
    height: 50vw;
    margin: 0;
    background-position: center top;
    transform: none;
    mask-image: linear-gradient(black 76%, transparent);
  }
}

@media (width <= 520px) {
  .gateway {
    padding: max(140px, 42vw) 14px max(36px, env(safe-area-inset-bottom));
  }

  .panel {
    padding: 28px 23px 24px;
    border-radius: 12px;
  }

  .masthead {
    top: max(20px, env(safe-area-inset-top));
  }

  .signature {
    gap: 8px;
  }

  .signature img {
    width: 37px;
    height: 37px;
  }

  .platform-title {
    font-size: 17px;
  }

  .wordmark {
    font-size: 8px;
  }

  .tools {
    gap: 9px;
    padding: 3px 9px;
  }

  .panel :deep(.el-input__inner) {
    font-size: 16px;
  }
}

@media (height <= 790px) and (width > 890px) {
  .gateway {
    padding-top: 80px;
    padding-bottom: 24px;
  }

  .masthead {
    top: 18px;
  }

  .panel {
    padding-block: 25px 22px;
  }
}
</style>
