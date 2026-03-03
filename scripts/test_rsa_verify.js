/**
 * RSA 签名验证测试脚本
 * 
 * 测试服务端 /verify 和 /heartbeat 接口的 RSA 签名功能
 * 
 * 使用方法:
 * 1. 确保服务端已配置 LICENSE_RSA_PRIVATE_KEY 环境变量
 * 2. 确保服务端已启动
 * 3. 运行: node scripts/test_rsa_verify.js
 */

const crypto = require('crypto');
const https = require('https');
const http = require('http');

// ============================================================================
// 配置
// ============================================================================

// 服务端地址（本地测试用 localhost，生产用 www.tecbinai.com）
const BASE_URL = process.env.API_URL || 'http://localhost:8080/api';

// 测试用的 key 和 deviceId
const TEST_KEY = process.env.TEST_KEY || 'test-1234567890';
const TEST_DEVICE_ID = process.env.TEST_DEVICE_ID || 'test-device-001';

// 公钥（和客户端保持一致）
const RSA_PUBLIC_KEY_BASE64 = 'MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAkDtHShdtjfCopovpCcIRhiyFHopWsclr+7JQ+c4Iz2NIdWrCoAkSUTSp24fJXmVQh27m8Eq9JvGX/wMpQ8H6++IpO06BXCyk1gYqf8Qqa6CdGMQ0aygCq6aTebQQqDBGICH7u985fkdTRDz62xyGUbYKIJPZkRycZCGZ5pMvwhxKcSZ6ifpGuBhAlxLqHpax9sUgstWWBOMWEr7SpbL0BE081ASxkXuQSSGDQFQzUZ98ZoVoYOmneIjU/6JHOAhLDA1R9qEy7KKpb3FV0DQmPWgG9tgLZk1M7yp3xitO98ZrMtWLmNNPUtQvfM1vlvRI7It0BoGVnPq5P+9dvzmSnQIDAQAB';

// ============================================================================
// 工具函数
// ============================================================================

function getPublicKeyPem() {
  return `-----BEGIN PUBLIC KEY-----\n${RSA_PUBLIC_KEY_BASE64.match(/.{1,64}/g).join('\n')}\n-----END PUBLIC KEY-----`;
}

function verifySignature(content, signature) {
  try {
    const publicKeyPem = getPublicKeyPem();
    const verifier = crypto.createVerify('SHA256');
    verifier.update(content);
    return verifier.verify(publicKeyPem, signature, 'base64');
  } catch (error) {
    console.error('签名验证异常:', error.message);
    return false;
  }
}

function httpRequest(url, options, body) {
  return new Promise((resolve, reject) => {
    const isHttps = url.startsWith('https');
    const lib = isHttps ? https : http;
    
    const req = lib.request(url, options, (res) => {
      let data = '';
      res.on('data', chunk => data += chunk);
      res.on('end', () => {
        try {
          resolve({ status: res.statusCode, data: JSON.parse(data) });
        } catch (e) {
          resolve({ status: res.statusCode, data });
        }
      });
    });
    
    req.on('error', reject);
    
    if (body) {
      req.write(JSON.stringify(body));
    }
    req.end();
  });
}

// ============================================================================
// 测试函数
// ============================================================================

