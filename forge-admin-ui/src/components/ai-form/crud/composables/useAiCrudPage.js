import { applyAiCrudPagePart1 } from './useAiCrudPage.part1.js'
import { applyAiCrudPagePart2 } from './useAiCrudPage.part2.js'
import { applyAiCrudPagePart3 } from './useAiCrudPage.part3.js'

export function useAiCrudPage(props, emit) {
  let api = applyAiCrudPagePart1(props, emit)
  api = applyAiCrudPagePart2(props, emit, api)
  api = applyAiCrudPagePart3(props, emit, api)
  // Strip cross-part plumbing so Vue setup() does not expose internal keys.
  const { __impl, mut, props: _props, emit: _emit, ...publicApi } = api
  return publicApi
}
