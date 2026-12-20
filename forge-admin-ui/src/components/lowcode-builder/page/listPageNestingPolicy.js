/**
 * 列表自由画布嵌套策略（从 ListPageGridDesigner 抽出，便于单测）。
 * maxDepth=4：画布 > 容器…最多四层容器；更深禁止再塞容器。
 */

import { resolveNestedBlocks } from './blockTree.js'

export const LIST_PAGE_NEST_MAX_DEPTH = 4

export const NESTED_CONTAINER_BLOCK_TYPES = [
  'card',
  'panel-box',
  'tabs',
  'grid-layout',
  'box-layout',
]

export function isNestedContainerBlockType(blockType = '') {
  return NESTED_CONTAINER_BLOCK_TYPES.includes(blockType)
}

/** 顶层块：直接挂在画布 items 上 */
export function isTopLevelBlockId(blocks = [], id = '') {
  if (!id)
    return false
  return (Array.isArray(blocks) ? blocks : []).some(block => block?.id === id)
}

/**
 * 容器嵌套深度：顶层容器 = 1；其子容器 = 2…；找不到或非容器路径返回 0。
 * 仅统计容器类型祖先（children / tabs / cells）。
 */
export function getContainerNestDepth(blocks = [], id = '') {
  if (!id)
    return 0
  const walk = (list = [], depth = 0) => {
    for (const block of list || []) {
      if (!block?.id)
        continue
      const isContainer = isNestedContainerBlockType(block.blockType)
      const nextDepth = isContainer ? depth + 1 : depth
      if (block.id === id)
        return isContainer ? nextDepth : 0
      const nested = walk(resolveNestedBlocks(block), nextDepth)
      if (nested > 0)
        return nested
    }
    return 0
  }
  return walk(Array.isArray(blocks) ? blocks : [], 0)
}

/**
 * 是否允许把 container 类型拖进 targetContainerId。
 * 新容器深度 = 目标深度 + 1，须 ≤ maxDepth。
 */
export function canNestContainerInto(blocks = [], targetContainerId = '', maxDepth = LIST_PAGE_NEST_MAX_DEPTH) {
  if (!targetContainerId || maxDepth < 1)
    return false
  const targetDepth = getContainerNestDepth(blocks, targetContainerId)
  if (targetDepth < 1)
    return false
  return targetDepth + 1 <= maxDepth
}

export function filterChildBlockTypes(catalog = [], {
  selectedBlockId = '',
  blocks = [],
  layoutType = '',
  maxDepth = LIST_PAGE_NEST_MAX_DEPTH,
} = {}) {
  const allowContainer = canNestContainerInto(blocks, selectedBlockId, maxDepth)
  return (Array.isArray(catalog) ? catalog : [])
    .filter(item => !item.unique && !item.hidden)
    .filter(item => allowContainer || !isNestedContainerBlockType(item.blockType))
    .filter(item => !item.onlyFor || item.onlyFor.includes(layoutType))
}
