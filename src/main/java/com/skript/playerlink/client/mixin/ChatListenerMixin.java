package com.skript.playerlink.client.mixin;

import com.mojang.authlib.GameProfile;
import com.skript.playerlink.client.link.LinkManager;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.network.chat.ChatType.Bound;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin(
   targets = {"net/minecraft/client/multiplayer/chat/ChatListener"}
)
public abstract class ChatListenerMixin {
   @Inject(
      method = {"handleSystemMessage"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void playerlink$onGame(Component message, boolean overlay, CallbackInfo ci) {
      if (message != null && LinkManager.handleRaw(message.getString())) {
         ci.cancel();
      }
   }

   @Inject(
      method = {"handleDisguisedChatMessage"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void playerlink$onProfileless(Component message, Bound params, CallbackInfo ci) {
      if (message != null && LinkManager.handleRaw(message.getString())) {
         ci.cancel();
      }
   }

   @Inject(
      method = {"handlePlayerChatMessage"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void playerlink$onSigned(PlayerChatMessage message, GameProfile sender, Bound params, CallbackInfo ci) {
      if (message != null && LinkManager.handleRaw(message.signedContent())) {
         ci.cancel();
      }
   }
}
