import { request } from './http'

/**
 * 发送加密POST请求（兼容新的会话密钥加密体系）
 * @param {string} url - 请求地址
 * @param {object} data - 请求数据
 * @param {object} options - axios配置选项
 * @returns {Promise} 解密后的响应数据
 */
export function postEncrypt(url, data = {}, options = {}) {
  // 标记请求需要加密，由拦截器统一处理加解密
  return request.post(url, data, {
    ...options,
    encrypt: true,
  })
}

/**
 * 创建加密请求实例
 * @param {object} options - axios实例配置
 * @returns {object} 包含加密请求方法的对象
 */
export function createEncryptRequest(options = {}) {
  // 不要在模块顶层/工厂初始化时读取 request：
  // `@/utils` 桶导出顺序可能导致 http 尚未完成初始化（TDZ）。
  return {
    /**
     * 发送加密POST请求
     * @param {string} url - 请求地址
     * @param {object} data - 请求数据
     * @param {object} config - axios配置选项
     * @returns {Promise} 解密后的响应数据
     */
    postEncrypt(url, data = {}, config = {}) {
      return postEncrypt(url, data, { ...options, ...config })
    },
  }
}

// 默认导出仅暴露方法，避免 createEncryptRequest() 在模块求值阶段触发 request TDZ
export default {
  postEncrypt,
}