async function testVerifyEndpoint() {
  console.log('\n' + '='.repeat(60));
  console.log('测试 /verify 接口');
  console.log('='.repeat(60));
  
  const url = `${BASE_URL}/api/v1/license/verify`;
  console.log('请求 URL:', url);
  
  try {
    const response = await httpRequest(url, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' }
    }, {
      key: TEST_KEY,
      deviceId: TEST_DEVICE_ID
    });
    
    console.log('HTTP 状态:', response.status);
    console.log('响应数据:', JSON.stringify(response.data, null, 2));
    
    const data = response.data.data;
    if (!data) {
      console.log('❌ 响应格式错误');
      return false;
    }
    
    // 检查是否有签名
    if (!data.signature) {
      console.log('⚠️ 响应中没有 signature 字段');
      console.log('   可能原因: 服务端未配置 LICENSE_RSA_PRIVATE_KEY');
      return false;
    }
    
    console.log('\n签名信息:');
    console.log('  signature:', data.signature.substring(0, 50) + '...');
    console.log('  serverTime:', data.serverTime);
    
    // 构建签名内容
    let tier = '';
    let expiresAt = '';
    
    if (data.valid && data.license) {
      tier = data.license.tier || '';
      expiresAt = data.license.expiresAt || '';
      // 如果是 LocalDateTime 格式，需要转换为 ISO8601 UTC
      if (expiresAt && !expiresAt.endsWith('Z')) {
        // 假设服务端返回的是 UTC 时间
        expiresAt = expiresAt.replace(' ', 'T') + 'Z';
      }
    }
    
    const signContent = `${data.valid}|${tier}|${expiresAt}|${data.serverTime}`;
    console.log('  签名内容:', signContent);
    
    // 验证签名
    const isValid = verifySignature(signContent, data.signature);
    
    if (isValid) {
      console.log('\n✅ 签名验证通过！');
      return true;
    } else {
      console.log('\n❌ 签名验证失败！');
      console.log('   请检查公钥是否正确');
      return false;
    }
    
  } catch (error) {
    console.error('请求失败:', error.message);
    console.log('   请确保服务端已启动');
    return false;
  }
}

async function testHeartbeatEndpoint() {
  console.log('\n' + '='.repeat(60));
  console.log('测试 /heartbeat 接口');
  console.log('='.repeat(60));
  
  const url = `${BASE_URL}/api/v1/license/heartbeat`;
  console.log('请求 URL:', url);
  
  try {
    const response = await httpRequest(url, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' }
    }, {
      key: TEST_KEY,
      deviceId: TEST_DEVICE_ID
    });
    
    console.log('HTTP 状态:', response.status);
    console.log('响应数据:', JSON.stringify(response.data, null, 2));
    
    const data = response.data.data;
    if (!data) {
      console.log('❌ 响应格式错误');
      return false;
    }
    
    // 检查是否有签名
    if (!data.signature) {
      console.log('⚠️ 响应中没有 signature 字段');
      return false;
    }
    
    console.log('\n签名信息:');
    console.log('  signature:', data.signature.substring(0, 50) + '...');
    console.log('  serverTime:', data.serverTime);
    
    // 构建签名内容
    const daysRemaining = data.daysRemaining ?? 0;
    const signContent = `${data.valid}|${daysRemaining}|${data.serverTime}`;
    console.log('  签名内容:', signContent);
    
    // 验证签名
    const isValid = verifySignature(signContent, data.signature);
    
    if (isValid) {
      console.log('\n✅ 签名验证通过！');
      return true;
    } else {
      console.log('\n❌ 签名验证失败！');
      return false;
    }
    
  } catch (error) {
    console.error('请求失败:', error.message);
    return false;
  }
}

// ============================================================================
// 主函数
// ============================================================================

async function main() {
  console.log('='.repeat(60));
  console.log('RSA 签名验证测试');
  console.log('='.repeat(60));
  console.log('服务端地址:', BASE_URL);
  console.log('测试 Key:', TEST_KEY);
  console.log('测试 DeviceId:', TEST_DEVICE_ID);
  
  const results = [];
  
  results.push(await testVerifyEndpoint());
  results.push(await testHeartbeatEndpoint());
  
  console.log('\n' + '='.repeat(60));
  console.log('测试结果汇总');
  console.log('='.repeat(60));
  console.log('/verify:', results[0] ? '✅ 通过' : '❌ 失败');
  console.log('/heartbeat:', results[1] ? '✅ 通过' : '❌ 失败');
  
  const allPassed = results.every(r => r);
  console.log('\n总体结果:', allPassed ? '✅ 全部通过' : '❌ 有测试失败');
  
  process.exit(allPassed ? 0 : 1);
}

main().catch(console.error);
