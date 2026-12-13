package com.skript.playerlink.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public class Config {
   public boolean enabled = true;
   public boolean debugLogging = false;
   public String whisperCommand = "msg";
   public int posIntervalMs = 3000;
   public double posMinMoveBlocks = 1.0;
   public int heartbeatMs = 8000;
   public boolean encryptPositions = true;
   public List<String> linkedPlayers = new ArrayList<>();
   public Map<String, String> linkKeys = new HashMap<>();
   public boolean autoAccept = false;
   public List<String> autoAcceptList = new ArrayList<>();
   public int staleMs = 20000;
   public boolean worldMapHeads = true;
   public boolean minimapHeads = true;
   public boolean hudEnabled = true;
   public int hudX = 4;
   public int hudY = 4;
   public boolean hudShowDistance = true;
   public boolean hudShowDirection = true;
   public boolean hudShowStale = true;
   public boolean soundOnRequest = true;
   public boolean soundOnLink = true;
   public boolean translucentUI = false;

   public Config copy() {
      Config c = new Config();
      c.enabled = this.enabled;
      c.debugLogging = this.debugLogging;
      c.whisperCommand = this.whisperCommand;
      c.posIntervalMs = this.posIntervalMs;
      c.posMinMoveBlocks = this.posMinMoveBlocks;
      c.heartbeatMs = this.heartbeatMs;
      c.encryptPositions = this.encryptPositions;
      c.linkedPlayers = new ArrayList<>(this.linkedPlayers);
      c.linkKeys = new HashMap<>(this.linkKeys);
      c.autoAccept = this.autoAccept;
      c.autoAcceptList = new ArrayList<>(this.autoAcceptList);
      c.staleMs = this.staleMs;
      c.worldMapHeads = this.worldMapHeads;
      c.minimapHeads = this.minimapHeads;
      c.hudEnabled = this.hudEnabled;
      c.hudX = this.hudX;
      c.hudY = this.hudY;
      c.hudShowDistance = this.hudShowDistance;
      c.hudShowDirection = this.hudShowDirection;
      c.hudShowStale = this.hudShowStale;
      c.soundOnRequest = this.soundOnRequest;
      c.soundOnLink = this.soundOnLink;
      c.translucentUI = this.translucentUI;
      return c;
   }
}
