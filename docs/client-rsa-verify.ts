/**
 * RSA 签名验证模块
 * 
 * 用于验证服务端响应的真实性，防止中间人攻击和响应伪造
 * 
 * 使用方法：
 * 1. 将此文件放到客户端项目 src/license/rsa-verify.ts
 * 2. 确保公钥已配置（从服务端获取）
 * 3. 调用 verifyLicenseResponse 或 verifyHeartbeatResponse
 */

import * as crypto from 'crypto';

// ============================================================================
// 配置区域 - 公钥（从服务端获取后更新）
// ============================================================================

/**
 * 是否启用 RSA 验证
 * 在服务端完成部署后改为 true
 */
export const enableRsaVerify = true;

/**
 * 服务端公钥（Base64 编码）
 * 支持多个公钥，按优先级顺序尝试验证（新密钥优先）
 *
 * 更新时间: 2026-03-02
 */
const RSA_PUBLIC_KEYS: Array<{ key: string; label: string }> = [
  {
    label: 'v2-2026-03',
    key: 'MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAuB00UMEJdP/XxmCJDGC5x7DsZEJpWG2Gx+p8RmkMsoPh/eiWcwkSrO62Ijg3jrOO5i8UnZGzM1jzDEBdB8Gsg0ADa9LkRHdNTSYpxE2hCyvvSMLfYX4i1yp0ucFO0PTmECMXSTg0/pxTPpI1GwGK6rqH/3HjytryUlfAI4eRMmn1c2zQimXi49CgXzTMDOY8oTTaqeD7XQtAVCklO1pgj0FDTjxSFGC9xnXU5ooW9IQXjyW3jZZLbxbgd8elGJD1EUYrHFa1xYF8r5yUr7GAmoWQ5xD2iEun3ykFZZ1pYso9ybBpPXXp8mIxD5+/JGaYirHpH/7JjKs5aTOCDaOZAQIDAQAB',
  },
  {
    label: 'v1-2026-02',
    key: 'MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAkDtHShdtjfCopovpCcIRhiyFHopWsclr+7JQ+c4Iz2NIdWrCoAkSUTSp24fJXmVQh27m8Eq9JvGX/wMpQ8H6++IpO06BXCyk1gYqf8Qqa6CdGMQ0aygCq6aTebQQqDBGICH7u985fkdTRDz62xyGUbYKIJPZkRycZCGZ5pMvwhxKcSZ6ifpGuBhAlxLqHpax9sUgstWWBOMWEr7SpbL0BE081ASxkXuQSSGDQFQzUZ98ZoVoYOmneIjU/6JHOAhLDA1R9qEy7KKpb3FV0DQmPWgG9tgLZk1M7yp3xitO98ZrMtWLmNNPUtQvfM1vlvRI7It0BoGVnPq5P+9dvzmSnQIDAQAB',
  },
];

/**
 * 服务端时间允许的偏差（毫秒）
 * 默认 5 分钟，防止重放攻击
 */
const SERVER_TIME_TOLERANCE_MS = 5 * 60 * 1000;

// ============================================================================
// 类型定义
// ============================================================================

/**
 * License 验证响应
 */
export interface LicenseVerifyResponse {
  valid: boolean;
  errorCode?: number;
  errorMessage?: string;
  license?: {
    tier: string;
    tierName: string;
    expiresAt: string;  // ISO8601 格式
    daysRemaining: number;
    keyType: string;
    features: string[];
  };
  device?: {
    deviceId: string;
    deviceLimit: number;
    boundDevices: number;
    isCurrentBound: boolean;
  };
  serverTime: number;
  signature?: string;
}

/**
 * Heartbeat 响应
 */
export interface HeartbeatResponse {
  valid: boolean;
  daysRemaining?: number;
  serverTime: number;
  errorCode?: number;
  errorMessage?: string;
  signature?: string;
}

/**
 * 验证结果
 */
export interface VerifyResult {
  valid: boolean;
  error?: string;
}

// ============================================================================
// 核心验证函数
// ============================================================================

/**
 * 将 Base64 公钥转换为 PEM 格式
 */
function toPem(base64Key: string): string {
  return `-----BEGIN PUBLIC KEY-----\n${base64Key.match(/.{1,64}/g)?.join('\n')}\n-----END PUBLIC KEY-----`;
}

/**
 * 验证 RSA 签名（支持多公钥，按顺序尝试）
 * 任意一个公钥验证通过即返回 true
 */
