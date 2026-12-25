import DOMPurify from 'dompurify'

const PURIFY_CONFIG = {
  USE_PROFILES: { html: true },
  ADD_ATTR: ['data-code', 'target', 'rel'],
  FORBID_TAGS: ['script', 'iframe', 'object', 'embed', 'form', 'base', 'link', 'meta'],
  FORBID_ATTR: ['srcdoc'],
}

export function escapeHtml(text) {
  return String(text ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;')
}

export function sanitizeHtml(html) {
  const raw = String(html ?? '')
  if (!raw)
    return ''
  if (typeof window === 'undefined')
    return escapeHtml(raw)
  return DOMPurify.sanitize(raw, PURIFY_CONFIG)
}
