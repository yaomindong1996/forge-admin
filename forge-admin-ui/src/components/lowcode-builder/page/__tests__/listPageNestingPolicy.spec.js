import { describe, expect, it } from 'vitest'
import {
  LIST_PAGE_NEST_MAX_DEPTH,
  canNestContainerInto,
  filterChildBlockTypes,
  getContainerNestDepth,
  isTopLevelBlockId,
} from '../listPageNestingPolicy.js'

describe('listPageNestingPolicy', () => {
  const blocks = [
    {
      id: 'card_1',
      blockType: 'card',
      children: [
        { id: 'inner_1', blockType: 'stats-strip' },
        {
          id: 'card_2',
          blockType: 'card',
          children: [
            {
              id: 'card_3',
              blockType: 'panel-box',
              children: [
                { id: 'card_4', blockType: 'card', children: [] },
              ],
            },
          ],
        },
      ],
    },
    { id: 'panel_1', blockType: 'panel-box' },
  ]

  it('exposes maxDepth=4 for up to four container levels', () => {
    expect(LIST_PAGE_NEST_MAX_DEPTH).toBe(4)
  })

  it('detects top-level block ids', () => {
    expect(isTopLevelBlockId(blocks, 'card_1')).toBe(true)
    expect(isTopLevelBlockId(blocks, 'inner_1')).toBe(false)
  })

  it('computes container nest depth along the path', () => {
    expect(getContainerNestDepth(blocks, 'card_1')).toBe(1)
    expect(getContainerNestDepth(blocks, 'card_2')).toBe(2)
    expect(getContainerNestDepth(blocks, 'card_3')).toBe(3)
    expect(getContainerNestDepth(blocks, 'card_4')).toBe(4)
    expect(getContainerNestDepth(blocks, 'inner_1')).toBe(0)
    expect(getContainerNestDepth(blocks, 'missing')).toBe(0)
  })

  it('allows nesting until maxDepth and blocks deeper containers', () => {
    expect(canNestContainerInto(blocks, 'card_1')).toBe(true)
    expect(canNestContainerInto(blocks, 'card_2')).toBe(true)
    expect(canNestContainerInto(blocks, 'card_3')).toBe(true)
    expect(canNestContainerInto(blocks, 'card_4')).toBe(false)
    expect(canNestContainerInto(blocks, 'inner_1')).toBe(false)
    expect(canNestContainerInto(blocks, 'card_3', 3)).toBe(false)
  })

  it('filters palette so depth-capped selection cannot pick another container', () => {
    const catalog = [
      { title: '卡片', blockType: 'card' },
      { title: '统计条', blockType: 'stats-strip' },
      { title: '隐藏', blockType: 'x', hidden: true },
    ]
    const atLeaf = filterChildBlockTypes(catalog, {
      selectedBlockId: 'card_4',
      blocks,
      layoutType: 'crud',
    })
    expect(atLeaf.map(item => item.blockType)).toEqual(['stats-strip'])

    const atMid = filterChildBlockTypes(catalog, {
      selectedBlockId: 'card_2',
      blocks,
      layoutType: 'crud',
    })
    expect(atMid.map(item => item.blockType)).toEqual(['card', 'stats-strip'])

    const nonContainer = filterChildBlockTypes(catalog, {
      selectedBlockId: 'inner_1',
      blocks,
      layoutType: 'crud',
    })
    expect(nonContainer.map(item => item.blockType)).toEqual(['stats-strip'])
  })
})
