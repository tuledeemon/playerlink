package com.skript.playerlink.client.link;

import com.skript.playerlink.client.Config;
import com.skript.playerlink.client.ConfigManager;
import com.skript.playerlink.client.PlayerLinkClient;
import java.security.KeyPair;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.ClickEvent.RunCommand;
import net.minecraft.network.chat.HoverEvent.ShowText;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

@Environment(EnvType.CLIENT)
public final class LinkManager {
   private static final String PREFIX = "§b[PlayerLink]§r ";
   private static final long REESTABLISH_THROTTLE_MS = 10000L;
   private static final Set<String> outgoing = ConcurrentHashMap.newKeySet();
   private static final Set<String> incoming = ConcurrentHashMap.newKeySet();
   private static final Map<String, KeyPair> pendingKeyPairs = new ConcurrentHashMap<>();
   private static final Map<String, String> incomingPubKeys = new ConcurrentHashMap<>();
   private static final Map<String, Long> lastReestablishMs = new ConcurrentHashMap<>();
   private static long lastSentMs = 0L;
   private static double lastSentX;
   private static double lastSentY;
   private static double lastSentZ;

   private LinkManager() {
   }

   public static void requestLink(String name) {
      String self = selfName();
      if (name != null && !name.isBlank()) {
         if (name.equalsIgnoreCase(self)) {
            info("§cYou can't link with yourself.");
         } else if (isLinked(name)) {
            info("§7You are already linked with §f" + name + "§7.");
         } else {
            outgoing.add(lower(name));
            send(name, Protocol.req(self, freshPublicKey(name)));
            info("§7Link request sent to §f" + name + "§7. Waiting for them to accept…");
         }
      }
   }

   public static void acceptLink(String name) {
      String self = selfName();
      if (name != null && !name.isBlank()) {
         incoming.remove(lower(name));
         boolean wasLinked = isLinked(name);
         String myPub = null;
         if (Crypto.isAvailable()) {
            try {
               KeyPair kp = Crypto.generateKeyPair();
               myPub = Crypto.encodePublic(kp.getPublic());
               String theirPub = incomingPubKeys.remove(lower(name));
               if (theirPub != null) {
                  String key = Crypto.deriveKeyB64(kp.getPrivate(), theirPub);
                  if (key != null) {
                     storeKey(name, key);
                  }
               }
            } catch (Throwable var7) {
               PlayerLinkClient.LOGGER.warn("Key agreement failed for {}: {}", name, var7.toString());
            }
         }

         addLink(name);
         LinkStore.getOrCreate(name).name = name;
         send(name, Protocol.ack(self, myPub));
         if (!wasLinked) {
            info("§aLinked with §f" + name + "§a — you can now see each other live" + (hasKey(name) ? " §2(encrypted)" : "") + "§a.");
            playSound(SoundEvents.PLAYER_LEVELUP, ConfigManager.get().soundOnLink);
         }
      }
   }

   public static void denyLink(String name) {
      String self = selfName();
      if (name != null && !name.isBlank()) {
         incomingPubKeys.remove(lower(name));
         if (incoming.remove(lower(name))) {
            send(name, Protocol.deny(self));
            info("§7Declined link request from §f" + name + "§7.");
         } else {
            info("§7No pending request from §f" + name + "§7.");
         }
      }
   }

   public static void unlink(String name) {
      String self = selfName();
      if (name != null && !name.isBlank()) {
         boolean had = isLinked(name);
         removeLink(name);
         outgoing.remove(lower(name));
         incoming.remove(lower(name));
         incomingPubKeys.remove(lower(name));
         pendingKeyPairs.remove(lower(name));
         LinkStore.remove(name);
         send(name, Protocol.end(self));
         info(had ? "§7Unlinked from §f" + name + "§7." : "§7No active link with §f" + name + "§7.");
      }
   }

   public static void unlinkAll() {
      String self = selfName();

      for (String name : new ArrayList<>(ConfigManager.get().linkedPlayers)) {
         send(name, Protocol.end(self));
      }

      ConfigManager.get().linkedPlayers.clear();
      ConfigManager.get().linkKeys.clear();
      ConfigManager.save();
      outgoing.clear();
      incoming.clear();
      incomingPubKeys.clear();
      pendingKeyPairs.clear();
      LinkStore.clear();
      info("§7Removed all links.");
   }

   public static boolean handleRaw(String flat) {
      Protocol.Msg m;
      try {
         m = Protocol.decode(flat);
      } catch (Throwable var4) {
         return false;
      }

      if (m == null) {
         return false;
      } else if (m.sender.equalsIgnoreCase(selfName())) {
         return true;
      } else {
         try {
            Minecraft.getInstance().execute(() -> dispatch(m));
         } catch (Throwable var3) {
            PlayerLinkClient.LOGGER.warn("Failed to handle PlayerLink message: {}", var3.toString());
         }

         return true;
      }
   }

