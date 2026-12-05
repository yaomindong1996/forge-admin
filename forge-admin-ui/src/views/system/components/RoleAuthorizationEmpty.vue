<script setup>
import { NEmpty } from 'naive-ui'
import fieldsImage from '@/assets/illustrations/authorization/fields.png'
import navigationImage from '@/assets/illustrations/authorization/navigation.png'
import rolesImage from '@/assets/illustrations/authorization/roles.png'

defineProps({
  scene: { type: String, required: true },
  title: { type: String, required: true },
  description: { type: String, default: '' },
  compact: { type: Boolean, default: false },
})

const illustrations = { roles: rolesImage, navigation: navigationImage, fields: fieldsImage }
</script>

<template>
  <NEmpty
    class="role-authorization-empty"
    :class="{ 'is-compact': compact }"
    :description="title"
    :size="compact ? 'small' : 'medium'"
  >
    <template #icon>
      <img :src="illustrations[scene]" width="132" height="88" alt="" draggable="false">
    </template>
    <template v-if="description || $slots.extra" #extra>
      <p v-if="description" class="role-authorization-empty__description">
        {{ description }}
      </p>
      <slot name="extra" />
    </template>
  </NEmpty>
</template>

<style scoped>
.role-authorization-empty {
  padding: 16px 12px;
}

.role-authorization-empty :deep(.n-empty__icon) {
  width: 132px;
  height: 88px;
  margin-bottom: 6px;
}

.role-authorization-empty.is-compact :deep(.n-empty__icon) {
  width: 90px;
  height: 60px;
}

.role-authorization-empty img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: contain;
}

.role-authorization-empty :deep(.n-empty__description) {
  color: var(--text-secondary);
  text-align: center;
}

.role-authorization-empty__description {
  max-width: 320px;
  margin: 0 0 8px;
  color: var(--text-tertiary);
  text-align: center;
}
</style>
