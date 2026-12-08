package com.corp.mcp.service;

import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Cryptographic utilities using standard JDK 17 JCA (zero external dependency):
 * - Password hashing: PBKDF2WithHmacSHA256 + 16-byte random salt
 * - Secret encryption (e.g. LLM API Key): AES-256-GCM + 12-byte random IV
 */
@Service
public class CryptoService {
    private static final String PWD_PREFIX = "pbkdf2_sha256$";
    private static final String ENC_PREFIX = "enc:v1:";
    private static final int PBKDF2_ITERATIONS = 100_000;
    private static final int PBKDF2_KEY_BITS = 256;
    private static final int GCM_TAG_BITS = 128;

    private final SecureRandom random = new SecureRandom();
    private final SecretKeySpec aesKey;

    public CryptoService() {
        String master = System.getenv("MCP_CRYPTO_KEY");
        if (master == null || master.isBlank()) {
            master = "mcp-platform-local-dev-aes256-master-key-v1";
        }
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            byte[] keyBytes = sha.digest(master.getBytes(StandardCharsets.UTF_8));
            this.aesKey = new SecretKeySpec(keyBytes, "AES");
        } catch (Exception e) {
            throw new IllegalStateException("Failed to initialize CryptoService AES key", e);
        }
    }

    public String hashPassword(String rawPassword) {
        if (rawPassword == null) return null;
        try {
            byte[] salt = new byte[16];
            random.nextBytes(salt);
            byte[] hash = pbkdf2(rawPassword.toCharArray(), salt);
            return PWD_PREFIX
                    + Base64.getEncoder().encodeToString(salt) + "$"
                    + Base64.getEncoder().encodeToString(hash);
        } catch (Exception e) {
            throw new IllegalStateException("Password hashing failed", e);
        }
    }

    public boolean verifyPassword(String rawPassword, String stored) {
        if (rawPassword == null || stored == null || stored.isBlank()) return false;
        if (!stored.startsWith(PWD_PREFIX)) {
            return MessageDigest.isEqual(
                    rawPassword.getBytes(StandardCharsets.UTF_8),
                    stored.getBytes(StandardCharsets.UTF_8));
        }
        try {
            String[] parts = stored.split("\\$");
            if (parts.length != 3) return false;
            byte[] salt = Base64.getDecoder().decode(parts[1]);
            byte[] expected = Base64.getDecoder().decode(parts[2]);
            byte[] actual = pbkdf2(rawPassword.toCharArray(), salt);
            return MessageDigest.isEqual(expected, actual);
        } catch (Exception e) {
            return false;
        }
    }

    public boolean isHashedPassword(String stored) {
        return stored != null && stored.startsWith(PWD_PREFIX);
    }

    public String encryptSecret(String plaintext) {
        if (plaintext == null || plaintext.isBlank()) return "";
        if (plaintext.startsWith(ENC_PREFIX)) return plaintext;
        try {
            byte[] iv = new byte[12];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, aesKey, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            return ENC_PREFIX
                    + Base64.getEncoder().encodeToString(iv) + ":"
                    + Base64.getEncoder().encodeToString(encrypted);
        } catch (Exception e) {
            throw new IllegalStateException("Secret encryption failed", e);
        }
    }

    public String decryptSecret(String stored) {
        if (stored == null || stored.isBlank()) return "";
        if (!stored.startsWith(ENC_PREFIX)) return stored;
        try {
            String body = stored.substring(ENC_PREFIX.length());
            int sep = body.indexOf(':');
            if (sep <= 0) return "";
            byte[] iv = Base64.getDecoder().decode(body.substring(0, sep));
            byte[] encrypted = Base64.getDecoder().decode(body.substring(sep + 1));
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, aesKey, new GCMParameterSpec(GCM_TAG_BITS, iv));
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("Secret decryption failed", e);
        }
    }

    public boolean isEncryptedSecret(String stored) {
        return stored != null && stored.startsWith(ENC_PREFIX);
    }

    private byte[] pbkdf2(char[] password, byte[] salt) throws Exception {
        PBEKeySpec spec = new PBEKeySpec(password, salt, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS);
        SecretKeyFactory skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
        return skf.generateSecret(spec).getEncoded();
    }
}
