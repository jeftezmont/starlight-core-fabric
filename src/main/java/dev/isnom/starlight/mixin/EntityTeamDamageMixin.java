package dev.isnom.starlight.mixin;

import dev.isnom.starlight.display.DisplayTeams;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public class EntityTeamDamageMixin {
	@Inject(method = "doTeamsAllowDamage", at = @At("HEAD"), cancellable = true)
	private void starlight$logicalFriendlyFire(Entity other, CallbackInfoReturnable<Boolean> cir) {
		if (!((Object) this instanceof ServerPlayer self) || !(other instanceof ServerPlayer them)) {
			return;
		}
		if (!(self.level() instanceof ServerLevel level)) {
			return;
		}
		if (DisplayTeams.sameLogicalTeamBlocksDamage(level.getServer(), self.getUUID(), them.getUUID())) {
			cir.setReturnValue(false);
		}
	}
}
