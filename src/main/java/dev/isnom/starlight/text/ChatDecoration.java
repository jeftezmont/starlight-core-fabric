package dev.isnom.starlight.text;

import com.mojang.authlib.GameProfile;
import dev.isnom.starlight.config.StarlightConfig;
import dev.isnom.starlight.skin.SkinService;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

public final class ChatDecoration {
	private ChatDecoration() {
	}

	public static Component decorateName(GameProfile profile, Component originalName) {
		MutableComponent line = Component.empty();
		if (StarlightConfig.get().chatHead()) {
			line.append(SkinService.head(profile)).append(Component.literal(" "));
		}
		return line.append(originalName);
	}

	public static ChatType.Bound decorate(ServerPlayer sender, ChatType.Bound bound) {
		return new ChatType.Bound(bound.chatType(), decorateName(sender.getGameProfile(), bound.name()), bound.targetName());
	}
}
