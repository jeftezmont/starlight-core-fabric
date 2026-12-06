package dev.isnom.starlight.mixin;

import dev.isnom.starlight.display.DisplayTeams;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.world.scores.PlayerTeam;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerScoreboard.class)
public class ServerScoreboardMixin {
	@Shadow
	@Final
	private MinecraftServer server;

	@Inject(method = "addPlayerToTeam", at = @At("RETURN"))
	private void starlight$joined(String playerName, PlayerTeam team, CallbackInfoReturnable<Boolean> cir) {
		DisplayTeams.onJoinedTeam(this.server, playerName, team);
	}

	@Inject(method = "removePlayerFromTeam(Ljava/lang/String;Lnet/minecraft/world/scores/PlayerTeam;)V", at = @At("RETURN"))
	private void starlight$left(String playerName, PlayerTeam team, CallbackInfo ci) {
		DisplayTeams.onLeftTeam(this.server, playerName, team);
	}

	@Inject(method = "onTeamChanged", at = @At("RETURN"))
	private void starlight$changed(PlayerTeam team, CallbackInfo ci) {
		DisplayTeams.onLogicalTeamChanged(this.server, team);
	}

	@Inject(method = "onTeamRemoved", at = @At("RETURN"))
	private void starlight$removed(PlayerTeam team, CallbackInfo ci) {
		if (team != null) {
			DisplayTeams.onLogicalTeamRemoved(this.server, team.getName());
		}
	}
}
