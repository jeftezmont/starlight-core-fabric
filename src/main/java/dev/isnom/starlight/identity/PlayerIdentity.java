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
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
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
		return resolve(server, rawName, false);
	}

	public static Optional<NameAndId> resolveKnown(MinecraftServer server, String rawName) {
		return resolve(server, rawName, false);
	}

	public static Optional<NameAndId> resolveStored(MinecraftServer server, String rawName) {
		return resolve(server, rawName, true);
	}

	private static Optional<NameAndId> resolve(MinecraftServer server, String rawName, boolean allowStoredOnly) {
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
		Optional<NameAndId> cached = localCache(server, name);
		if (cached.isPresent()) {
			return cached;
		}
		if (!allowStoredOnly) {
			return Optional.empty();
		}
		StarlightSavedData data = StarlightSavedData.get(server);
		Optional<UUID> storedId = data.findByName(name);
		if (storedId.isEmpty()) {
			return Optional.empty();
		}
		StoredPlayer stored = data.players().get(storedId.get());
		String storedName = stored != null && stored.name != null && !stored.name.isBlank() ? stored.name : name;
		return Optional.of(new NameAndId(storedId.get(), storedName));
	}

	public static boolean looksAlike(String left, String right) {
		if (left == null || right == null || left.isBlank() || right.isBlank()) {
			return false;
		}
		if (left.equalsIgnoreCase(right)) {
			return false;
		}
		return fold(left).equals(fold(right));
	}

	public static String fold(String name) {
		StringBuilder folded = new StringBuilder(name.length());
		for (int i = 0; i < name.length(); i++) {
			char current = Character.toLowerCase(name.charAt(i));
			folded.append(switch (current) {
				case '1', 'i', 'l', '|' -> 'l';
				case '0', 'o' -> 'o';
				default -> current;
			});
		}
		return folded.toString();
	}

	public static String distinction(String name) {
		if (name == null || name.isBlank()) {
			return "";
		}
		StringBuilder notes = new StringBuilder();
		for (int i = 0; i < name.length(); i++) {
			char current = name.charAt(i);
			String kind = switch (Character.toLowerCase(current)) {
				case '1' -> "dígito 1";
				case 'l' -> "letra l";
				case 'i' -> "letra i";
				case '|' -> "barra";
				case '0' -> "dígito 0";
				case 'o' -> "letra o";
				default -> null;
			};
			if (kind == null) {
				continue;
			}
			if (!notes.isEmpty()) {
				notes.append(", ");
			}
			notes.append("pos ").append(i + 1).append(" «").append(current).append("» (").append(kind).append(")");
		}
		return notes.toString();
	}

	public static List<String> lookalikeNames(MinecraftServer server, String name) {
		List<String> found = new ArrayList<>();
		for (String candidate : knownNames(server)) {
			if (looksAlike(name, candidate) && found.stream().noneMatch(existing -> existing.equalsIgnoreCase(candidate))) {
				found.add(candidate);
			}
		}
		return found;
	}

	public static String unknownMessage(MinecraftServer server, String name) {
		List<String> likes = lookalikeNames(server, name);
		if (likes.isEmpty()) {
			return "No hay un UUID conocido para «" + name + "». Tiene que haber entrado al servidor; no se crea un registro solo con el nombre.";
		}
		return "No hay un UUID conocido para «" + name + "». Se parece a: " + String.join(", ", likes) + ". Revisa /prank list o usa /prank migrar.";
	}

	public static boolean isInProfileCache(MinecraftServer server, UUID id) {
		if (id == null) {
			return false;
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (id.equals(player.getUUID())) {
				return true;
			}
		}
		Object resolver = server.services().nameToIdCache();
		if (!(resolver instanceof CachedUserNameToIdResolver cache)) {
			return false;
		}
		for (Object info : localEntries(cache).values()) {
			NameAndId cached = readNameAndId(info);
			if (cached != null && id.equals(cached.id())) {
				return true;
			}
		}
		return false;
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
