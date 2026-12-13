package com.skript.playerlink.client.link;

import java.util.UUID;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

@Environment(EnvType.CLIENT)
public final class LinkedPlayer {
   public volatile String name;
   public volatile UUID uuid;
   public volatile double x;
   public volatile double y;
   public volatile double z;
   public volatile boolean hasPosition = false;
   public volatile ResourceKey<Level> dimension;
   public volatile long lastUpdateMs = 0L;

   public LinkedPlayer(String name) {
      this.name = name;
   }
}
