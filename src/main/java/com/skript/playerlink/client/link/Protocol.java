package com.skript.playerlink.client.link;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class Protocol {
   public static final String MARKER = "PLNK1";
   public static final char SEP = '|';
   public static final String REQ = "REQ";
   public static final String ACK = "ACK";
   public static final String DENY = "DENY";
   public static final String END = "END";
   public static final String POS = "POS";

   private Protocol() {
   }

   public static String req(String self, String pubKeyB64) {
      return pubKeyB64 == null ? "PLNK1|REQ|" + self : "PLNK1|REQ|" + self + "|" + pubKeyB64;
   }

   public static String ack(String self, String pubKeyB64) {
      return pubKeyB64 == null ? "PLNK1|ACK|" + self : "PLNK1|ACK|" + self + "|" + pubKeyB64;
   }

   public static String deny(String self) {
      return "PLNK1|DENY|" + self;
   }

   public static String end(String self) {
      return "PLNK1|END|" + self;
   }

   public static String pos(String self, int x, int y, int z, String dimId) {
      return "PLNK1|POS|" + self + "|" + x + "|" + y + "|" + z + "|" + dimId;
   }

   public static String posEncrypted(String self, String blobB64) {
      return "PLNK1|POS|" + self + "|" + blobB64;
   }

   public static Protocol.Msg decode(String flat) {
      if (flat == null) {
         return null;
      } else {
         int idx = flat.indexOf("PLNK1");
         if (idx < 0) {
            return null;
         } else {
            String payload = stripSectionCodes(flat.substring(idx)).trim();
            String[] f = payload.split("\\|");
            if (f.length >= 3 && "PLNK1".equals(f[0])) {
               String type = f[1];
               String sender = f[2];
               if (sender.isEmpty()) {
                  return null;
               } else {
                  switch (type) {
                     case "REQ":
                     case "ACK":
                        String pub = f.length >= 4 && !f[3].isEmpty() ? f[3] : null;
                        return new Protocol.Msg(type, sender, pub, 0, 0, 0, null, null);
                     case "DENY":
                     case "END":
                        return new Protocol.Msg(type, sender, null, 0, 0, 0, null, null);
                     case "POS":
                        if (f.length >= 7) {
                           try {
                              return new Protocol.Msg(
                                 "POS",
                                 sender,
                                 null,
                                 Integer.parseInt(f[3].trim()),
                                 Integer.parseInt(f[4].trim()),
                                 Integer.parseInt(f[5].trim()),
                                 f[6].trim(),
                                 null
                              );
                           } catch (NumberFormatException var9) {
                              return null;
                           }
                        } else {
                           if (f.length >= 4 && !f[3].isEmpty()) {
                              return new Protocol.Msg("POS", sender, null, 0, 0, 0, null, f[3]);
                           }

                           return null;
                        }
                     default:
                        return null;
                  }
               }
            } else {
               return null;
            }
         }
      }
   }

   private static String stripSectionCodes(String s) {
      StringBuilder sb = new StringBuilder(s.length());

      for (int i = 0; i < s.length(); i++) {
         char c = s.charAt(i);
         if (c == 167 && i + 1 < s.length()) {
            i++;
         } else {
            sb.append(c);
         }
      }

      return sb.toString();
   }

   @Environment(EnvType.CLIENT)
   public static final class Msg {
      public final String type;
      public final String sender;
      public final String pubKey;
      public final int x;
      public final int y;
      public final int z;
      public final String dimId;
      public final String encBlob;

      Msg(String type, String sender, String pubKey, int x, int y, int z, String dimId, String encBlob) {
         this.type = type;
         this.sender = sender;
         this.pubKey = pubKey;
         this.x = x;
         this.y = y;
         this.z = z;
         this.dimId = dimId;
         this.encBlob = encBlob;
      }
   }
}
