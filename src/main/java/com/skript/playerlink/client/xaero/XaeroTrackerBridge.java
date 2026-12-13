package com.skript.playerlink.client.xaero;

import com.skript.playerlink.client.ConfigManager;
import com.skript.playerlink.client.PlayerLinkClient;
import com.skript.playerlink.client.link.LinkStore;
import com.skript.playerlink.client.link.LinkedPlayer;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.function.BooleanSupplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;

@Environment(EnvType.CLIENT)
public final class XaeroTrackerBridge {
   private static final String KEY = "playerlink";
   private static boolean worldMapDone;
   private static boolean minimapDone;
   private static int attempts;
   private static final int MAX_ATTEMPTS = 150;

   private XaeroTrackerBridge() {
   }

   public static void tickRegister() {
      if (!worldMapDone || !minimapDone) {
         if (attempts < 150) {
            attempts++;
            if (!worldMapDone) {
               worldMapDone = tryRegisterWorldMap();
            }

            if (!minimapDone) {
               minimapDone = tryRegisterMinimap();
            }
         }
      }
   }

   private static boolean tryRegisterWorldMap() {
      if (!FabricLoader.getInstance().isModLoaded("xaeroworldmap")) {
         return true;
      } else {
         try {
            Object manager = Class.forName("xaero.map.WorldMap").getField("playerTrackerSystemManager").get(null);
            if (manager == null) {
               return false;
            } else {
               boolean ok = register(
                  manager,
                  "xaero.map.radar.tracker.system.IPlayerTrackerSystem",
                  "xaero.map.radar.tracker.system.ITrackedPlayerReader",
                  () -> ConfigManager.get().worldMapHeads
               );
               if (ok) {
                  PlayerLinkClient.LOGGER.info("Registered with Xaero's World Map");
               }

               return ok;
            }
         } catch (Throwable var2) {
            PlayerLinkClient.LOGGER.warn("Xaero World Map registration failed: {}", var2.toString());
            return true;
         }
      }
   }

   private static boolean tryRegisterMinimap() {
      if (!FabricLoader.getInstance().isModLoaded("xaerominimap")) {
         return true;
      } else {
         try {
            Object hudMod = Class.forName("xaero.common.HudMod").getField("INSTANCE").get(null);
            if (hudMod == null) {
               return false;
            } else {
               Object manager = hudMod.getClass().getMethod("getRenderedPlayerTrackerManager").invoke(hudMod);
               if (manager == null) {
                  return false;
               } else {
                  boolean ok = register(
                     manager,
                     "xaero.hud.minimap.player.tracker.system.IRenderedPlayerTracker",
                     "xaero.hud.minimap.player.tracker.system.ITrackedPlayerReader",
                     () -> ConfigManager.get().minimapHeads
                  );
                  if (ok) {
                     PlayerLinkClient.LOGGER.info("Registered with Xaero's Minimap");
                  }

                  return ok;
               }
            }
         } catch (Throwable var3) {
            PlayerLinkClient.LOGGER.warn("Xaero Minimap registration failed: {}", var3.toString());
            return true;
         }
      }
   }

   private static boolean register(Object manager, String systemIfaceName, String readerIfaceName, BooleanSupplier targetEnabled) throws Exception {
      ClassLoader loader = manager.getClass().getClassLoader();
      Class<?> systemIface = Class.forName(systemIfaceName, true, loader);
      Class<?> readerIface = Class.forName(readerIfaceName, true, loader);
      XaeroTrackerBridge.TrackerHandler handler = new XaeroTrackerBridge.TrackerHandler(targetEnabled);
      handler.reader = Proxy.newProxyInstance(loader, new Class[]{readerIface}, handler);
      Object system = Proxy.newProxyInstance(loader, new Class[]{systemIface}, handler);
      manager.getClass().getMethod("register", String.class, systemIface).invoke(manager, "playerlink", system);
      return true;
   }

   @Environment(EnvType.CLIENT)
   private static final class TrackerHandler implements InvocationHandler {
      final BooleanSupplier targetEnabled;
      Object reader;

      TrackerHandler(BooleanSupplier targetEnabled) {
         this.targetEnabled = targetEnabled;
      }

      @Override
      public Object invoke(Object proxy, Method method, Object[] args) {
         String var4 = method.getName();
         switch (var4) {
            case "getReader":
               return this.reader;
            case "getTrackedPlayerIterator":
               return this.targetEnabled.getAsBoolean() ? LinkStore.snapshotForXaero() : Collections.emptyIterator();
            case "getId":
               return ((LinkedPlayer)args[0]).uuid;
            case "getX":
               return ((LinkedPlayer)args[0]).x;
            case "getY":
               return ((LinkedPlayer)args[0]).y;
            case "getZ":
               return ((LinkedPlayer)args[0]).z;
            case "getDimension":
               return ((LinkedPlayer)args[0]).dimension;
            case "equals":
               return proxy == args[0];
            case "hashCode":
               return System.identityHashCode(proxy);
            case "toString":
               return "PlayerLinkTracker";
            default:
               throw new UnsupportedOperationException("PlayerLink proxy: " + method.getName());
         }
      }
   }
}
