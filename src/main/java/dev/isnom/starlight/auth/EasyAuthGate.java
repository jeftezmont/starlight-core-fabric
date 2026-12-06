package dev.isnom.starlight.auth;

import dev.isnom.starlight.StarlightCore;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;

import java.lang.reflect.Method;

/**
 * Soft check against EasyAuth ({@code xyz.nikitacartes.easyauth.interfaces.PlayerAuth}).
 * The mod is never required. If it is absent or its API moved, badges stay visible.
 */
public final class EasyAuthGate {
	private static final String PLAYER_AUTH = "xyz.nikitacartes.easyauth.interfaces.PlayerAuth";
	private static volatile boolean lookedUp;
	private static volatile Method isAuthenticated;

	private EasyAuthGate() {
	}

	public static boolean allowsBadges(ServerPlayer player) {
		if (player == null || !FabricLoader.getInstance().isModLoaded("easyauth")) {
			return true;
		}
		Method method = authenticatedMethod();
		if (method == null) {
			return true;
		}
		try {
			if (!method.getDeclaringClass().isInstance(player)) {
				return true;
			}
			return Boolean.TRUE.equals(method.invoke(player));
		} catch (Throwable error) {
			StarlightCore.LOGGER.warn("EasyAuth está instalado, pero no se pudo leer easyAuth$isAuthenticated. Se muestran las insignias.", error);
			return true;
		}
	}

	private static Method authenticatedMethod() {
		if (lookedUp) {
			return isAuthenticated;
		}
		synchronized (EasyAuthGate.class) {
			if (lookedUp) {
				return isAuthenticated;
			}
			lookedUp = true;
			try {
				Class<?> type = Class.forName(PLAYER_AUTH);
				isAuthenticated = type.getMethod("easyAuth$isAuthenticated");
			} catch (Throwable error) {
				StarlightCore.LOGGER.warn("EasyAuth está instalado, pero no se encontró PlayerAuth.easyAuth$isAuthenticated.", error);
				isAuthenticated = null;
			}
			return isAuthenticated;
		}
	}
}
