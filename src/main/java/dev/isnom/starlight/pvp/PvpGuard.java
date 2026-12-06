package dev.isnom.starlight.pvp;

import dev.isnom.starlight.config.StarlightConfig;
import dev.isnom.starlight.data.StarlightSavedData;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class PvpGuard {
	private static final Map<UUID, Long> LAST_NOTICE = new HashMap<>();
	private static final Map<UUID, Long> LAST_COMBAT = new HashMap<>();

	private PvpGuard() {
	}

	public static void register() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(PvpGuard::allowDamage);
	}

	public static boolean blocksPvp(boolean attackerPlus, boolean victimPlus, boolean samePlayer) {
		if (samePlayer) {
			return false;
		}
		return !(attackerPlus && victimPlus);
	}

	public static void tagCombat(UUID id) {
		if (id != null) {
			LAST_COMBAT.put(id, System.currentTimeMillis());
		}
	}

	public static long combatRemainingMillis(UUID id) {
		Long taggedAt = LAST_COMBAT.get(id);
		if (taggedAt == null) {
			return 0L;
		}
		long window = StarlightConfig.get().pvpCombatTagSeconds() * 1000L;
		return Math.max(0L, window - (System.currentTimeMillis() - taggedAt));
	}

	private static boolean allowDamage(net.minecraft.world.entity.LivingEntity entity, DamageSource source, float amount) {
		if (!(entity instanceof ServerPlayer victim)) {
			return true;
		}
		ServerPlayer attacker = playerCause(source);
		if (attacker == null) {
			return true;
		}
		StarlightSavedData data = StarlightSavedData.get(((ServerLevel) victim.level()).getServer());
		boolean same = attacker.getUUID().equals(victim.getUUID());
		boolean block = blocksPvp(data.pvpPlus(attacker.getUUID()), data.pvpPlus(victim.getUUID()), same);
		if (!block) {
			if (!same) {
				tagCombat(attacker.getUUID());
				tagCombat(victim.getUUID());
			}
			return true;
		}
		notify(attacker);
		return false;
	}

	private static ServerPlayer playerCause(DamageSource source) {
		ServerPlayer direct = asPlayer(source.getEntity());
		if (direct != null) {
			return direct;
		}
		direct = asPlayer(source.getDirectEntity());
		if (direct != null) {
			return direct;
		}
		Entity cause = source.getEntity();
		if (cause instanceof Projectile projectile && projectile.getOwner() instanceof ServerPlayer owner) {
			return owner;
		}
		Entity immediate = source.getDirectEntity();
		if (immediate instanceof Projectile projectile && projectile.getOwner() instanceof ServerPlayer owner) {
			return owner;
		}
		return null;
	}

	private static ServerPlayer asPlayer(Entity entity) {
		return entity instanceof ServerPlayer player ? player : null;
	}

	private static void notify(ServerPlayer attacker) {
		long now = System.currentTimeMillis();
		Long previous = LAST_NOTICE.get(attacker.getUUID());
		if (previous != null && now - previous < 1000L) {
			return;
		}
		LAST_NOTICE.put(attacker.getUUID(), now);
		attacker.sendSystemMessage(Component.literal(StarlightConfig.get().pvpBlockedMessage()).withStyle(style -> style.withColor(0xFFFF55)), true);
	}
}
