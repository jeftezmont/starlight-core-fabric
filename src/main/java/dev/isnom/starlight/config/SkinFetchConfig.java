package dev.isnom.starlight.config;

import java.util.ArrayList;
import java.util.List;

public final class SkinFetchConfig {
	public int timeoutMillis = 2500;
	public int ttlHours = 24;
	public List<String> providers = defaultProviders();

	public static SkinFetchConfig createDefault() {
		SkinFetchConfig config = new SkinFetchConfig();
		config.providers = defaultProviders();
		return config;
	}

	public static List<String> defaultProviders() {
		List<String> providers = new ArrayList<>();
		providers.add("https://sessionserver.mojang.com/session/minecraft/profile/{uuid}?unsigned=false");
		providers.add("https://api.minetools.eu/profile/{uuid}");
		providers.add("https://api.ashcon.app/mojang/v2/user/{uuid}");
		return providers;
	}
}