function verifySignature(content: string, signature: string): boolean {
  for (const { key, label } of RSA_PUBLIC_KEYS) {
    try {
      const pem = toPem(key);
      const verifier = crypto.createVerify('SHA256');
      verifier.update(content);
      if (verifier.verify(pem, signature, 'base64')) {
        console.debug(`[RSA] 签名验证通过 (${label})`);
        return true;
      }
    } catch (error) {
      // 当前公钥验证失败，继续尝试下一个
    }
  }
  console.error('[RSA] 所有公钥均验证失败');
  return false;
}

/**
 * 验证服务器时间（防重放攻击）
 */
function verifyServerTime(serverTime: number): boolean {
  const now = Date.now();
  const diff = Math.abs(now - serverTime);
  
  if (diff > SERVER_TIME_TOLERANCE_MS) {
    console.warn(`[RSA] 服务器时间偏差过大: ${diff}ms (允许 ${SERVER_TIME_TOLERANCE_MS}ms)`);
    return false;
  }
  
  return true;
}

// ============================================================================
// 对外接口
// ============================================================================

/**
 * 验证 /verify 接口响应
 * 
 * 签名格式: valid|tier|expiresAt|serverTime
 * 示例: true|basic|2026-12-31T23:59:59Z|1706947200000
 */
export function verifyLicenseResponse(response: LicenseVerifyResponse): VerifyResult {
  // 未启用 RSA 验证，直接通过
  if (!enableRsaVerify) {
    return { valid: true };
  }
  
  // 检查是否有签名
  if (!response.signature) {
    console.warn('[RSA] 响应缺少签名字段');
    return { valid: false, error: '响应缺少签名' };
  }
  
  // 验证服务器时间
  if (!verifyServerTime(response.serverTime)) {
    return { valid: false, error: '服务器时间异常' };
  }
  
  // 构建签名内容
  let tier = '';
  let expiresAt = '';
  
  if (response.valid && response.license) {
    tier = response.license.tier || '';
    expiresAt = response.license.expiresAt || '';
    
    // 服务端签名时使用 ISO_INSTANT 格式（带 Z），但 JSON 序列化的 LocalDateTime 没有 Z
    // 需要手动添加 Z 以匹配服务端签名内容
    if (expiresAt && !expiresAt.endsWith('Z')) {
      expiresAt = expiresAt.replace(' ', 'T') + 'Z';
    }
  }
  
  const signContent = `${response.valid}|${tier}|${expiresAt}|${response.serverTime}`;
  
  // 验证签名
  const isValid = verifySignature(signContent, response.signature);
  
  if (!isValid) {
    console.error('[RSA] 签名验证失败');
    console.debug('[RSA] 签名内容:', signContent);
    console.debug('[RSA] 签名值:', response.signature);
    return { valid: false, error: '签名验证失败' };
  }
  
  console.debug('[RSA] 签名验证通过');
  return { valid: true };
}

/**
 * 验证 /heartbeat 接口响应
 * 
 * 签名格式: valid|daysRemaining|serverTime
 * 示例: true|30|1706947200000
 */
export function verifyHeartbeatResponse(response: HeartbeatResponse): VerifyResult {
  // 未启用 RSA 验证，直接通过
  if (!enableRsaVerify) {
    return { valid: true };
  }
  
  // 检查是否有签名
  if (!response.signature) {
    console.warn('[RSA] 响应缺少签名字段');
    return { valid: false, error: '响应缺少签名' };
  }
  
  // 验证服务器时间
  if (!verifyServerTime(response.serverTime)) {
    return { valid: false, error: '服务器时间异常' };
  }
  
  // 构建签名内容
  const daysRemaining = response.daysRemaining ?? 0;
  const signContent = `${response.valid}|${daysRemaining}|${response.serverTime}`;
  
  // 验证签名
  const isValid = verifySignature(signContent, response.signature);
  
  if (!isValid) {
    console.error('[RSA] Heartbeat 签名验证失败');
    console.debug('[RSA] 签名内容:', signContent);
    return { valid: false, error: '签名验证失败' };
  }
  
  console.debug('[RSA] Heartbeat 签名验证通过');
  return { valid: true };
}

// ============================================================================
// 使用示例
// ============================================================================

/*
// 在 license 验证逻辑中使用：

import { verifyLicenseResponse, verifyHeartbeatResponse } from './rsa-verify';

// 调用 /verify 接口后
const response = await fetch('/api/v1/license/verify', { ... });
const data = await response.json();

// 验证响应签名
const verifyResult = verifyLicenseResponse(data.data);
if (!verifyResult.valid) {
  console.error('响应验证失败:', verifyResult.error);
  // 处理验证失败的情况（可能是中间人攻击）
  return;
}

// 响应验证通过，继续处理业务逻辑
if (data.data.valid) {
  // 授权有效
} else {
  // 授权无效
}
*/
