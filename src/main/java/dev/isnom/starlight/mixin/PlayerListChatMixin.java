package dev.isnom.starlight.mixin;

import dev.isnom.starlight.text.ChatDecoration;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(PlayerList.class)
public class PlayerListChatMixin {
	@ModifyVariable(method = "broadcastChatMessage(Lnet/minecraft/network/chat/PlayerChatMessage;Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/network/chat/ChatType$Bound;)V", at = @At("HEAD"), argsOnly = true)
	private ChatType.Bound starlight$decoratePlayer(ChatType.Bound bound, PlayerChatMessage message, ServerPlayer sender) {
		if (sender == null || bound == null) {
			return bound;
		}
		return ChatDecoration.decorate(sender, bound);
	}

	@ModifyVariable(method = "broadcastChatMessage(Lnet/minecraft/network/chat/PlayerChatMessage;Lnet/minecraft/commands/CommandSourceStack;Lnet/minecraft/network/chat/ChatType$Bound;)V", at = @At("HEAD"), argsOnly = true)
	private ChatType.Bound starlight$decorateCommand(ChatType.Bound bound, PlayerChatMessage message, CommandSourceStack source) {
		if (bound == null || source == null) {
			return bound;
		}
		ServerPlayer sender = source.getPlayer();
		if (sender == null) {
			return bound;
		}
		return ChatDecoration.decorate(sender, bound);
	}
}
