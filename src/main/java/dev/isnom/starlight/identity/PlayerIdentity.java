package dev.isnom.starlight.identity;

import dev.isnom.starlight.StarlightCore;
import dev.isnom.starlight.data.StarlightSavedData;
import dev.isnom.starlight.data.StoredPlayer;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.CachedUserNameToIdResolver;
import net.minecraft.server.players.NameAndId;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class PlayerIdentity {
	private PlayerIdentity() {
	}

	public static boolean isPremiumUuid(UUID id, String name) {
		if (id == null || name == null || name.isBlank()) {
			return false;
		}
		return !id.equals(UUIDUtil.createOfflinePlayerUUID(name));
	}

	public static Optional<NameAndId> resolve(MinecraftServer server, String rawName) {
		if (rawName == null || rawName.isBlank()) {
			return Optional.empty();
		}
		String name = rawName.trim();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			String onlineName = player.getGameProfile().name();
			if (onlineName != null && onlineName.equalsIgnoreCase(name)) {
				return Optional.of(new NameAndId(player.getUUID(), onlineName));
			}
		}
		StarlightSavedData data = StarlightSavedData.get(server);
		Optional<UUID> storedId = data.findByName(name);
		if (storedId.isPresent()) {
			StoredPlayer stored = data.players().get(storedId.get());
			String storedName = stored != null && stored.name != null && !stored.name.isBlank() ? stored.name : name;
			return Optional.of(new NameAndId(storedId.get(), storedName));
		}
		return localCache(server, name);
	}

	public static Set<String> knownNames(MinecraftServer server) {
		Set<String> names = new LinkedHashSet<>();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (player.getGameProfile().name() != null) {
				names.add(player.getGameProfile().name());
			}
		}
		for (StoredPlayer stored : StarlightSavedData.get(server).players().values()) {
			if (stored.name != null && !stored.name.isBlank()) {
				names.add(stored.name);
			}
		}
		Object resolver = server.services().nameToIdCache();
		if (resolver instanceof CachedUserNameToIdResolver cache) {
			for (Object info : localEntries(cache).values()) {
				NameAndId id = readNameAndId(info);
				if (id != null && id.name() != null && !id.name().isBlank()) {
					names.add(id.name());
				}
			}
		}
		return names;
	}

	private static Optional<NameAndId> localCache(MinecraftServer server, String name) {
		Object resolver = server.services().nameToIdCache();
		if (!(resolver instanceof CachedUserNameToIdResolver cache)) {
			return Optional.empty();
		}
		Object info = localEntries(cache).get(name.toLowerCase(Locale.ROOT));
		NameAndId id = readNameAndId(info);
		return Optional.ofNullable(id);
	}

	@SuppressWarnings("unchecked")
	private static Map<String, ?> localEntries(CachedUserNameToIdResolver cache) {
		try {
			Field field = CachedUserNameToIdResolver.class.getDeclaredField("profilesByName");
			field.setAccessible(true);
			return (Map<String, ?>) field.get(cache);
		} catch (ReflectiveOperationException error) {
			StarlightCore.LOGGER.warn("No se pudo leer la caché local de nombres sin consultar a Mojang.", error);
			return Map.of();
		}
	}

	private static NameAndId readNameAndId(Object info) {
		if (info == null) {
			return null;
		}
		try {
			Method method = info.getClass().getDeclaredMethod("nameAndId");
			method.setAccessible(true);
			Object value = method.invoke(info);
			return value instanceof NameAndId id ? id : null;
		} catch (ReflectiveOperationException error) {
			return null;
		}
	}
}
