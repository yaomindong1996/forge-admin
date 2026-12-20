<script setup>
import { computed } from 'vue'

const props = defineProps({
  link: { type: Object, default: null },
  size: { type: Object, required: true },
})

const points = computed(() => props.link?.points?.map(({ x, y }) => `${x},${y}`).join(' '))
</script>

<template>
  <svg
    v-if="points"
    class="link-preview"
    aria-hidden="true"
    :width="size.width"
    :height="size.height"
    :viewBox="`0 0 ${size.width} ${size.height}`"
  >
    <polyline
      :points="points"
      fill="none"
      stroke="currentColor"
      stroke-width="2"
      stroke-dasharray="6 4"
      stroke-linecap="round"
      stroke-linejoin="round"
    />
    <circle
      :cx="link.tip.x"
      :cy="link.tip.y"
      :r="link.hoveredId ? 5 : 3.5"
      fill="var(--bg-primary, #fff)"
      stroke="currentColor"
      stroke-width="2"
    />
  </svg>
</template>

<style scoped>
.link-preview {
  position: absolute;
  inset: 0 auto auto 0;
  z-index: 50;
  overflow: visible;
  color: var(--primary-color, #356de0);
  pointer-events: none;
}
</style>
