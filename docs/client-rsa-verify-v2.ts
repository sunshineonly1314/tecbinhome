/**
 * RSA 双签名验证模块（v2 - 支持密钥轮换）
 *
 * 服务端响应现在同时返回:
 *   signature   - v1 私钥签名（兼容老客户端）
 *   signatureV2 - v2 私钥签名（新客户端优先使用，v2 未配置时为 null/不返回）
 *
 * 验签策略:
 *   1. 优先验 signatureV2（如果存在） → 用 v2 公钥
 *   2. 回退验 signature → 用 v1 公钥
 *   3. 两个都验不过 → 失败
 *
 * 客户端三处（rsa-verify.ts、token.ts、native/rsa_verify.cc）统一按此逻辑适配
 */

import * as crypto from 'crypto';

// ============================================================================
// 公钥配置
// ============================================================================

/** v2 公钥（新密钥，2026-03 生成） */
const RSA_PUBLIC_KEY_V2 =
  'MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAuB00UMEJdP/XxmCJDGC5' +
  'x7DsZEJpWG2Gx+p8RmkMsoPh/eiWcwkSrO62Ijg3jrOO5i8UnZGzM1jzDEBdB8G' +
  'sg0ADa9LkRHdNTSYpxE2hCyvvSMLfYX4i1yp0ucFO0PTmECMXSTg0/pxTPpI1GwG' +
  'K6rqH/3HjytryUlfAI4eRMmn1c2zQimXi49CgXzTMDOY8oTTaqeD7XQtAVCklO1p' +
  'gj0FDTjxSFGC9xnXU5ooW9IQXjyW3jZZLbxbgd8elGJD1EUYrHFa1xYF8r5yUr7G' +
  'AmoWQ5xD2iEun3ykFZZ1pYso9ybBpPXXp8mIxD5+/JGaYirHpH/7JjKs5aTOCDaO' +
  'ZAQIDAQAB';

/** v1 公钥（旧密钥，2026-02 生成） */
const RSA_PUBLIC_KEY_V1 =
  'MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAkDtHShdtjfCopovpCcIR' +
  'hiyFHopWsclr+7JQ+c4Iz2NIdWrCoAkSUTSp24fJXmVQh27m8Eq9JvGX/wMpQ8H6' +
  '++IpO06BXCyk1gYqf8Qqa6CdGMQ0aygCq6aTebQQqDBGICH7u985fkdTRDz62xyG' +
  'UbYKIJPZkRycZCGZ5pMvwhxKcSZ6ifpGuBhAlxLqHpax9sUgstWWBOMWEr7SpbL0' +
  'BE081ASxkXuQSSGDQFQzUZ98ZoVoYOmneIjU/6JHOAhLDA1R9qEy7KKpb3FV0DQm' +
  'PWgG9tgLZk1M7yp3xitO98ZrMtWLmNNPUtQvfM1vlvRI7It0BoGVnPq5P+9dvzmS' +
  'nQIDAQAB';

/** 服务器时间允许偏差（5 分钟） */
const SERVER_TIME_TOLERANCE_MS = 5 * 60 * 1000;

// ============================================================================
// 类型
// ============================================================================

export interface LicenseVerifyResponse {
  valid: boolean;
  errorCode?: number;
  errorMessage?: string;
  license?: {
    tier: string;
    tierName: string;
    expiresAt: string;
    daysRemaining: number;
    keyType: string;
    features: string[];
  };
  serverTime: number;
  signature?: string;
  signatureV2?: string;  // 新字段：v2 私钥签名
}

export interface HeartbeatResponse {
  valid: boolean;
  daysRemaining?: number;
  serverTime: number;
  tierLimit?: string;
  revoked?: boolean;
  signature?: string;
  signatureV2?: string;  // 新字段
}

export interface TokenData {
  tokenId: string;
  licenseKey: string;
  deviceId: string;
  issuedAt: number;
  expiresAt: number;
  allowedFeatures: string[];
  skillKey?: string;
  signature?: string;
  signatureV2?: string;  // 新字段
}

export interface VerifyResult {
  valid: boolean;
  keyUsed?: 'v2' | 'v1';  // 哪把公钥验过的
  error?: string;
}

// ============================================================================
// 内部工具
// ============================================================================

function toPem(base64Key: string): string {
  return `-----BEGIN PUBLIC KEY-----\n${base64Key.match(/.{1,64}/g)?.join('\n')}\n-----END PUBLIC KEY-----`;
}

function rsaVerify(content: string, sig: string, pubKeyBase64: string): boolean {
  try {
    const pem = toPem(pubKeyBase64);
    const verifier = crypto.createVerify('SHA256');
    verifier.update(content);
    return verifier.verify(pem, sig, 'base64');
  } catch {
    return false;
  }
}

