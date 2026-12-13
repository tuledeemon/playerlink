package com.skript.playerlink.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.util.Base64;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;

@Environment(EnvType.CLIENT)
public final class SkinColorCache {
   private static final Map<UUID, Integer> colors = new ConcurrentHashMap<>();
   private static final Set<UUID> pending = ConcurrentHashMap.newKeySet();

   private SkinColorCache() {
   }

   public static int colorFor(UUID uuid) {
      if (uuid == null) {
         return -1;
      } else {
         Integer c = colors.get(uuid);
         if (c != null) {
            return c;
         } else {
            fetchAsync(uuid);
            return fallbackColor(uuid);
         }
      }
   }

   public static void clear() {
      colors.clear();
      pending.clear();
   }

   private static void fetchAsync(UUID uuid) {
      if (pending.add(uuid)) {
         String url = skinUrlFromTabList(uuid);
         if (url == null) {
            pending.remove(uuid);
         } else {
            CompletableFuture.runAsync(() -> {
               try {
                  colors.put(uuid, averageFaceColor(url));
               } catch (Throwable var3) {
                  colors.put(uuid, fallbackColor(uuid));
               }
            });
         }
      }
   }

   private static String skinUrlFromTabList(UUID uuid) {
      try {
         ClientPacketListener nh = Minecraft.getInstance().getConnection();
         if (nh == null) {
            return null;
         }

         PlayerInfo entry = nh.getPlayerInfo(uuid);
         if (entry == null) {
            return null;
         }

         GameProfile profile = entry.getProfile();
         if (profile == null) {
            return null;
         }

         for (Property prop : profile.properties().get("textures")) {
            String json = new String(Base64.getDecoder().decode(prop.value()));
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            JsonObject textures = root.getAsJsonObject("textures");
            if (textures != null) {
               JsonObject skin = textures.getAsJsonObject("SKIN");
               if (skin != null) {
                  return skin.get("url").getAsString();
               }
            }
         }
      } catch (Throwable var10) {
      }

      return null;
   }

   private static int averageFaceColor(String url) throws Exception {
      HttpURLConnection conn = (HttpURLConnection)URI.create(url).toURL().openConnection();
      conn.setConnectTimeout(5000);
      conn.setReadTimeout(5000);

      int var26;
      try (InputStream in = conn.getInputStream()) {
         NativeImage img = NativeImage.read(in);

         try {
            long r = 0L;
            long g = 0L;
            long b = 0L;

            for (int y = 0; y < 8; y++) {
               for (int x = 0; x < 8; x++) {
                  int base = img.getPixel(8 + x, 8 + y);
                  int hat = img.getPixel(40 + x, 8 + y);
                  int px = hat >>> 24 > 127 ? hat : base;
                  r += px >> 16 & 0xFF;
                  g += px >> 8 & 0xFF;
                  b += px & 0xFF;
               }
            }

            var26 = 0xFF000000 | (int)(r / 64L) << 16 | (int)(g / 64L) << 8 | (int)(b / 64L);
         } catch (Throwable var23) {
            if (img != null) {
               try {
                  img.close();
               } catch (Throwable var22) {
                  var23.addSuppressed(var22);
               }
            }

            throw var23;
         }

         if (img != null) {
            img.close();
         }
      } finally {
         conn.disconnect();
      }

      return var26;
   }

   private static int fallbackColor(UUID uuid) {
      float hue = (uuid.hashCode() & 65535) / 65536.0F * 6.0F;
      float s = 0.8F;
      float v = 0.9F;
      int i = (int)hue % 6;
      float f = hue - (int)hue;
      float p = v * (1.0F - s);
      float q = v * (1.0F - f * s);
      float t = v * (1.0F - (1.0F - f) * s);
      float rf;
      float gf;
      float bf;
      switch (i) {
         case 0:
            rf = v;
            gf = t;
            bf = p;
            break;
         case 1:
            rf = q;
            gf = v;
            bf = p;
            break;
         case 2:
            rf = p;
            gf = v;
            bf = t;
            break;
         case 3:
            rf = p;
            gf = q;
            bf = v;
            break;
         case 4:
            rf = t;
            gf = p;
            bf = v;
            break;
         default:
            rf = v;
            gf = p;
            bf = q;
      }

      return 0xFF000000 | (int)(rf * 255.0F) << 16 | (int)(gf * 255.0F) << 8 | (int)(bf * 255.0F);
   }
}
