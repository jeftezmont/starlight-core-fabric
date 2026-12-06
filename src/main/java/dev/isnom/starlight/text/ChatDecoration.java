package dev.isnom.starlight.text;

import com.mojang.authlib.GameProfile;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class ChatDecoration {
	private ChatDecoration() {
	}

	public static Component decorateName(GameProfile profile, Component originalName) {
		return Component.empty()
			.append(BadgeRenderer.playerHead(profile))
			.append(Component.literal(" "))
			.append(originalName);
	}

	public static ChatType.Bound decorate(ServerPlayer sender, ChatType.Bound bound) {
		return new ChatType.Bound(bound.chatType(), decorateName(sender.getGameProfile(), bound.name()), bound.targetName());
	}
}
