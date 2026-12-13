package com.skript.playerlink.client.hud;

import com.skript.playerlink.client.Config;
import com.skript.playerlink.client.ConfigManager;
import com.skript.playerlink.client.SkinColorCache;
import com.skript.playerlink.client.link.LinkStore;
import com.skript.playerlink.client.link.LinkedPlayer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

@Environment(EnvType.CLIENT)
public final class LinkHud {
   private static final int C_BG = 1711276032;
   private static final int C_NAME = -1;
   private static final int C_DIM = -5197648;
   private static final int C_STALE = -8355712;
   private static final int C_OFF = -9737365;

   private LinkHud() {
   }

   public static void render(GuiGraphics ctx) {
      Config cfg = ConfigManager.get();
      if (cfg.enabled && cfg.hudEnabled) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null && mc.level != null) {
            if (!mc.options.hideGui && !mc.getDebugOverlay().showDebugScreen()) {
               if (!cfg.linkedPlayers.isEmpty()) {
                  Font tr = mc.font;
                  ResourceKey<Level> myDim = mc.level.dimension();
                  double px = mc.player.getX();
                  double py = mc.player.getY();
                  double pz = mc.player.getZ();
                  float yaw = mc.player.getYRot();
                  int x = cfg.hudX;
                  int y = cfg.hudY;
                  int rowH = 9 + 4;
                  int dot = 6;

                  for (String name : cfg.linkedPlayers) {
                     LinkedPlayer p = LinkStore.get(name);
                     boolean offline = mc.getConnection() == null || mc.getConnection().getPlayerInfo(name) == null;
                     String label;
                     int color;
                     if (p == null || !p.hasPosition) {
                        label = name + " §8· " + (offline ? "offline" : "waiting…");
                        color = -9737365;
                     } else if (p.dimension != null && !p.dimension.equals(myDim)) {
                        label = name + " §8· " + dimShort(p.dimension);
                        color = -5197648;
                     } else {
                        boolean stale = LinkStore.isStale(p);
                        if (stale && !cfg.hudShowStale) {
                           continue;
                        }

                        StringBuilder sb = new StringBuilder(name);
                        if (cfg.hudShowDistance) {
                           double dx = p.x - px;
                           double dy = p.y - py;
                           double dz = p.z - pz;
                           sb.append("  §7").append((int)Math.sqrt(dx * dx + dy * dy + dz * dz)).append("m");
                        }

                        if (cfg.hudShowDirection) {
                           sb.append(" §f").append(arrow(px, pz, p.x, p.z, yaw));
                        }

                        if (stale) {
                           sb.append(" §8(stale)");
                        }

                        label = sb.toString();
                        color = stale ? -8355712 : -1;
                     }

                     int textW = tr.width(label);
                     int rowW = dot + 4 + textW;
                     ctx.fill(x - 2, y - 2, x + rowW + 2, y + 9 + 2, 1711276032);
                     int dotColor = p != null && p.uuid != null ? SkinColorCache.colorFor(p.uuid) : -5592406;
                     ctx.fill(x, y, x + dot, y + dot, dotColor);
                     ctx.drawString(tr, label, x + dot + 4, y, color, true);
                     y += rowH;
                  }
               }
            }
         }
      }
   }

   private static String arrow(double px, double pz, double tx, double tz, float playerYaw) {
      double targetYaw = Math.toDegrees(Math.atan2(-(tx - px), tz - pz));
      double rel = Mth.wrapDegrees(targetYaw - playerYaw);
      if (rel > -45.0 && rel <= 45.0) {
         return "↑";
      } else if (rel > 45.0 && rel <= 135.0) {
         return "→";
      } else {
         return rel > -135.0 && rel <= -45.0 ? "←" : "↓";
      }
   }

   private static String dimShort(ResourceKey<Level> dim) {
      String path = dim.identifier().getPath();

      return switch (path) {
         case "overworld" -> "Overworld";
         case "the_nether" -> "Nether";
         case "the_end" -> "End";
         default -> path;
      };
   }
}