function checkServerTime(serverTime: number): boolean {
  return Math.abs(Date.now() - serverTime) <= SERVER_TIME_TOLERANCE_MS;
}

/**
 * 双签名验证核心逻辑：
 *   优先 signatureV2 + v2公钥 → 回退 signature + v1公钥
 */
function verifyDual(
  content: string,
  signature?: string,
  signatureV2?: string,
): VerifyResult {
  // 优先验 v2
  if (signatureV2) {
    if (rsaVerify(content, signatureV2, RSA_PUBLIC_KEY_V2)) {
      return { valid: true, keyUsed: 'v2' };
    }
  }

  // 回退验 v1
  if (signature) {
    if (rsaVerify(content, signature, RSA_PUBLIC_KEY_V1)) {
      return { valid: true, keyUsed: 'v1' };
    }
  }

  // 都没有签名字段
  if (!signature && !signatureV2) {
    return { valid: false, error: '响应缺少签名' };
  }

  return { valid: false, error: '签名验证失败（v1/v2 均不通过）' };
}

// ============================================================================
// 对外接口
// ============================================================================

/**
 * 验证 /verify 接口响应
 * 签名内容: valid|tier|expiresAt|serverTime
 */
export function verifyLicenseResponse(resp: LicenseVerifyResponse): VerifyResult {
  if (!checkServerTime(resp.serverTime)) {
    return { valid: false, error: '服务器时间异常' };
  }

  let tier = '';
  let expiresAt = '';
  if (resp.valid && resp.license) {
    tier = resp.license.tier || '';
    expiresAt = resp.license.expiresAt || '';
    if (expiresAt && !expiresAt.endsWith('Z')) {
      expiresAt = expiresAt.replace(' ', 'T') + 'Z';
    }
  }

  const content = `${resp.valid}|${tier}|${expiresAt}|${resp.serverTime}`;
  return verifyDual(content, resp.signature, resp.signatureV2);
}

/**
 * 验证 /heartbeat 接口响应
 * 签名内容: valid|daysRemaining|serverTime|tierLimit|revoked
 */
export function verifyHeartbeatResponse(resp: HeartbeatResponse): VerifyResult {
  if (!checkServerTime(resp.serverTime)) {
    return { valid: false, error: '服务器时间异常' };
  }

  const content = `${resp.valid}|${resp.daysRemaining ?? 0}|${resp.serverTime}|${resp.tierLimit ?? ''}|${resp.revoked ?? false}`;
  return verifyDual(content, resp.signature, resp.signatureV2);
}

/**
 * 验证 /token 接口响应
 * 签名内容（新版）: tokenId|licenseKey|deviceId|issuedAt|expiresAt|features|skillKey
 * 签名内容（旧版）: tokenId|licenseKey|deviceId|issuedAt|expiresAt|features
 */
export function verifyTokenResponse(token: TokenData, hasSkillKey: boolean): VerifyResult {
  const features = token.allowedFeatures.join(',');

  let content: string;
  if (hasSkillKey && token.skillKey) {
    content = [token.tokenId, token.licenseKey, token.deviceId,
      token.issuedAt, token.expiresAt, features, token.skillKey].join('|');
  } else {
    content = [token.tokenId, token.licenseKey, token.deviceId,
      token.issuedAt, token.expiresAt, features].join('|');
  }

  return verifyDual(content, token.signature, token.signatureV2);
}

// ============================================================================
// 使用示例
// ============================================================================

/*
import { verifyLicenseResponse, verifyHeartbeatResponse, verifyTokenResponse } from './client-rsa-verify-v2';

// --- /verify ---
const verifyResp = await fetch('/api/v1/license/verify', { ... });
const verifyData = await verifyResp.json();
const vr = verifyLicenseResponse(verifyData.data);
if (!vr.valid) {
  console.error('verify 验签失败:', vr.error);
} else {
  console.log('verify 验签通过，使用密钥:', vr.keyUsed);  // 'v2' or 'v1'
}

// --- /heartbeat ---
const hbResp = await fetch('/api/v1/license/heartbeat', { ... });
const hbData = await hbResp.json();
const hr = verifyHeartbeatResponse(hbData.data);
if (!hr.valid) {
  console.error('heartbeat 验签失败:', hr.error);
}

// --- /token ---
const tokenResp = await fetch('/api/v1/license/token', { ... });
const tokenData = await tokenResp.json();
const tr = verifyTokenResponse(tokenData.data.token, true);  // true = 新版客户端
if (!tr.valid) {
  console.error('token 验签失败:', tr.error);
}
*/