   private static void dispatch(Protocol.Msg m) {
      Config cfg = ConfigManager.get();
      if (cfg.enabled) {
         String var2 = m.type;
         switch (var2) {
            case "REQ":
               onRequest(m.sender, m.pubKey);
               break;
            case "ACK":
               onAck(m.sender, m.pubKey);
               break;
            case "DENY":
               onDeny(m.sender);
               break;
            case "END":
               onEnd(m.sender);
               break;
            case "POS":
               onPos(m);
         }
      }
   }

   private static void onRequest(String sender, String pubKey) {
      if (pubKey != null) {
         incomingPubKeys.put(lower(sender), pubKey);
      } else {
         incomingPubKeys.remove(lower(sender));
      }

      if (isLinked(sender)) {
         acceptLink(sender);
      } else if (!ConfigManager.get().autoAccept && !containsIgnoreCase(ConfigManager.get().autoAcceptList, sender)) {
         incoming.add(lower(sender));
         MutableComponent accept = Component.literal(" [Accept]")
            .setStyle(
               Style.EMPTY
                  .withColor(ChatFormatting.GREEN)
                  .withBold(true)
                  .withClickEvent(new RunCommand("/plink accept " + sender))
                  .withHoverEvent(new ShowText(Component.literal("Link with " + sender)))
            );
         MutableComponent deny = Component.literal(" [Deny]")
            .setStyle(
               Style.EMPTY
                  .withColor(ChatFormatting.RED)
                  .withClickEvent(new RunCommand("/plink deny " + sender))
                  .withHoverEvent(new ShowText(Component.literal("Decline")))
            );
         info(Component.literal("§b[PlayerLink]§r §f" + sender + "§7 wants to link with you.").append(accept).append(deny));
         playSound((SoundEvent)SoundEvents.NOTE_BLOCK_PLING.value(), ConfigManager.get().soundOnRequest);
      } else {
         acceptLink(sender);
      }
   }

   private static void onAck(String sender, String pubKey) {
      outgoing.remove(lower(sender));
      KeyPair kp = pendingKeyPairs.remove(lower(sender));
      if (Crypto.isAvailable() && kp != null && pubKey != null) {
         String key = Crypto.deriveKeyB64(kp.getPrivate(), pubKey);
         if (key != null) {
            storeKey(sender, key);
         }
      }

      boolean wasLinked = isLinked(sender);
      addLink(sender);
      LinkStore.getOrCreate(sender).name = sender;
      if (!wasLinked) {
         info("§a" + sender + " accepted your link request — you can now see each other live" + (hasKey(sender) ? " §2(encrypted)" : "") + "§a.");
         playSound(SoundEvents.PLAYER_LEVELUP, ConfigManager.get().soundOnLink);
      }
   }

   private static void onDeny(String sender) {
      if (outgoing.remove(lower(sender))) {
         pendingKeyPairs.remove(lower(sender));
         info("§c" + sender + " declined your link request.");
      }
   }

   private static void onEnd(String sender) {
      if (isLinked(sender)) {
         removeLink(sender);
         LinkStore.remove(sender);
         info("§7" + sender + " unlinked from you.");
      }
   }

   private static void onPos(Protocol.Msg m) {
      if (isLinked(m.sender)) {
         int x;
         int y;
         int z;
         String dim;
         if (m.encBlob != null) {
            String key = ConfigManager.get().linkKeys.get(lower(m.sender));
            if (key == null) {
               reestablish(m.sender);
               return;
            }

            String plain = Crypto.decrypt(key, m.encBlob);
            if (plain == null) {
               reestablish(m.sender);
               return;
            }

            String[] parts = plain.split("\\|");
            if (parts.length < 4) {
               return;
            }

            try {
               x = Integer.parseInt(parts[0].trim());
               y = Integer.parseInt(parts[1].trim());
               z = Integer.parseInt(parts[2].trim());
               dim = parts[3].trim();
            } catch (NumberFormatException var10) {
               return;
            }
         } else {
            x = m.x;
            y = m.y;
            z = m.z;
            dim = m.dimId;
         }

         LinkedPlayer p = LinkStore.getOrCreate(m.sender);
         p.name = m.sender;
         p.x = x + 0.5;
         p.y = y;
         p.z = z + 0.5;
         p.hasPosition = true;
         p.lastUpdateMs = System.currentTimeMillis();

         try {
            p.dimension = ResourceKey.create(Registries.DIMENSION, Identifier.parse(dim));
         } catch (Throwable var9) {
            p.dimension = null;
         }

         if (p.uuid == null) {
            ClientPacketListener nh = Minecraft.getInstance().getConnection();
            if (nh != null) {
               PlayerInfo e = nh.getPlayerInfo(m.sender);
               if (e != null && e.getProfile() != null && e.getProfile().id() != null) {
                  p.uuid = e.getProfile().id();
                  p.name = e.getProfile().name();
               }
            }
         }
      }
   }

   private static void reestablish(String name) {
      if (!pendingKeyPairs.containsKey(lower(name))) {
         long now = System.currentTimeMillis();
         Long last = lastReestablishMs.get(lower(name));
         if (last == null || now - last >= 10000L) {
            lastReestablishMs.put(lower(name), now);
            if (Crypto.isAvailable()) {
               send(name, Protocol.req(selfName(), freshPublicKey(name)));
               if (ConfigManager.get().debugLogging) {
                  PlayerLinkClient.LOGGER.info("[PlayerLink] re-establishing key with {}", name);
               }
            }
         }
      }
   }

