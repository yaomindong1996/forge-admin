import { readFileSync } from 'node:fs'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import {
  applyRuntimeCryptoConfig,
  cryptoConfig,
  loadRuntimeCryptoConfig,
  normalizeRuntimeCryptoConfig,
  shouldEncrypt,
  updateCryptoConfig,
} from '../crypto-config'

function sourceUrl(relativePath) {
  return new URL(relativePath, import.meta.url)
}

describe('crypto runtime config', () => {
  beforeEach(() => {
    updateCryptoConfig({
      enabled: true,
      enableApiCrypto: true,
      enableFieldCrypto: true,
      algorithm: 'SM4',
      enableDynamicKey: true,
      enableReplay: false,
      secretKey: '',
      includePaths: [],
    })
  })

  it('disables browser API crypto when the global switch is off', () => {
    const normalized = applyRuntimeCryptoConfig({
      enabled: false,
      enableApiCrypto: true,
      enableDynamicKey: true,
      excludePaths: [],
    })

    expect(normalized.enabled).toBe(false)
    expect(shouldEncrypt('/system/user/page')).toBe(false)
    expect(normalized.excludePaths).toContain('/api/config/manage/crypto')
    expect(normalized.excludePaths).toContain('/crypto/config')
  })

  it('treats the API switch as an independent effective off switch', () => {
    applyRuntimeCryptoConfig({ enabled: true, enableApiCrypto: false })

    expect(cryptoConfig.enabled).toBe(true)
    expect(shouldEncrypt('/system/user/page')).toBe(false)
  })

  it('keeps a safe enabled default and drops all key material', () => {
    const normalized = normalizeRuntimeCryptoConfig({
      secretKey: 'must-not-reach-browser-state',
      rsaPrivateKey: 'private-key',
    })

    expect(normalized.enabled).toBe(true)
    expect(normalized.enableApiCrypto).toBe(true)
    expect(normalized).not.toHaveProperty('secretKey')
    expect(normalized).not.toHaveProperty('rsaPrivateKey')
  })

  it('does not downgrade the default when runtime config loading fails', async () => {
    const warn = vi.spyOn(console, 'warn').mockImplementation(() => {})
    const result = await loadRuntimeCryptoConfig(vi.fn().mockRejectedValue(new Error('offline')))

    expect(result).toBeNull()
    expect(cryptoConfig.enabled).toBe(true)
    warn.mockRestore()
  })
})

describe('crypto runtime config early prefetch', () => {
  beforeEach(() => {
    vi.resetModules()
    vi.unstubAllEnvs()
    vi.stubEnv('VITE_REQUEST_PREFIX', '/forge-api')
    delete window.__FORGE_EARLY_CRYPTO_CONFIG__
  })

  function jsonResponse(body, status = 200) {
    return {
      ok: status >= 200 && status < 300,
      status,
      json: async () => body,
    }
  }

  it('falls back to the prefixed config URL when early prefetch is not ok', async () => {
    const warn = vi.spyOn(console, 'warn').mockImplementation(() => {})
    window.__FORGE_EARLY_CRYPTO_CONFIG__ = Promise.resolve(jsonResponse({ code: 404 }, 404))
    const fetchImpl = vi.fn().mockResolvedValue(jsonResponse({
      code: 200,
      data: { enabled: false, enableApiCrypto: false, algorithm: 'AES' },
    }))

    const { loadRuntimeCryptoConfig: load, cryptoConfig: config } = await import('../crypto-config.js')
    const result = await load(fetchImpl)

    expect(fetchImpl).toHaveBeenCalledWith('/forge-api/crypto/config', expect.objectContaining({
      cache: 'no-store',
      credentials: 'same-origin',
    }))
    expect(result.enabled).toBe(false)
    expect(config.enableApiCrypto).toBe(false)
    expect(config.algorithm).toBe('AES')
    warn.mockRestore()
  })

  it('falls back when early prefetch returns HTML instead of JSON', async () => {
    const warn = vi.spyOn(console, 'warn').mockImplementation(() => {})
    window.__FORGE_EARLY_CRYPTO_CONFIG__ = Promise.resolve({
      ok: true,
      status: 200,
      json: async () => {
        throw new SyntaxError('Unexpected token <')
      },
    })
    const fetchImpl = vi.fn().mockResolvedValue(jsonResponse({
      code: 200,
      data: { enabled: true, enableApiCrypto: true, algorithm: 'SM4' },
    }))

    const { loadRuntimeCryptoConfig: load } = await import('../crypto-config.js')
    const result = await load(fetchImpl)

    expect(fetchImpl).toHaveBeenCalledTimes(1)
    expect(result.algorithm).toBe('SM4')
    warn.mockRestore()
  })

  it('reuses a successful early prefetch without a second request', async () => {
    window.__FORGE_EARLY_CRYPTO_CONFIG__ = Promise.resolve(jsonResponse({
      code: 200,
      data: { enabled: false, enableApiCrypto: false, algorithm: 'AES' },
    }))
    const fetchImpl = vi.fn()

    const { loadRuntimeCryptoConfig: load, cryptoConfig: config } = await import('../crypto-config.js')
    const result = await load(fetchImpl)

    expect(fetchImpl).not.toHaveBeenCalled()
    expect(result.enabled).toBe(false)
    expect(config.algorithm).toBe('AES')
  })

  it('prefetches crypto config through the Vite request prefix', () => {
    const htmlPath = join(dirname(fileURLToPath(sourceUrl('../../../../index.html'))), 'index.html')
    const html = readFileSync(htmlPath, 'utf8')

    expect(html).toContain('%VITE_REQUEST_PREFIX%')
    expect(html).toContain('/crypto/config')
    expect(html).not.toContain('fetch(\'/api/crypto/config\'')
  })
})
