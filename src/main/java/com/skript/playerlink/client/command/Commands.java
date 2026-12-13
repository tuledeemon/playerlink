package com.skript.playerlink.client.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.skript.playerlink.client.ConfigManager;
import com.skript.playerlink.client.link.LinkManager;
import com.skript.playerlink.client.link.LinkStore;
import com.skript.playerlink.client.link.LinkedPlayer;
import com.skript.playerlink.client.modmenu.ConfigScreen;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;

@Environment(EnvType.CLIENT)
public final class Commands {
   private Commands() {
   }

   public static void register() {
      ClientCommandRegistrationCallback.EVENT
         .register(
            (ClientCommandRegistrationCallback)(dispatcher, registryAccess) -> {
               LiteralArgumentBuilder<FabricClientCommandSource> root = ClientCommandManager.literal("plink");
               root.then(
                  ClientCommandManager.literal("request")
                     .then(ClientCommandManager.argument("player", StringArgumentType.word()).suggests(Commands::suggestOnlinePlayers).executes(ctx -> {
                        LinkManager.requestLink(StringArgumentType.getString(ctx, "player"));
                        return 1;
                     }))
               );
               root.then(ClientCommandManager.literal("accept").then(ClientCommandManager.argument("player", StringArgumentType.word()).executes(ctx -> {
                  LinkManager.acceptLink(StringArgumentType.getString(ctx, "player"));
                  return 1;
               })));
               root.then(ClientCommandManager.literal("deny").then(ClientCommandManager.argument("player", StringArgumentType.word()).executes(ctx -> {
                  LinkManager.denyLink(StringArgumentType.getString(ctx, "player"));
                  return 1;
               })));
               root.then(
                  ClientCommandManager.literal("unlink")
                     .then(ClientCommandManager.argument("player", StringArgumentType.word()).suggests(Commands::suggestLinked).executes(ctx -> {
                        LinkManager.unlink(StringArgumentType.getString(ctx, "player"));
                        return 1;
                     }))
               );
               root.then(ClientCommandManager.literal("unlinkall").executes(ctx -> {
                  LinkManager.unlinkAll();
                  return 1;
               }));
               root.then(ClientCommandManager.literal("list").executes(Commands::listLinks));
               root.then(ClientCommandManager.literal("toggle").executes(ctx -> {
                  ConfigManager.get().enabled = !ConfigManager.get().enabled;
                  ConfigManager.save();
                  feedback(ctx, "§7PlayerLink: " + (ConfigManager.get().enabled ? "§aenabled" : "§cdisabled"));
                  return 1;
               }));
               root.then(ClientCommandManager.literal("set").then(ClientCommandManager.argument("key", StringArgumentType.word()).suggests((c, b) -> {
                  for (String k : ConfigManager.listKeys()) {
                     b.suggest(k);
                  }

                  return b.buildFuture();
               }).then(ClientCommandManager.argument("value", StringArgumentType.greedyString()).executes(ctx -> {
                  String key = StringArgumentType.getString(ctx, "key");
                  String val = StringArgumentType.getString(ctx, "value");

                  try {
                     String res = ConfigManager.setField(key, val);
                     if (res == null) {
                        ((FabricClientCommandSource)ctx.getSource()).sendError(Component.literal("Unknown key: " + key));
                     } else {
                        feedback(ctx, "§7" + key + " §f= §a" + res);
                     }
                  } catch (Exception var4) {
                     ((FabricClientCommandSource)ctx.getSource()).sendError(Component.literal("Invalid value: " + var4.getMessage()));
                  }

                  return 1;
               }))));
               root.then(ClientCommandManager.literal("get").then(ClientCommandManager.argument("key", StringArgumentType.word()).suggests((c, b) -> {
                  for (String k : ConfigManager.listKeys()) {
                     b.suggest(k);
                  }

                  return b.buildFuture();
               }).executes(ctx -> {
                  String key = StringArgumentType.getString(ctx, "key");
                  String v = ConfigManager.getField(key);
                  if (v == null) {
                     ((FabricClientCommandSource)ctx.getSource()).sendError(Component.literal("Unknown key: " + key));
                  } else {
                     feedback(ctx, "§7" + key + " §f= §a" + v);
                  }

                  return 1;
               })));
               root.then(ClientCommandManager.literal("config").executes(ctx -> {
                  Minecraft mc = Minecraft.getInstance();
                  mc.schedule(() -> mc.setScreen(new ConfigScreen(null)));
                  return 1;
               }));
               root.then(ClientCommandManager.literal("dump").executes(ctx -> {
                  List<String> keys = ConfigManager.listKeys();
                  feedback(ctx, "§7── PlayerLink config (" + keys.size() + " keys) ──");

                  for (String k : keys) {
                     feedback(ctx, "§7" + k + " §f= §a" + ConfigManager.getField(k));
                  }

                  feedback(ctx, "§8file: " + ConfigManager.path());
                  return 1;
               }));
               root.then(ClientCommandManager.literal("reload").executes(ctx -> {
                  ConfigManager.load();
                  feedback(ctx, "§7PlayerLink config reloaded.");
                  return 1;
               }));
               root.then(ClientCommandManager.literal("help").executes(Commands::help));
               root.executes(Commands::help);
               LiteralCommandNode<FabricClientCommandSource> node = dispatcher.register(root);
               dispatcher.register((LiteralArgumentBuilder)ClientCommandManager.literal("pl").redirect(node));
            }
         );
   }

