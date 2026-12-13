package com.skript.playerlink.client.link;

import com.skript.playerlink.client.PlayerLinkClient;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.spec.NamedParameterSpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class Crypto {
   private static final SecureRandom RNG = new SecureRandom();
   private static final int GCM_IV_LEN = 12;
   private static final int GCM_TAG_BITS = 128;
   private static final boolean AVAILABLE;

   private Crypto() {
   }

   public static boolean isAvailable() {
      return AVAILABLE;
   }

   public static KeyPair generateKeyPair() throws Exception {
      KeyPairGenerator kpg = KeyPairGenerator.getInstance("XDH");
      kpg.initialize(NamedParameterSpec.X25519);
      return kpg.generateKeyPair();
   }

   public static String encodePublic(PublicKey pub) {
      return Base64.getEncoder().encodeToString(pub.getEncoded());
   }

   public static PublicKey decodePublic(String b64) throws Exception {
      byte[] der = Base64.getDecoder().decode(b64);
      return KeyFactory.getInstance("XDH").generatePublic(new X509EncodedKeySpec(der));
   }

   public static byte[] deriveKey(PrivateKey priv, PublicKey peerPub) {
      try {
         KeyAgreement ka = KeyAgreement.getInstance("XDH");
         ka.init(priv);
         ka.doPhase(peerPub, true);
         byte[] shared = ka.generateSecret();
         return MessageDigest.getInstance("SHA-256").digest(shared);
      } catch (Throwable var4) {
         return null;
      }
   }

   public static String deriveKeyB64(PrivateKey priv, String peerPubB64) {
      try {
         byte[] k = deriveKey(priv, decodePublic(peerPubB64));
         return k == null ? null : Base64.getEncoder().encodeToString(k);
      } catch (Throwable var3) {
         return null;
      }
   }

   public static String encrypt(String keyB64, String plaintext) {
      try {
         byte[] key = Base64.getDecoder().decode(keyB64);
         byte[] iv = new byte[12];
         RNG.nextBytes(iv);
         Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
         c.init(1, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
         byte[] ct = c.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
         byte[] out = new byte[iv.length + ct.length];
         System.arraycopy(iv, 0, out, 0, iv.length);
         System.arraycopy(ct, 0, out, iv.length, ct.length);
         return Base64.getEncoder().encodeToString(out);
      } catch (Throwable var7) {
         return null;
      }
   }

   public static String decrypt(String keyB64, String blobB64) {
      try {
         byte[] key = Base64.getDecoder().decode(keyB64);
         byte[] in = Base64.getDecoder().decode(blobB64);
         if (in.length <= 12) {
            return null;
         } else {
            byte[] iv = new byte[12];
            System.arraycopy(in, 0, iv, 0, 12);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(2, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
            byte[] pt = c.doFinal(in, 12, in.length - 12);
            return new String(pt, StandardCharsets.UTF_8);
         }
      } catch (Throwable var7) {
         return null;
      }
   }

   static {
      boolean ok;
      try {
         KeyPair kp = generateKeyPair();
         byte[] key = deriveKey(kp.getPrivate(), kp.getPublic());
         ok = key != null && key.length == 32;
      } catch (Throwable var3) {
         ok = false;
         PlayerLinkClient.LOGGER.warn("Position encryption unavailable, falling back to plaintext: {}", var3.toString());
      }

      AVAILABLE = ok;
   }
}
