"""
测试 /token 接口
验证签名格式和令牌签发
"""
import requests
import hashlib
import hmac
import time
import uuid
import json

# 配置
BASE_URL = "http://localhost:8080/api"
# 使用已绑定设备的测试key
TEST_KEY = "test-79i6meju"
TEST_DEVICE_ID = "8aa555feb64895d4d3d50165b5f8f9e7"

def generate_sign(license_key: str, device_id: str, timestamp: int, nonce: str) -> str:
    """
    生成签名
    格式: HMAC-SHA256(key|deviceId|timestamp|nonce, licenseKey)
    """
    sign_content = f"{license_key}|{device_id}|{timestamp}|{nonce}"
    signature = hmac.new(
        license_key.encode('utf-8'),
        sign_content.encode('utf-8'),
        hashlib.sha256
    ).hexdigest()
    return signature

def test_token_api():
    print("=" * 50)
    print("测试 /token 接口")
    print("=" * 50)
    
    # 构建请求
    timestamp = int(time.time() * 1000)
    nonce = uuid.uuid4().hex[:16]
    sign = generate_sign(TEST_KEY, TEST_DEVICE_ID, timestamp, nonce)
    
    request_body = {
        "licenseKey": TEST_KEY,
        "deviceId": TEST_DEVICE_ID,
        "timestamp": timestamp,
        "nonce": nonce,
        "sign": sign
    }
    
    print(f"\n请求参数:")
    print(f"  licenseKey: {TEST_KEY}")
    print(f"  deviceId: {TEST_DEVICE_ID}")
    print(f"  timestamp: {timestamp}")
    print(f"  nonce: {nonce}")
    print(f"  sign: {sign}")
    print(f"\n签名内容: {TEST_KEY}|{TEST_DEVICE_ID}|{timestamp}|{nonce}")
    
    # 发送请求
    url = f"{BASE_URL}/api/v1/license/token"
    print(f"\n请求URL: {url}")
    
    try:
        response = requests.post(url, json=request_body, timeout=10)
        print(f"\n响应状态码: {response.status_code}")
        print(f"响应内容:")
        print(json.dumps(response.json(), indent=2, ensure_ascii=False))
        
        # 解析响应
        data = response.json()
        if data.get("code") == 200 and data.get("data", {}).get("success"):
            print("\n✅ 令牌签发成功!")
            token = data["data"]["token"]
            print(f"  tokenId: {token['tokenId']}")
            print(f"  issuedAt: {token['issuedAt']}")
            print(f"  expiresAt: {token['expiresAt']}")
            print(f"  有效期: {(token['expiresAt'] - token['issuedAt']) / 1000 / 60} 分钟")
            print(f"  signature: {token['signature'][:50]}...")
        else:
            error_code = data.get("data", {}).get("errorCode")
            error_msg = data.get("data", {}).get("errorMessage")
            print(f"\n❌ 令牌签发失败: [{error_code}] {error_msg}")
            
    except requests.exceptions.ConnectionError:
        print("\n❌ 连接失败，请确保后端服务已启动")
    except Exception as e:
        print(f"\n❌ 请求异常: {e}")

def test_invalid_sign():
    """测试无效签名"""
    print("\n" + "=" * 50)
    print("测试无效签名")
    print("=" * 50)
    
    timestamp = int(time.time() * 1000)
    nonce = uuid.uuid4().hex[:16]
    
    request_body = {
        "licenseKey": TEST_KEY,
        "deviceId": TEST_DEVICE_ID,
        "timestamp": timestamp,
        "nonce": nonce,
        "sign": "invalid_signature_12345"
    }
    
    url = f"{BASE_URL}/api/v1/license/token"
    
    try:
        response = requests.post(url, json=request_body, timeout=10)
        data = response.json()
        
        if data.get("data", {}).get("errorCode") == 1006:
            print("✅ 无效签名被正确拒绝")
        else:
            print(f"❌ 预期错误码 1006，实际: {data}")
            
    except requests.exceptions.ConnectionError:
        print("❌ 连接失败")
    except Exception as e:
        print(f"❌ 请求异常: {e}")

def test_replay_attack():
    """测试重放攻击（使用相同nonce）"""
    print("\n" + "=" * 50)
    print("测试重放攻击（相同nonce）")
    print("=" * 50)
    
    timestamp = int(time.time() * 1000)
    nonce = "fixed_nonce_test"  # 固定nonce
    sign = generate_sign(TEST_KEY, TEST_DEVICE_ID, timestamp, nonce)
    
    request_body = {
        "licenseKey": TEST_KEY,
        "deviceId": TEST_DEVICE_ID,
        "timestamp": timestamp,
        "nonce": nonce,
        "sign": sign
    }
    
    url = f"{BASE_URL}/api/v1/license/token"
    
    try:
        # 第一次请求
        print("第一次请求...")
        response1 = requests.post(url, json=request_body, timeout=10)
        print(f"  结果: {response1.json().get('data', {}).get('success', 'N/A')}")
        
        # 第二次请求（相同nonce）
        print("第二次请求（相同nonce）...")
        response2 = requests.post(url, json=request_body, timeout=10)
        data2 = response2.json()
        
        if data2.get("data", {}).get("errorCode") == 1006:
            print("✅ 重放攻击被正确拒绝")
        else:
            print(f"❌ 预期错误码 1006，实际: {data2}")
            
    except requests.exceptions.ConnectionError:
        print("❌ 连接失败")
    except Exception as e:
        print(f"❌ 请求异常: {e}")

if __name__ == "__main__":
    test_token_api()
    test_invalid_sign()
    test_replay_attack()