   private static CompletableFuture<Suggestions> suggestOnlinePlayers(CommandContext<FabricClientCommandSource> ctx, SuggestionsBuilder b) {
      ClientPacketListener nh = Minecraft.getInstance().getConnection();
      String self = Minecraft.getInstance().getUser().getName();
      if (nh != null) {
         for (PlayerInfo e : nh.getOnlinePlayers()) {
            String n = e.getProfile() == null ? null : e.getProfile().name();
            if (n != null && !n.equalsIgnoreCase(self)) {
               b.suggest(n);
            }
         }
      }

      return b.buildFuture();
   }

   private static CompletableFuture<Suggestions> suggestLinked(CommandContext<FabricClientCommandSource> ctx, SuggestionsBuilder b) {
      for (String n : ConfigManager.get().linkedPlayers) {
         b.suggest(n);
      }

      return b.buildFuture();
   }

   private static int listLinks(CommandContext<FabricClientCommandSource> ctx) {
      List<String> links = LinkManager.links();
      if (links.isEmpty()) {
         feedback(ctx, "§7You have no links. Use §f/plink request <player>§7.");
         return 1;
      } else {
         feedback(ctx, "§7── Linked players (" + links.size() + ") ──");
         ClientPacketListener nh = Minecraft.getInstance().getConnection();

         for (String name : links) {
            LinkedPlayer p = LinkStore.get(name);
            String status;
            if (nh != null && nh.getPlayerInfo(name) == null) {
               status = "§8offline";
            } else if (p == null || !p.hasPosition) {
               status = "§ewaiting…";
            } else if (LinkStore.isStale(p)) {
               status = "§e" + (int)Math.floor(p.x) + ", " + (int)Math.floor(p.y) + ", " + (int)Math.floor(p.z) + " §8(stale)";
            } else {
               status = "§a" + (int)Math.floor(p.x) + ", " + (int)Math.floor(p.y) + ", " + (int)Math.floor(p.z);
            }

            String lock = LinkManager.hasKey(name) ? " §2\ud83d\udd12" : "";
            feedback(ctx, "§f" + name + " §7— " + status + lock);
         }

         return 1;
      }
   }

   private static int help(CommandContext<FabricClientCommandSource> ctx) {
      feedback(ctx, "§b── Player Link ──");
      feedback(ctx, "§f/plink request <player> §7— ask a friend (who has the mod) to link");
      feedback(ctx, "§f/plink accept <player> §7— accept their request");
      feedback(ctx, "§f/plink deny <player> §7— decline a request");
      feedback(ctx, "§f/plink unlink <player> §7— stop sharing with someone");
      feedback(ctx, "§f/plink unlinkall §7— remove every link");
      feedback(ctx, "§f/plink list §7— show your links and their positions (\ud83d\udd12 = encrypted)");
      feedback(ctx, "§f/plink toggle §7— turn the mod on/off");
      feedback(ctx, "§f/plink config §7— open the settings GUI");
      feedback(ctx, "§f/plink set <key> <value> §7— change a setting from chat (e.g. whisperCommand)");
      feedback(ctx, "§8Coordinates are end-to-end encrypted by default (key agreed at link time).");
      feedback(ctx, "§8Tip: if /msg isn't your server's whisper command, run /plink set whisperCommand w");
      return 1;
   }

   private static void feedback(CommandContext<FabricClientCommandSource> ctx, String s) {
      ((FabricClientCommandSource)ctx.getSource()).sendFeedback(Component.literal(s));
   }
}
