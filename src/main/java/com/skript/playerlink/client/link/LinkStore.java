package com.skript.playerlink.client.link;

import com.skript.playerlink.client.Config;
import com.skript.playerlink.client.ConfigManager;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

@Environment(EnvType.CLIENT)
public final class LinkStore {
   private static final Map<String, LinkedPlayer> byName = new ConcurrentHashMap<>();

   private LinkStore() {
   }

   public static LinkedPlayer getOrCreate(String name) {
      return byName.computeIfAbsent(name.toLowerCase(), k -> new LinkedPlayer(name));
   }

   public static LinkedPlayer get(String name) {
      return name == null ? null : byName.get(name.toLowerCase());
   }

   public static void remove(String name) {
      if (name != null) {
         byName.remove(name.toLowerCase());
      }
   }

   public static void clear() {
      byName.clear();
   }

   public static Collection<LinkedPlayer> all() {
      return byName.values();
   }

   public static boolean isStale(LinkedPlayer p) {
      return System.currentTimeMillis() - p.lastUpdateMs > ConfigManager.get().staleMs;
   }

   public static Iterator<LinkedPlayer> snapshotForXaero() {
      Config cfg = ConfigManager.get();
      if (cfg.enabled && !byName.isEmpty()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level != null && mc.player != null) {
            ResourceKey<Level> dim = mc.level.dimension();
            UUID self = mc.player.getUUID();
            List<LinkedPlayer> out = new ArrayList<>(byName.size());

            for (LinkedPlayer p : byName.values()) {
               if (p.hasPosition && p.uuid != null && !p.uuid.equals(self) && p.dimension != null && p.dimension.equals(dim)) {
                  out.add(p);
               }
            }

            return out.iterator();
         } else {
            return Collections.emptyIterator();
         }
      } else {
         return Collections.emptyIterator();
      }
   }
}
