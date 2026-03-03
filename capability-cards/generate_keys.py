# -*- coding: utf-8 -*-
"""
Ed25519 密钥对生成工具

生成用于 capability-cards 签名的密钥对：
- 私钥：设为环境变量 OPENCLAWCN_CAPABILITY_CARDS_PRIVATE_KEY
- 公钥：交给客户端开发，编译到二进制中

依赖：pip3 install cryptography
"""

import base64
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey
from cryptography.hazmat.primitives import serialization


def main():
    # 生成密钥对
    private_key = Ed25519PrivateKey.generate()
    public_key = private_key.public_key()

    # 私钥 → DER (PKCS#8) → Base64
    private_der = private_key.private_bytes(
        encoding=serialization.Encoding.DER,
        format=serialization.PrivateFormat.PKCS8,
        encryption_algorithm=serialization.NoEncryption()
    )
    private_b64 = base64.b64encode(private_der).decode('ascii')

    # 公钥 → DER (SPKI) → Base64
    public_der = public_key.public_bytes(
        encoding=serialization.Encoding.DER,
        format=serialization.PublicFormat.SubjectPublicKeyInfo
    )
    public_b64 = base64.b64encode(public_der).decode('ascii')

    print('=' * 60)
    print('Ed25519 Capability Cards Key Pair')
    print('=' * 60)

    print('\n[1] PRIVATE KEY (Base64 DER/PKCS#8)')
    print('    Set as environment variable on HK server:')
    print(f'    export OPENCLAWCN_CAPABILITY_CARDS_PRIVATE_KEY="{private_b64}"')

    print(f'\n[2] PUBLIC KEY (Base64 DER/SPKI)')
    print('    Give to client developer:')
    print(f'    {public_b64}')

    print('\n[3] Verification test:')
    print('    Run this to verify the key pair works:')
    print(f'    python3 -c "')
    print(f"import base64; from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey")
    print(f"from cryptography.hazmat.primitives import serialization")
    print(f"pk = serialization.load_der_private_key(base64.b64decode('{private_b64}'), None)")
    print(f"sig = pk.sign(b'test')")
    print(f"pub = serialization.load_der_public_key(base64.b64decode('{public_b64}'))")
    print(f"pub.verify(sig, b'test')")
    print(f"print('OK')")
    print(f'"')

    print('\n' + '=' * 60)


if __name__ == '__main__':
    main()
