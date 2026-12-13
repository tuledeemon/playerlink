package com.skript.playerlink.client;

import com.skript.playerlink.client.command.Commands;
import com.skript.playerlink.client.hud.LinkHud;
import com.skript.playerlink.client.link.LinkManager;
import com.skript.playerlink.client.xaero.XaeroTrackerBridge;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.Disconnect;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Environment(EnvType.CLIENT)
public class PlayerLinkClient implements ClientModInitializer {
   public static final String MOD_ID = "playerlink";
   public static final Logger LOGGER = LoggerFactory.getLogger("playerlink");
   private int xaeroCooldown = 0;

   public void onInitializeClient() {
      ConfigManager.init();
      Commands.register();
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)mc -> {
         if (mc.player != null) {
            LinkManager.onClientTick();
            if (++this.xaeroCooldown >= 20) {
               this.xaeroCooldown = 0;
               XaeroTrackerBridge.tickRegister();
            }
         }
      });
      ClientPlayConnectionEvents.DISCONNECT.register((Disconnect)(handler, client) -> {
         LinkManager.onDisconnect();
         SkinColorCache.clear();
      });
      HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("playerlink", "tracker"), (context, tickCounter) -> LinkHud.render(context));
      LOGGER.info("Player Link initialized — config at {}", ConfigManager.path());
   }
}
