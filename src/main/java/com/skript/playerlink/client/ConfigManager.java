package com.skript.playerlink.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;

@Environment(EnvType.CLIENT)
public final class ConfigManager {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static Path configPath;
   private static Config current = new Config();

   private ConfigManager() {
   }

   public static Config get() {
      return current;
   }

   public static void apply(Config next) {
      current = next;
      save();
   }

   public static Path path() {
      return configPath;
   }

   public static void init() {
      configPath = FabricLoader.getInstance().getConfigDir().resolve("playerlink.json");
      load();
   }

   public static void load() {
      try {
         if (Files.exists(configPath)) {
            String json = Files.readString(configPath);
            Config loaded = (Config)GSON.fromJson(json, Config.class);
            if (loaded != null) {
               current = loaded;
               if (current.linkedPlayers == null) {
                  current.linkedPlayers = new ArrayList<>();
               }

               if (current.autoAcceptList == null) {
                  current.autoAcceptList = new ArrayList<>();
               }

               if (current.linkKeys == null) {
                  current.linkKeys = new HashMap<>();
               }

               return;
            }
         }
      } catch (Exception var2) {
         PlayerLinkClient.LOGGER.warn("Failed to load config, using defaults: {}", var2.getMessage());
      }

      current = new Config();
      save();
   }

   public static void save() {
      try {
         Files.createDirectories(configPath.getParent());
         Files.writeString(configPath, GSON.toJson(current));
      } catch (IOException var1) {
         PlayerLinkClient.LOGGER.warn("Failed to save config: {}", var1.getMessage());
      }
   }

   public static String setField(String key, String rawValue) {
      try {
         Field f = Config.class.getField(key);
         Object converted = convert(f.getType(), rawValue);
         f.set(current, converted);
         save();
         return String.valueOf(converted);
      } catch (NoSuchFieldException var4) {
         return null;
      } catch (Exception var5) {
         throw new RuntimeException("Failed to set " + key + ": " + var5.getMessage(), var5);
      }
   }

   public static String getField(String key) {
      try {
         Field f = Config.class.getField(key);
         return String.valueOf(f.get(current));
      } catch (NoSuchFieldException var2) {
         return null;
      } catch (Exception var3) {
         throw new RuntimeException(var3);
      }
   }

   public static List<String> listKeys() {
      List<String> out = new ArrayList<>();

      for (Field f : Config.class.getFields()) {
         out.add(f.getName());
      }

      Collections.sort(out);
      return out;
   }

   private static Object convert(Class<?> type, String v) {
      if (type == boolean.class || type == Boolean.class) {
         return Boolean.parseBoolean(v);
      } else if (type == int.class || type == Integer.class) {
         return Integer.parseInt(v);
      } else if (type == long.class || type == Long.class) {
         return Long.parseLong(v);
      } else if (type == double.class || type == Double.class) {
         return Double.parseDouble(v);
      } else if (type == float.class || type == Float.class) {
         return Float.parseFloat(v);
      } else if (type == String.class) {
         return v;
      } else if (!List.class.isAssignableFrom(type)) {
         throw new IllegalArgumentException("Unsupported config type: " + type.getSimpleName());
      } else {
         List<String> list = new ArrayList<>();
         if (!v.isBlank()) {
            for (String s : v.split(",")) {
               list.add(s.trim());
            }
         }

         return list;
      }
   }
}
