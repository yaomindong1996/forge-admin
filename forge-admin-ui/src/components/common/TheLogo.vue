<template>
  <router-link :to="homePath" class="logo-container" :class="{ 'has-light-ink': lightInk }">
    <AuthImage
      :src="tenantStore.systemLogo" :fallback="defaultLogo" :lazy="false"
      alt="系统标志" img-class="logo-image" @load="inspectLogo"
    />
  </router-link>
</template>

<script setup>
import { computed, ref } from 'vue'
import defaultLogo from '@/assets/images/logo.png'
import { useTenantStore } from '@/store'
import { getHomePath } from '@/utils/home-path'
import AuthImage from './AuthImage.vue'

const props = defineProps({ surface: String })
const tenantStore = useTenantStore()
const homePath = computed(() => getHomePath())
const lightInk = ref(false)

function inspectLogo(image) {
  lightInk.value = false
  if (props.surface !== 'sidebar' || !tenantStore.systemLogo || !image)
    return
  // 小图采样仅为透明白字 Logo 加衬底，保留原图和失败回退。
  const size = 24
  try {
    const canvas = document.createElement('canvas')
    canvas.width = size
    canvas.height = size
    const context = canvas.getContext('2d', { willReadFrequently: true })
    context.drawImage(image, 0, 0, size, size)
    const { data } = context.getImageData(0, 0, size, size)
    let transparent = 0
    let white = 0
    for (let index = 0; index < data.length; index += 4) {
      if (data[index + 3] < 40)
        transparent++
      else if (data[index] > 225 && data[index + 1] > 225 && data[index + 2] > 225)
        white++
    }
    const total = size * size
    lightInk.value = transparent > total * 0.1 && white > (total - transparent) * 0.35 && white > 12
  }
  catch {
    // 跨域图像可能不允许采样，按原图显示。
  }
}
</script>

<style scoped>
.logo-container {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  cursor: pointer;
  flex-shrink: 0;
  border-radius: 4px;
  transition: opacity 0.16s ease;
}

.logo-container:hover {
  opacity: 0.86;
}

.logo-container.has-light-ink {
  background: var(--side-menu-logo-background, transparent);
}
.logo-container:focus-visible {
  outline: 2px solid currentColor;
  outline-offset: -2px;
}
.logo-container :deep(.logo-image) {
  display: block;
  max-width: 28px;
  max-height: 28px;
  object-fit: contain;
}
</style>
