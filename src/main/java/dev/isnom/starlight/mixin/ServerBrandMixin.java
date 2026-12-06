package dev.isnom.starlight.mixin;

import dev.isnom.starlight.config.StarlightConfig;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = MinecraftServer.class, priority = 2000)
public class ServerBrandMixin {
	@Inject(method = "getServerModName", at = @At("RETURN"), cancellable = true)
	private void starlight$brand(CallbackInfoReturnable<String> cir) {
		cir.setReturnValue(StarlightConfig.get().brand());
	}
}
