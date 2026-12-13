<template>
  <!-- 个人设置与租户设置共用，空白布局只在个人设置中提供 -->
  <div class="layout-picker">
    <div class="layout-grid">
      <button
        v-for="item in options"
        :key="item.name"
        type="button"
        class="layout-card"
        :class="{ active: model === item.name }"
        :aria-pressed="model === item.name"
        @click="model = item.name"
      >
        <span v-if="model === item.name" class="layout-check" aria-hidden="true">
          <i class="i-lucide:check" />
        </span>
        <span class="layout-mini" :class="`layout-mini--${item.name}`" aria-hidden="true">
          <span class="mini-side" />
          <span class="mini-top" />
          <span class="mini-flyout" />
          <span class="mini-content" />
        </span>
        <span class="layout-title">{{ item.title }}</span>
        <small>{{ item.description }}</small>
      </button>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { layoutSettings } from '@/settings'

const props = defineProps({ tenant: Boolean })
const model = defineModel({ type: String, required: true })
// dropdown-menu 没有独立布局模块；应用门户由路由指定，不作为后台个人布局。
const options = computed(() => layoutSettings.layouts.filter((item) => {
  return !['dropdown-menu', 'app-portal'].includes(item.name) && (!props.tenant || item.name !== 'empty')
}))
</script>

<style scoped>
.layout-picker {
  container-type: inline-size;
}

.layout-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 10px;
  width: 100%;
}

.layout-card {
  position: relative;
  display: grid;
  gap: 8px;
  min-width: 0;
  padding: 12px;
  border: 1px solid var(--border-light, #e5e7eb);
  border-radius: 8px;
  background: var(--bg-primary, #fff);
  color: var(--text-secondary, #475569);
  font: inherit;
  text-align: left;
  cursor: pointer;
  transition:
    border-color 0.15s ease,
    background-color 0.15s ease,
    box-shadow 0.15s ease;
}

.layout-card:hover {
  border-color: color-mix(in srgb, var(--primary-color, #356de0) 45%, var(--border-light, #e5e7eb));
}

.layout-card.active {
  border-color: var(--primary-color, #356de0);
  border-width: 2px;
  padding: 11px;
  background: color-mix(in srgb, var(--primary-color, #356de0) 4%, var(--bg-primary, #fff));
  box-shadow: 0 0 0 1px color-mix(in srgb, var(--primary-color, #356de0) 12%, transparent);
}

.layout-check {
  position: absolute;
  top: 8px;
  right: 8px;
  z-index: 1;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 20px;
  height: 20px;
  border-radius: 999px;
  background: var(--primary-color, #356de0);
  color: #fff;
  box-shadow: 0 1px 3px rgb(15 23 42 / 16%);
}

.layout-check i {
  width: 12px;
  height: 12px;
}

.layout-title {
  display: block;
  color: var(--text-primary, #0f172a);
  font-size: 13px;
  font-weight: 600;
  line-height: 20px;
}

.layout-card.active .layout-title {
  color: var(--primary-color, #356de0);
}

.layout-card small {
  color: var(--text-tertiary, #94a3b8);
  font-size: 11px;
  line-height: 1.5;
}

.layout-mini {
  position: relative;
  height: 56px;
  overflow: hidden;
  border: 1px solid var(--border-light, #e5e7eb);
  border-radius: 6px;
  background: var(--bg-secondary, #f6f8fb);
}

.mini-side,
.mini-top,
.mini-content,
.mini-flyout {
  position: absolute;
  border-radius: 3px;
}

.mini-top {
  inset: 4px 4px auto 24%;
  height: 8px;
  background: color-mix(in srgb, var(--primary-color, #356de0) 28%, #fff);
}

.mini-side {
  inset: 4px auto 4px 4px;
  width: 16%;
  background: color-mix(in srgb, var(--primary-color, #356de0) 16%, #fff);
}

.mini-content {
  inset: 16px 4px 4px 24%;
  border: 1px solid color-mix(in srgb, var(--border-light, #e5e7eb) 80%, #cbd5e1);
  background: var(--bg-primary, #fff);
}

.layout-mini--business-workbench .mini-side,
.layout-mini--immersive .mini-side,
.layout-mini--top-menu .mini-side,
.layout-mini--empty .mini-side {
  display: none;
}

.layout-mini--business-workbench .mini-top,
.layout-mini--top-menu .mini-top,
.layout-mini--immersive .mini-top {
  left: 4px;
}

.layout-mini--business-workbench .mini-content,
.layout-mini--top-menu .mini-content,
.layout-mini--immersive .mini-content {
  left: 4px;
}

.layout-mini--simple .mini-top,
.layout-mini--bento .mini-top,
.layout-mini--empty .mini-top {
  display: none;
}

.layout-mini--simple .mini-content {
  top: 4px;
}

.layout-mini--empty .mini-content {
  inset: 4px;
}

.layout-mini--bento .mini-side {
  width: 8%;
}

.layout-mini--full .mini-side,
.layout-mini--full .mini-top {
  display: none;
}

.layout-mini--full .mini-content {
  inset: 4px;
}

.layout-mini--nexus .mini-side {
  inset: 8px auto 8px 8px;
  width: 18%;
  border-radius: 6px;
}

.layout-mini--nexus .mini-top {
  left: 30%;
  right: 8px;
}

.layout-mini--nexus .mini-content {
  left: 30%;
  right: 8px;
  bottom: 8px;
  border-radius: 6px;
}

.mini-flyout {
  display: none;
}

.layout-mini--side-flyout .mini-side {
  width: 12%;
}

.layout-mini--side-flyout .mini-flyout {
  display: block;
  inset: 16px auto 4px 18%;
  width: 22%;
  background: color-mix(in srgb, var(--primary-color, #356de0) 22%, #fff);
}

.layout-mini--side-flyout .mini-content {
  left: 42%;
}

.layout-mini--top-side-menu .mini-top {
  left: 4px;
}

.layout-mini--top-side-menu .mini-side {
  top: 16px;
}

.layout-card:focus-visible {
  outline: 2px solid var(--primary-color, #356de0);
  outline-offset: 2px;
}

@container (min-width: 340px) {
  .layout-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
@container (min-width: 580px) {
  .layout-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}
</style>
