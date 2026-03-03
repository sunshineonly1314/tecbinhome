package com.tecbinai.util;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;

/**
 * RSA 密钥对生成工具
 * 
 * 使用方法：直接运行 main 方法，会输出私钥和公钥
 * 
 * 私钥：配置到服务端环境变量 LICENSE_RSA_PRIVATE_KEY
 * 公钥：发送给客户端
 */
public class RsaKeyGenerator {
    
    public static void main(String[] args) throws Exception {
        // 生成 2048 位 RSA 密钥对
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair keyPair = generator.generateKeyPair();
        
        // 转换为 Base64 编码
        String privateKeyBase64 = Base64.getEncoder().encodeToString(keyPair.getPrivate().getEncoded());
        String publicKeyBase64 = Base64.getEncoder().encodeToString(keyPair.getPublic().getEncoded());
        
        System.out.println("=".repeat(80));
        System.out.println("RSA 密钥对生成成功！");
        System.out.println("=".repeat(80));
        System.out.println();
        
        System.out.println("【私钥】设置到服务端环境变量 LICENSE_RSA_PRIVATE_KEY：");
        System.out.println("-".repeat(80));
        System.out.println(privateKeyBase64);
        System.out.println();
        
        System.out.println("【公钥】发送给客户端（Base64 单行格式）：");
        System.out.println("-".repeat(80));
        System.out.println(publicKeyBase64);
        System.out.println();
        
        System.out.println("【公钥】PEM 格式（可选）：");
        System.out.println("-".repeat(80));
        System.out.println("-----BEGIN PUBLIC KEY-----");
        // 每 64 字符换行
        for (int i = 0; i < publicKeyBase64.length(); i += 64) {
            System.out.println(publicKeyBase64.substring(i, Math.min(i + 64, publicKeyBase64.length())));
        }
        System.out.println("-----END PUBLIC KEY-----");
        System.out.println();
        
        System.out.println("=".repeat(80));
        System.out.println("配置步骤：");
        System.out.println("1. 将【私钥】配置到服务端环境变量 LICENSE_RSA_PRIVATE_KEY");
        System.out.println("2. 将【公钥】发送给客户端开发人员");
        System.out.println("3. 重启服务端使配置生效");
        System.out.println("=".repeat(80));
    }
}
