import { defineStore } from 'pinia'
import { ref, watch } from 'vue'
import { useNavigationWidthsStore } from './navigationWidths'

export const useNavigationMenuStore = defineStore('navigation-menu', () => {
  const widths = useNavigationWidthsStore()
  const choices = ref(new Map())
  watch(() => widths.identityKey, () => choices.value.clear(), { flush: 'sync' })

  function groupChoice(scope, key) {
    return choices.value.get(scope)?.get(key)
  }

  function setGroupChoice(scope, key, expanded) {
    if (!choices.value.has(scope))
      choices.value.set(scope, new Map())
    choices.value.get(scope).set(key, expanded)
  }

  return { groupChoice, setGroupChoice }
})
