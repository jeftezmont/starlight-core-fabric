package dev.isnom.starlight.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.isnom.starlight.StarlightCore;
import dev.isnom.starlight.prank.PrankLevels;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.TextColor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

public final class StarlightConfig {
	public static final String DEFAULT_BRAND = "Starlight Core (ISNOM) 26.3";
	public static final String DEFAULT_PVP_MESSAGE = "El PvP está bloqueado: un jugador con nivel Sin pranks no puede hacer ni recibir daño de otros jugadores.";

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static StarlightConfig instance = defaults();

	public String brand = DEFAULT_BRAND;
	public String pvpBlockedMessage = DEFAULT_PVP_MESSAGE;
	public Map<String, LevelEntry> levels = new LinkedHashMap<>();
	public Map<String, MedalEntry> medals = new LinkedHashMap<>();

	public static StarlightConfig get() {
		return instance;
	}

	public static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve("starlight_core.json");
	}

	public static void load() {
		Path path = path();
		StarlightConfig loaded = defaults();
		boolean rewrite = true;
		if (Files.exists(path)) {
			try {
				StarlightConfig parsed = GSON.fromJson(Files.readString(path, StandardCharsets.UTF_8), StarlightConfig.class);
				if (parsed != null) {
					loaded = parsed;
					rewrite = mergeDefaults(loaded);
				}
			} catch (Exception error) {
				StarlightCore.LOGGER.error("No se pudo leer config/starlight_core.json. Se usan los valores por defecto.", error);
				loaded = defaults();
				rewrite = true;
			}
		}
		if (loaded.brand == null || loaded.brand.isBlank()) {
			loaded.brand = DEFAULT_BRAND;
			rewrite = true;
		}
		if (loaded.pvpBlockedMessage == null || loaded.pvpBlockedMessage.isBlank()) {
			loaded.pvpBlockedMessage = DEFAULT_PVP_MESSAGE;
			rewrite = true;
		}
		if (loaded.levels == null) {
			loaded.levels = new LinkedHashMap<>();
		}
		if (loaded.medals == null) {
			loaded.medals = new LinkedHashMap<>();
		}
		instance = loaded;
		if (rewrite) {
			save(loaded);
		}
	}

	public String brand() {
		return brand == null || brand.isBlank() ? DEFAULT_BRAND : brand;
	}

	public String pvpBlockedMessage() {
		return pvpBlockedMessage == null || pvpBlockedMessage.isBlank() ? DEFAULT_PVP_MESSAGE : pvpBlockedMessage;
	}

	public LevelEntry level(String id) {
		return levels.get(id);
	}

	public MedalEntry medal(String id) {
		return medals.get(id);
	}

	public static int color(String hex, int fallback) {
		if (hex == null) {
			return fallback;
		}
		TextColor parsed = TextColor.parseColor(hex.trim()).result().orElse(null);
		return parsed == null ? fallback : parsed.getValue();
	}

	private static boolean mergeDefaults(StarlightConfig loaded) {
		boolean changed = false;
		StarlightConfig base = defaults();
		if (loaded.levels == null) {
			loaded.levels = new LinkedHashMap<>();
			changed = true;
		}
		if (loaded.medals == null) {
			loaded.medals = new LinkedHashMap<>();
			changed = true;
		}
		for (Map.Entry<String, LevelEntry> entry : base.levels.entrySet()) {
			if (!loaded.levels.containsKey(entry.getKey())) {
				loaded.levels.put(entry.getKey(), entry.getValue());
				changed = true;
			}
		}
		for (Map.Entry<String, MedalEntry> entry : base.medals.entrySet()) {
			if (!loaded.medals.containsKey(entry.getKey())) {
				loaded.medals.put(entry.getKey(), entry.getValue());
				changed = true;
			}
		}
		return changed;
	}

	private static void save(StarlightConfig config) {
		try {
			Path path = path();
			Files.createDirectories(path.getParent());
			Files.writeString(path, GSON.toJson(config) + "\n", StandardCharsets.UTF_8);
		} catch (IOException error) {
			StarlightCore.LOGGER.error("No se pudo escribir config/starlight_core.json", error);
		}
	}

	private static StarlightConfig defaults() {
		StarlightConfig config = new StarlightConfig();
		config.levels = new LinkedHashMap<>();
		config.levels.put(PrankLevels.SIN_PRANKS, new LevelEntry(
			"Sin pranks",
			"☠",
			"#FFFFFF",
			"Juego pacíficamente. Quiero tranquilidad. Como mucho, ponme un cofre con objetos, un cartel o atril con textos, o una pequeña combinación de los anteriores. Asegúrate de no molestar."
		));
		config.levels.put(PrankLevels.BASICAS, new LevelEntry(
			"Pranks básicas",
			"☠",
			"#FFFF55",
			"Acepto pranks que sean poco molestas y fáciles de quitar. Usa bloques frágiles, que se puedan quemar o instaminar rápidamente. Asegúrate de no obstruir mi zona de juego habitual. El límite de bloques que puedes emplear está en torno a los 250."
		));
		config.levels.put(PrankLevels.INTERMEDIAS, new LevelEntry(
			"Pranks intermedias",
			"☠",
			"#FFAA00",
			"Acepto pranks de tamaño moderado siempre que sean creativas y no dañinas. Tienes libertad casi total para usar bloques o entidades, simplemente, no sobrepases las 3000 unidades excesivamente, ahórrate la obsidiana, y vigila que la broma no impacte el rendimiento del servidor. Nunca me hagas una prank que no te gustaría recibir."
		));
		config.levels.put(PrankLevels.ELITE, new LevelEntry(
			"Pranks de élite",
			"☠",
			"#FF5555",
			"Acepto Pranks de Élite que hayan sido aprobadas por la administración, así como pranks de niveles inferiores. Recuerda, deben ser bromas inteligentes, creativas, divertidas y contextualizadas; sin límites de tiempo, tamaño o materiales de construcción; libres de toda restricción por amor al arte del prankeo. Sorpréndenos."
		));
		config.levels.put(PrankLevels.EXTREMAS, new LevelEntry(
			"Pranks extremas",
			"☠",
			"#CC33CC",
			"Acepto bromas destructivas, nocivas y hostiles. Al elegir este nivel, renuncio a mi derecho de responsabilizar a la Administración del servidor de los daños provocados por terceros durante una prank. Debes disponer de una compensación inmediata, equiparable en importancia a la broma, por si acaso la considero necesaria. También mantienes la obligación de reparar los daños causados si lo solicito. Cuidado."
		));
		config.medals = new LinkedHashMap<>();
		config.medals.put("serendipia", new MedalEntry(
			"Serendipia",
			"✪",
			"#FFAA00",
			false,
			"Concedido temporal y aleatoriamente a quienes participen en sorteos de eventos comunitarios, Eventos de Élite y similares."
		));
		config.medals.put("configurador", new MedalEntry(
			"Configurador del servidor",
			"{ }",
			"#55FFFF",
			true,
			"Armó y mantiene este servidor de Minecraft: mods, reglas y todo lo que pasa tras bambalinas."
		));
		return config;
	}
}
