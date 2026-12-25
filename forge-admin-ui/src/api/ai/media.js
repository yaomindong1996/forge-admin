import { request } from '@/utils/request'

export function imageGenerateGetResult(id, config = {}) {
  return request.get(`/ai/image-generate/${encodeURIComponent(id)}`, config)
}
