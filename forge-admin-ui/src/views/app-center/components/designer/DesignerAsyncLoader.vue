<template>
  <div class="designer-async-loader" :class="{ 'is-overlay': overlay }" role="status" aria-live="polite">
    <div class="loader-panel">
      <div class="loader-glyph" aria-hidden="true">
        <i class="i-lucide:workflow" />
      </div>
      <div class="loader-copy">
        <strong>{{ title }}</strong>
        <span>{{ description }}</span>
      </div>
      <div class="loader-track">
        <span class="loader-segment" />
      </div>
    </div>
  </div>
</template>

<script setup>
defineProps({
  title: {
    type: String,
    default: '正在打开设计器',
  },
  description: {
    type: String,
    default: '首次加载需要准备组件资源',
  },
  overlay: {
    type: Boolean,
    default: false,
  },
})
</script>

<style scoped>
.designer-async-loader {
  display: flex;
  justify-content: center;
  width: min(360px, 100%);
  margin: 56px auto;
}

.designer-async-loader.is-overlay {
  /* 占满父级（全屏设计器壳），避免被 flex stretch 成竖条手机框 */
  flex: 1 1 auto;
  align-self: stretch;
  width: 100%;
  min-height: 100%;
  margin: 0;
  align-items: center;
  padding: 24px 16px;
  background: var(--bg-secondary, #f6f8fb);
}

.loader-panel {
  display: grid;
  gap: 14px;
  width: 100%;
  padding: 14px 16px;
  border: 1px solid var(--border-light);
  border-radius: 6px;
  background: var(--bg-primary, #fff);
}

.designer-async-loader.is-overlay .loader-panel {
  width: min(300px, 100%);
  padding: 28px 22px 22px;
  border-radius: 8px;
  text-align: center;
  box-shadow: 0 1px 2px rgb(15 23 42 / 4%);
}

.loader-glyph {
  display: none;
}

.designer-async-loader.is-overlay .loader-glyph {
  display: grid;
  place-items: center;
  width: 48px;
  height: 48px;
  margin: 0 auto;
  border-radius: 12px;
  color: var(--primary-color, #2563eb);
  background: color-mix(in srgb, var(--primary-color, #2563eb) 10%, #fff);
  font-size: 22px;
}

.loader-copy {
  display: grid;
  gap: 4px;
  min-width: 0;
}

.designer-async-loader.is-overlay .loader-copy {
  gap: 6px;
  justify-items: center;
}

.loader-copy strong {
  color: var(--text-primary, #18181b);
  font-size: 13px;
  font-weight: 600;
  line-height: 20px;
}

.designer-async-loader.is-overlay .loader-copy strong {
  font-size: 15px;
  line-height: 22px;
}

.loader-copy span {
  color: var(--text-tertiary);
  font-size: 12px;
  line-height: 18px;
}

.designer-async-loader.is-overlay .loader-copy span {
  max-width: 24em;
}

.loader-track {
  position: relative;
  height: 3px;
  overflow: hidden;
  border-radius: 999px;
  background: var(--bg-tertiary, #eef2f7);
}

.designer-async-loader.is-overlay .loader-track {
  width: 72%;
  margin: 4px auto 0;
  height: 4px;
}

.loader-segment {
  position: absolute;
  top: 0;
  left: -40%;
  height: 100%;
  width: 40%;
  border-radius: inherit;
  background: var(--primary-color, #2563eb);
  animation: loader-slide 1.4s ease-in-out infinite;
}

@keyframes loader-slide {
  0% {
    transform: translateX(0);
  }

  100% {
    transform: translateX(350%);
  }
}
</style>