   public static void onClientTick() {
      Config cfg = ConfigManager.get();
      if (cfg.enabled && !cfg.linkedPlayers.isEmpty()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null && mc.level != null) {
            ClientPacketListener nh = mc.getConnection();
            if (nh != null) {
               long now = System.currentTimeMillis();
               if (now - lastSentMs >= cfg.posIntervalMs) {
                  double px = mc.player.getX();
                  double py = mc.player.getY();
                  double pz = mc.player.getZ();
                  double moved = Math.abs(px - lastSentX) + Math.abs(py - lastSentY) + Math.abs(pz - lastSentZ);
                  boolean heartbeat = now - lastSentMs >= cfg.heartbeatMs;
                  if (heartbeat || !(moved < cfg.posMinMoveBlocks) || lastSentMs == 0L) {
                     String self = selfName();
                     int x = floor(px);
                     int y = floor(py);
                     int z = floor(pz);
                     String dimId = mc.level.dimension().identifier().toString();
                     String plainPayload = Protocol.pos(self, x, y, z, dimId);
                     String inner = x + "|" + y + "|" + z + "|" + dimId;
                     boolean encrypt = cfg.encryptPositions && Crypto.isAvailable();

                     for (String name : cfg.linkedPlayers) {
                        if (!name.equalsIgnoreCase(self) && nh.getPlayerInfo(name) != null) {
                           String payload = plainPayload;
                           if (encrypt) {
                              String key = cfg.linkKeys.get(lower(name));
                              if (key != null) {
                                 String blob = Crypto.encrypt(key, inner);
                                 if (blob != null) {
                                    payload = Protocol.posEncrypted(self, blob);
                                 }
                              }
                           }

                           send(name, payload);
                        }
                     }

                     lastSentMs = now;
                     lastSentX = px;
                     lastSentY = py;
                     lastSentZ = pz;
                  }
               }
            }
         }
      }
   }

   private static void send(String target, String payload) {
      Minecraft mc = Minecraft.getInstance();
      ClientPacketListener nh = mc.getConnection();
      if (nh != null) {
         String cmd = ConfigManager.get().whisperCommand.trim() + " " + target + " " + payload;

         try {
            nh.sendCommand(cmd);
         } catch (Throwable var6) {
            PlayerLinkClient.LOGGER.warn("Failed to send PlayerLink whisper: {}", var6.toString());
         }

         if (ConfigManager.get().debugLogging) {
            PlayerLinkClient.LOGGER.info("[PlayerLink] -> /{}", cmd);
         }
      }
   }

   private static String freshPublicKey(String name) {
      if (!Crypto.isAvailable()) {
         return null;
      } else {
         try {
            KeyPair kp = Crypto.generateKeyPair();
            pendingKeyPairs.put(lower(name), kp);
            return Crypto.encodePublic(kp.getPublic());
         } catch (Throwable var2) {
            return null;
         }
      }
   }

   public static void onDisconnect() {
      LinkStore.clear();
      outgoing.clear();
      incoming.clear();
      incomingPubKeys.clear();
      pendingKeyPairs.clear();
      lastReestablishMs.clear();
      lastSentMs = 0L;
   }

   public static List<String> links() {
      return ConfigManager.get().linkedPlayers;
   }

   public static boolean isLinked(String name) {
      return containsIgnoreCase(ConfigManager.get().linkedPlayers, name);
   }

   public static boolean hasKey(String name) {
      return name != null && ConfigManager.get().linkKeys.containsKey(lower(name));
   }

   private static void storeKey(String name, String keyB64) {
      ConfigManager.get().linkKeys.put(lower(name), keyB64);
      ConfigManager.save();
   }

   private static void addLink(String name) {
      if (!isLinked(name)) {
         ConfigManager.get().linkedPlayers.add(name);
         ConfigManager.save();
      }
   }

   private static void removeLink(String name) {
      ConfigManager.get().linkedPlayers.removeIf(s -> s.equalsIgnoreCase(name));
      ConfigManager.get().linkKeys.remove(lower(name));
      ConfigManager.save();
   }

   private static boolean containsIgnoreCase(List<String> list, String name) {
      if (list != null && name != null) {
         for (String s : list) {
            if (s != null && s.equalsIgnoreCase(name)) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   private static String lower(String s) {
      return s == null ? null : s.toLowerCase();
   }

   private static String selfName() {
      return Minecraft.getInstance().getUser().getName();
   }

   private static int floor(double d) {
      return (int)Math.floor(d);
   }

   private static void info(String s) {
      info(Component.literal("§b[PlayerLink]§r " + s));
   }

   private static void info(Component t) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         mc.player.displayClientMessage(t, false);
      } else if (mc.gui != null) {
         mc.gui.getChat().addMessage(t);
      }
   }

   private static void playSound(SoundEvent sound, boolean enabled) {
      if (enabled) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null) {
            mc.player.playSound(sound, 1.0F, 1.0F);
         }
      }
   }
}
