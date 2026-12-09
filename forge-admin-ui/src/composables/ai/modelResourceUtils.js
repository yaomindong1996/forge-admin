const modelTypePatterns = [
  ['embedding', /embed/],
  ['rerank', /rerank|re-rank|cross-encoder/],
  ['video_generation', /t2v|i2v|video-gen|videogen|maku/],
  ['image_generation', /t2i|i2i|dall-e|dalle|imagen|flux|midjourney|stable-diffusion|sdxl|cogview|wanx/],
  ['video_understanding', /video/],
  ['asr', /whisper|asr|speech-to-text|paraformer|sensevoice/],
  ['tts', /tts|speech-to-speech|speech-synthesis|cosyvoice|sambert/],
  ['audio_understanding', /audio/],
  ['vision', /vl|vision/],
]

export function inferModelType(modelId) {
  if (!modelId)
    return 'chat'
  const lower = modelId.toLowerCase()
  return modelTypePatterns.find(([, pattern]) => pattern.test(lower))?.[0] || 'chat'
}

export function createProviderForm() {
  return {
    providerName: '',
    providerType: null,
    adapterCode: 'openai_compatible',
    logo: '',
    baseUrl: '',
    apiKey: '',
    isDefault: '0',
    status: '0',
    remark: '',
  }
}

export function createModelForm(providerId = null) {
  return {
    providerId,
    modelType: null,
    modelId: '',
    modelName: '',
    icon: '',
    maxTokens: null,
    contextWindow: null,
    inputPricePerMillionCent: null,
    outputPricePerMillionCent: null,
    capabilityCodes: [],
    sortOrder: 0,
    isDefault: '0',
    status: '0',
    description: '',
  }
}

export function providerInitial(provider) {
  return (provider?.providerName || '?').trim().charAt(0).toUpperCase()
}

export function providerModelCount(provider) {
  if (Array.isArray(provider?.models))
    return provider.models.length
  if (!provider?.models)
    return 0
  try {
    const models = JSON.parse(provider.models)
    return Array.isArray(models) ? models.length : 0
  }
  catch {
    return 0
  }
}

export function formatProviderTime(value) {
  if (!value)
    return '—'
  return String(value).replace('T', ' ').slice(0, 16)
}

export function modelCapabilityPresentation(model) {
  if (model.modelType === 'embedding')
    return { icon: 'i-lucide:layers-3', tone: 'knowledge', usage: '用于知识向量化' }
  if (model.modelType === 'rerank')
    return { icon: 'i-lucide:list-filter', tone: 'ranking', usage: '用于候选重排' }
  if (['vision', 'video_understanding', 'audio_understanding'].includes(model.modelType))
    return { icon: 'i-lucide:scan-eye', tone: 'knowledge', usage: '用于多模态理解' }
  if (['asr', 'tts'].includes(model.modelType))
    return { icon: 'i-lucide:audio-lines', tone: 'knowledge', usage: '用于语音处理' }
  return {
    icon: 'i-lucide:messages-square',
    tone: 'dialogue',
    usage: model.maxTokens ? `输出上限 ${Number(model.maxTokens).toLocaleString()}` : '按服务端默认输出上限',
  }
}
