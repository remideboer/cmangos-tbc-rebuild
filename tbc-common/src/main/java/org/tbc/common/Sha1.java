package org.tbc.common;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** SHA-1 and HMAC-SHA1 in one call, as the login and the header encryption of the 8606 client need them. */
public final class Sha1 {
    private Sha1() {}

    /** Hash of the parts, one after the other. */
    public static byte[] hash(byte[]... parts) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            for (byte[] p : parts) {
                md.update(p);
            }
            return md.digest();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Despite the name it encodes as ASCII: any other character is hashed as a question mark. */
    public static byte[] hashUtf8(String s) {
        return hash(s.getBytes(StandardCharsets.US_ASCII));
    }

    public static byte[] hmacSha1(byte[] key, byte[] data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(key, "HmacSHA1"));
            return mac.doFinal(data);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
