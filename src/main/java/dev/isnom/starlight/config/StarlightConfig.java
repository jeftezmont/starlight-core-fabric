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
	public static final String DEFAULT_BRAND = "&6&lStarlight Core (ISNOM) 26.4&r";
	public static final String DEFAULT_PVP_MESSAGE = "El PvP solo está activo entre jugadores con + en su nivel de pranks.";
	private static final String PREVIOUS_PVP_MESSAGE = "El PvP está bloqueado: un jugador con nivel Sin pranks no puede hacer ni recibir daño de otros jugadores.";

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static StarlightConfig instance = defaults();

	public String brand = DEFAULT_BRAND;
	public String pvpBlockedMessage = DEFAULT_PVP_MESSAGE;
	public Integer pvpToggleCooldownSeconds = 60;
	public Integer pvpCombatTagSeconds = 15;
	public Integer levelLockDays = 7;
	public Integer maxVisibleMedals = 3;
	public Integer profileNotesMaxLength = 256;
	public Boolean chatHead = Boolean.TRUE;
	public SkinFetchConfig skinFetch = SkinFetchConfig.createDefault();
	public Map<String, LevelEntry> levels = new LinkedHashMap<>();
	public Map<String, MedalEntry> medals = new LinkedHashMap<>();
	public RankSettings ranks;
	public TabSettings tab;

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
		if (loaded.pvpBlockedMessage == null || loaded.pvpBlockedMessage.isBlank() || PREVIOUS_PVP_MESSAGE.equals(loaded.pvpBlockedMessage)) {
			loaded.pvpBlockedMessage = DEFAULT_PVP_MESSAGE;
			rewrite = true;
		}
		if (loaded.pvpToggleCooldownSeconds == null) {
			loaded.pvpToggleCooldownSeconds = 60;
			rewrite = true;
		}
		if (loaded.pvpCombatTagSeconds == null) {
			loaded.pvpCombatTagSeconds = 15;
			rewrite = true;
		}
		if (loaded.levelLockDays == null) {
			loaded.levelLockDays = 7;
			rewrite = true;
		}
		if (loaded.maxVisibleMedals == null) {
			loaded.maxVisibleMedals = 3;
			rewrite = true;
		}
		if (loaded.profileNotesMaxLength == null) {
			loaded.profileNotesMaxLength = 256;
			rewrite = true;
		}
		if (loaded.levels == null) {
			loaded.levels = new LinkedHashMap<>();
		}
		if (loaded.medals == null) {
			loaded.medals = new LinkedHashMap<>();
		}
		if (loaded.ranks == null) {
			loaded.ranks = RankSettings.createDefault();
			rewrite = true;
		} else if (normalizeRanks(loaded.ranks)) {
			rewrite = true;
		}
		if (loaded.tab == null) {
			loaded.tab = new TabSettings();
			rewrite = true;
		} else if (normalizeTab(loaded.tab)) {
			rewrite = true;
		}
		if (loaded.skinFetch == null) {
			loaded.skinFetch = SkinFetchConfig.createDefault();
			rewrite = true;
		} else if (loaded.skinFetch.providers == null || loaded.skinFetch.providers.isEmpty()) {
			loaded.skinFetch.providers = SkinFetchConfig.defaultProviders();
			rewrite = true;
		}
		if (loaded.skinFetch.timeoutMillis <= 0) {
			loaded.skinFetch.timeoutMillis = 2500;
			rewrite = true;
		}
		if (loaded.skinFetch.ttlHours <= 0) {
			loaded.skinFetch.ttlHours = 24;
			rewrite = true;
		}
		instance = loaded;
		if (rewrite) {
			save(loaded);
		}
	}

	public String brand() {
		String raw = brand == null || brand.isBlank() ? DEFAULT_BRAND : brand;
		return legacyCodes(raw);
	}

	public boolean chatHead() {
		return chatHead == null || chatHead;
	}

	public SkinFetchConfig skinFetch() {
		if (skinFetch == null) {
			skinFetch = SkinFetchConfig.createDefault();
		}
		if (skinFetch.providers == null) {
			skinFetch.providers = SkinFetchConfig.defaultProviders();
		}
		return skinFetch;
	}

	public static String legacyCodes(String raw) {
		if (raw == null || raw.isEmpty()) {
			return "";
		}
		StringBuilder out = new StringBuilder(raw.length());
		for (int i = 0; i < raw.length(); i++) {
			char current = raw.charAt(i);
			if ((current == '&' || current == '§') && i + 1 < raw.length() && isLegacyCode(raw.charAt(i + 1))) {
				out.append('§').append(Character.toLowerCase(raw.charAt(i + 1)));
				i++;
				continue;
			}
			out.append(current);
		}
		return out.toString();
	}

	private static boolean isLegacyCode(char code) {
		return (code >= '0' && code <= '9')
			|| (code >= 'a' && code <= 'f')
			|| (code >= 'k' && code <= 'o')
			|| code == 'r'
			|| (code >= 'A' && code <= 'F')
			|| (code >= 'K' && code <= 'O')
			|| code == 'R';
	}

	public String pvpBlockedMessage() {
		return pvpBlockedMessage == null || pvpBlockedMessage.isBlank() ? DEFAULT_PVP_MESSAGE : pvpBlockedMessage;
	}

	public int pvpToggleCooldownSeconds() {
		return pvpToggleCooldownSeconds == null ? 60 : Math.max(0, pvpToggleCooldownSeconds);
	}

	public int pvpCombatTagSeconds() {
		return pvpCombatTagSeconds == null ? 15 : Math.max(0, pvpCombatTagSeconds);
	}

	public int levelLockDays() {
		return levelLockDays == null ? 7 : Math.max(0, levelLockDays);
	}

	public int maxVisibleMedals() {
		return maxVisibleMedals == null || maxVisibleMedals < 1 ? 3 : maxVisibleMedals;
	}

	public int profileNotesMaxLength() {
		return profileNotesMaxLength == null || profileNotesMaxLength < 1 ? 256 : profileNotesMaxLength;
	}

	public LevelEntry level(String id) {
		return levels.get(id);
	}

	public MedalEntry medal(String id) {
		return medals.get(id);
	}

	public RankSettings ranks() {
		if (ranks == null) {
			ranks = RankSettings.createDefault();
		}
		return ranks;
	}

	public TabSettings tab() {
		if (tab == null) {
			tab = new TabSettings();
		}
		return tab;
	}

	public RankEntry rank(String id) {
		RankSettings settings = ranks();
		if (settings.entries == null || id == null) {
			return null;
		}
		return settings.entries.get(id);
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
		if (loaded.ranks == null) {
			loaded.ranks = RankSettings.createDefault();
			changed = true;
		} else if (normalizeRanks(loaded.ranks)) {
			changed = true;
		}
		return changed;
	}

	private static boolean normalizeTab(TabSettings tab) {
		boolean changed = false;
		if (tab.showHealth == null) {
			tab.showHealth = Boolean.TRUE;
			changed = true;
		}
		if (tab.forceHealth == null) {
			tab.forceHealth = Boolean.FALSE;
			changed = true;
		}
		return changed;
	}

	private static boolean normalizeRanks(RankSettings ranks) {
		boolean changed = false;
		RankSettings base = RankSettings.createDefault();
		if (ranks.useTeams == null) {
			ranks.useTeams = Boolean.TRUE;
			changed = true;
		}
		if (ranks.teamColor == null) {
			ranks.teamColor = "";
			changed = true;
		}
		if (ranks.opLevel == null) {
			ranks.opLevel = 2;
			changed = true;
		}
		if (ranks.defaultRank == null || ranks.defaultRank.isBlank()) {
			ranks.defaultRank = base.defaultRank;
			changed = true;
		}
		if (ranks.opRank == null || ranks.opRank.isBlank()) {
			ranks.opRank = base.opRank;
			changed = true;
		}
		if (ranks.entries == null) {
			ranks.entries = new LinkedHashMap<>();
			changed = true;
		}
		for (Map.Entry<String, RankEntry> entry : base.entries.entrySet()) {
			if (!ranks.entries.containsKey(entry.getKey())) {
				ranks.entries.put(entry.getKey(), entry.getValue());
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
		config.medals.put("filantropia", new MedalEntry(
			"Filantropía",
			"\u2764",
			"#AA0000",
			false,
			"Otorgado a quienes hayan donado su tiempo para cumplir un encargo."
		));
		config.medals.put("leyenda", new MedalEntry(
			"Leyenda",
			"\u2605",
			"#FFAA00",
			true,
			"Jugador legendario de Starlight y Redstorm. Su historia ya forma parte del mapa."
		));
		config.medals.put("dragon", new MedalEntry(
			"Dragón",
			"🔶",
			"#D4A5F5",
			false,
			"Participó en la batalla contra el dragón. Estuvo allí cuando cayó."
		));
		config.ranks = RankSettings.createDefault();
		config.tab = new TabSettings();
		return config;
	}
}
