package com.csu.loop.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import org.springframework.stereotype.Component;

/**
 * SHA-256 十六进制摘要实现。
 *
 * <p>与初始化脚本中的 {@code SHA2(password, 256)} 保持一致，输出小写十六进制。
 * 比较使用 {@link MessageDigest#isEqual}，避免逐字符短路。</p>
 */
@Component
public class Sha256PasswordEncoder implements PasswordEncoder {

    private static final String ALGORITHM = "SHA-256";
    private static final char[] HEX_DIGITS = "0123456789abcdef".toCharArray();

    @Override
    public String encode(CharSequence rawPassword) {
        if (rawPassword == null) {
            throw new IllegalArgumentException("rawPassword must not be null");
        }
        try {
            MessageDigest digest = MessageDigest.getInstance(ALGORITHM);
            byte[] hash = digest.digest(rawPassword.toString().getBytes(StandardCharsets.UTF_8));
            char[] encoded = new char[hash.length * 2];
            for (int i = 0; i < hash.length; i++) {
                int value = hash[i] & 0xFF;
                encoded[i * 2] = HEX_DIGITS[value >>> 4];
                encoded[i * 2 + 1] = HEX_DIGITS[value & 0x0F];
            }
            return new String(encoded);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(ALGORITHM + " is not available", exception);
        }
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        if (rawPassword == null || encodedPassword == null) {
            return false;
        }
        byte[] expected = encodedPassword.getBytes(StandardCharsets.US_ASCII);
        byte[] actual = encode(rawPassword).getBytes(StandardCharsets.US_ASCII);
        return MessageDigest.isEqual(expected, actual);
    }
}