package dev.isnom.starlight.mixin;

import dev.isnom.starlight.profile.ProfileService;
import net.minecraft.network.protocol.common.ServerboundCustomClickActionPacket;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerCommonPacketListenerImpl.class)
public class CustomClickMixin {
	@Inject(method = "handleCustomClickAction", at = @At("RETURN"))
	private void starlight$profileClick(ServerboundCustomClickActionPacket packet, CallbackInfo ci) {
		if (!ProfileService.CLICK_ID.equals(packet.id())) {
			return;
		}
		if (!((Object) this instanceof ServerGamePacketListenerImpl game)) {
			return;
		}
		ProfileService.handleClick(game.getPlayer(), packet.payload().orElse(null));
	}
}
