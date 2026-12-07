package dev.isnom.starlight.mixin;

import dev.isnom.starlight.auth.EasyAuthGate;
import dev.isnom.starlight.display.NamePlate;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
public class ServerPlayerTabMixin {
	@Inject(method = "getTabListDisplayName", at = @At("HEAD"), cancellable = true)
	private void starlight$tabName(CallbackInfoReturnable<Component> cir) {
		ServerPlayer self = (ServerPlayer) (Object) this;
		String name = self.getGameProfile().name() == null ? "" : self.getGameProfile().name();
		if (!EasyAuthGate.allowsBadges(self)) {
			cir.setReturnValue(Component.literal(name));
			return;
		}
		cir.setReturnValue(NamePlate.line(self.level().getServer(), self.getUUID(), name));
	}
}
