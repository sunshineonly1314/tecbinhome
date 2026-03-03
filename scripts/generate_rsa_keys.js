/**
 * RSA 密钥对生成脚本
 * 
 * 使用方法: node scripts/generate_rsa_keys.js
 */

const crypto = require('crypto');

// 生成 2048 位 RSA 密钥对
const { publicKey, privateKey } = crypto.generateKeyPairSync('rsa', {
  modulusLength: 2048,
  publicKeyEncoding: {
    type: 'spki',
    format: 'pem'
  },
  privateKeyEncoding: {
    type: 'pkcs8',
    format: 'pem'
  }
});

// 转换为 Base64 单行格式（去掉 PEM 头尾和换行）
function pemToBase64(pem) {
  return pem
    .replace(/-----BEGIN.*-----/, '')
    .replace(/-----END.*-----/, '')
    .replace(/\s/g, '');
}

const privateKeyBase64 = pemToBase64(privateKey);
const publicKeyBase64 = pemToBase64(publicKey);

console.log('='.repeat(80));
console.log('RSA 密钥对生成成功！');
console.log('='.repeat(80));
console.log();

console.log('【私钥】设置到服务端环境变量 LICENSE_RSA_PRIVATE_KEY：');
console.log('-'.repeat(80));
console.log(privateKeyBase64);
console.log();

console.log('【公钥】发送给客户端（Base64 单行格式）：');
console.log('-'.repeat(80));
console.log(publicKeyBase64);
console.log();

console.log('【公钥】PEM 格式：');
console.log('-'.repeat(80));
console.log(publicKey);

console.log('='.repeat(80));
console.log('配置步骤：');
console.log('1. 将【私钥】配置到服务端环境变量 LICENSE_RSA_PRIVATE_KEY');
console.log('2. 将【公钥】更新到客户端 src/license/rsa-verify.ts');
console.log('3. 重启服务端使配置生效');
console.log('='.repeat(80));

// 测试签名和验签
console.log();
console.log('='.repeat(80));
console.log('签名验证测试：');
console.log('='.repeat(80));

// 模拟 /verify 响应的签名内容
const testContent = 'true|basic|2026-12-31T23:59:59Z|1706947200000';
console.log('签名内容:', testContent);

// 签名（服务端做的事）
const sign = crypto.createSign('SHA256');
sign.update(testContent);
const signature = sign.sign(privateKey, 'base64');
console.log('签名结果:', signature);

// 验签（客户端做的事）
const verify = crypto.createVerify('SHA256');
verify.update(testContent);
const isValid = verify.verify(publicKey, signature, 'base64');
console.log('验签结果:', isValid ? '✅ 通过' : '❌ 失败');
