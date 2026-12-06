package dev.isnom.starlight.skin;

import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.Multimap;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import dev.isnom.starlight.StarlightCore;
import dev.isnom.starlight.config.SkinFetchConfig;
import dev.isnom.starlight.config.StarlightConfig;
import dev.isnom.starlight.identity.PlayerIdentity;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.objects.PlayerSprite;
import net.minecraft.world.item.component.ResolvableProfile;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class SkinService {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static final HttpClient HTTP = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build();
	private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(2, runnable -> {
		Thread thread = new Thread(runnable, "starlight-skins");
		thread.setDaemon(true);
		return thread;
	});
	private static final ConcurrentHashMap<UUID, CachedSkin> MEMORY = new ConcurrentHashMap<>();
	private static final ConcurrentHashMap<UUID, Boolean> IN_FLIGHT = new ConcurrentHashMap<>();

	private SkinService() {
	}

	public static void load() {
		Path path = cachePath();
		if (!Files.exists(path)) {
			return;
		}
		try {
			Map<String, CachedSkin> stored = GSON.fromJson(Files.readString(path), new TypeToken<Map<String, CachedSkin>>() {}.getType());
			if (stored == null) {
				return;
			}
			stored.forEach((id, skin) -> {
				try {
					if (skin != null && skin.value != null && !skin.value.isBlank()) {
						MEMORY.put(UUID.fromString(id), skin);
					}
				} catch (IllegalArgumentException ignored) {
					// skip a bad cache key
				}
			});
		} catch (Exception error) {
			StarlightCore.LOGGER.warn("No se pudo leer la caché de skins.", error);
		}
	}

	public static Component head(GameProfile live) {
		if (!StarlightConfig.get().chatHead() || live == null) {
			return Component.empty();
		}
		return Component.object(new PlayerSprite(profileFor(live), true));
	}

	public static ResolvableProfile profileFor(GameProfile live) {
		SkinTextures assigned = texturesOf(live);
		if (assigned != null) {
			return resolved(live.id(), live.name(), assigned);
		}
		if (!PlayerIdentity.isPremiumUuid(live.id(), live.name())) {
			return defaultSkin(live.id());
		}
		CachedSkin cached = MEMORY.get(live.id());
		long now = System.currentTimeMillis();
		if (cached != null && cached.value != null && !cached.value.isBlank()) {
			if (stale(cached, now)) {
				schedule(live.id());
			}
			return resolved(live.id(), live.name(), new SkinTextures(cached.value, cached.signature));
		}
		schedule(live.id());
		return defaultSkin(live.id());
	}

	private static SkinTextures texturesOf(GameProfile profile) {
		if (profile == null || profile.properties() == null) {
			return null;
		}
		for (Property property : profile.properties().get("textures")) {
			if (property.value() != null && !property.value().isBlank()) {
				return new SkinTextures(property.value(), property.signature() == null ? "" : property.signature());
			}
		}
		return null;
	}

	private static ResolvableProfile resolved(UUID id, String name, SkinTextures textures) {
		Multimap<String, Property> properties = ArrayListMultimap.create();
		properties.put("textures", textures.toProperty());
		return ResolvableProfile.createResolved(new GameProfile(id, name == null ? "" : name, new PropertyMap(properties)));
	}

	private static ResolvableProfile defaultSkin(UUID id) {
		return ResolvableProfile.createResolved(new GameProfile(id, "", PropertyMap.EMPTY));
	}

	private static boolean stale(CachedSkin cached, long now) {
		long ttl = Math.max(1, StarlightConfig.get().skinFetch().ttlHours) * 3_600_000L;
		return now - cached.fetchedAt >= ttl && now >= cached.nextAttempt;
	}

	private static void schedule(UUID id) {
		if (id == null || StarlightConfig.get().skinFetch().providers.isEmpty()) {
			return;
		}
		if (IN_FLIGHT.putIfAbsent(id, Boolean.TRUE) != null) {
			return;
		}
		EXECUTOR.execute(() -> {
			try {
				fetch(id);
			} finally {
				IN_FLIGHT.remove(id);
			}
		});
	}

	private static void fetch(UUID id) {
		SkinFetchConfig fetch = StarlightConfig.get().skinFetch();
		int timeout = Math.max(250, fetch.timeoutMillis);
		String undashed = id.toString().replace("-", "");
		String dashed = id.toString();
		for (String template : fetch.providers) {
			if (template == null || template.isBlank()) {
				continue;
			}
			String url = template.replace("{uuid}", undashed).replace("{uuid-dashed}", dashed);
			try {
				HttpRequest request = HttpRequest.newBuilder(URI.create(url))
					.timeout(Duration.ofMillis(timeout))
					.header("User-Agent", "StarlightCore/1.0")
					.GET()
					.build();
				HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
				if (response.statusCode() < 200 || response.statusCode() >= 300) {
					continue;
				}
				Optional<SkinTextures> parsed = SkinTextures.parse(response.body());
				if (parsed.isEmpty()) {
					continue;
				}
				remember(id, parsed.get(), System.currentTimeMillis());
				return;
			} catch (Exception error) {
				StarlightCore.LOGGER.debug("No se pudo leer la skin de {} en {}", id, url);
			}
		}
		CachedSkin existing = MEMORY.get(id);
		long retry = System.currentTimeMillis() + 60_000L;
		if (existing == null) {
			CachedSkin miss = new CachedSkin();
			miss.nextAttempt = retry;
			MEMORY.put(id, miss);
		} else {
			existing.nextAttempt = retry;
			save();
		}
	}

	private static void remember(UUID id, SkinTextures textures, long now) {
		CachedSkin skin = new CachedSkin();
		skin.value = textures.value();
		skin.signature = textures.signature();
		skin.fetchedAt = now;
		skin.nextAttempt = now;
		MEMORY.put(id, skin);
		save();
	}

	private static synchronized void save() {
		try {
			Path path = cachePath();
			Files.createDirectories(path.getParent());
			Map<String, CachedSkin> copy = new java.util.LinkedHashMap<>();
			MEMORY.forEach((id, skin) -> {
				if (skin != null && skin.value != null && !skin.value.isBlank()) {
					copy.put(id.toString(), skin);
				}
			});
			Files.writeString(path, GSON.toJson(copy) + "\n");
		} catch (Exception error) {
			StarlightCore.LOGGER.warn("No se pudo guardar la caché de skins.", error);
		}
	}

	private static Path cachePath() {
		return FabricLoader.getInstance().getConfigDir().resolve("starlight_core_skins.json");
	}

	public static final class CachedSkin {
		public String value = "";
		public String signature = "";
		public long fetchedAt;
		public long nextAttempt;
	}
}
