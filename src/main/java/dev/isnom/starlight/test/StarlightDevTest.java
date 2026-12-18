package dev.isnom.starlight.test;

import com.google.common.collect.ArrayListMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import dev.isnom.starlight.StarlightCore;
import dev.isnom.starlight.auth.EasyAuthGate;
import dev.isnom.starlight.identity.PlayerIdentity;
import dev.isnom.starlight.skin.SkinService;
import dev.isnom.starlight.skin.SkinTextures;
import dev.isnom.starlight.command.CommandSuggestions;
import dev.isnom.starlight.command.DurationParser;
import dev.isnom.starlight.command.MedalCommands;
import dev.isnom.starlight.config.StarlightConfig;
import dev.isnom.starlight.data.MedalGrant;
import dev.isnom.starlight.data.SavedSpot;
import dev.isnom.starlight.data.StarlightSavedData;
import dev.isnom.starlight.data.StoredPlayer;
import dev.isnom.starlight.display.DisplayTeams;
import dev.isnom.starlight.pvp.PvpGuard;
import dev.isnom.starlight.pvp.PvpToggle;
import dev.isnom.starlight.prank.PrankLevels;
import dev.isnom.starlight.profile.MedalDisplay;
import dev.isnom.starlight.profile.ProfileScreens;
import dev.isnom.starlight.profile.ProfileService;
import dev.isnom.starlight.profile.ProfileText;
import dev.isnom.starlight.text.BadgeRenderer;
import dev.isnom.starlight.text.ChatDecoration;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.Commands;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.ObjectContents;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.network.chat.contents.objects.PlayerSprite;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.scores.PlayerTeam;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;

public final class StarlightDevTest {
	public static final UUID PLAYER_ID = UUID.fromString("11111111-2222-3333-4444-555555555555");
	public static final String PLAYER_NAME = "TestPlayer";

	private StarlightDevTest() {
	}

	public static void onServerStarted(MinecraftServer server) {
		if (!enabled()) {
			return;
		}
		try {
			run(server);
			write(server, "PASS\n");
			StarlightCore.LOGGER.info("STARLIGHT_TEST PASS");
			server.halt(false);
		} catch (Throwable error) {
			StarlightCore.LOGGER.error("STARLIGHT_TEST FAIL", error);
			try {
				write(server, "FAIL\n" + error + "\n");
			} catch (IOException ignored) {
				StarlightCore.LOGGER.error("No se pudo escribir el resultado de la prueba", ignored);
			}
			Runtime.getRuntime().halt(1);
		}
	}

	private static boolean enabled() {
		return "1".equals(System.getenv("STARLIGHT_TEST")) || Boolean.getBoolean("starlight.test");
	}

	private static void run(MinecraftServer server) throws Exception {
		check("§6§lStarlight Core (ISNOM) 26.4§r".equals(server.getServerModName()), "marca F3/getServerModName=" + server.getServerModName());
		check("§6§lHola§r".equals(StarlightConfig.legacyCodes("&6&lHola&r")), "los códigos & se traducen a §");
		Path config = FabricLoader.getInstance().getConfigDir().resolve("starlight_core.json");
		String json = Files.readString(config);
		check(json.contains("&6&lStarlight Core (ISNOM) 26.4&r"), "la config guarda la marca con códigos &");
		check(json.contains("\"chatHead\": true"), "chatHead activo");
		check(json.contains("sessionserver.mojang.com"), "proveedor de Mojang");
		check(json.contains("api.minetools.eu"), "proveedor MineTools");
		check(json.contains("api.ashcon.app"), "proveedor Ashcon");
		check(EasyAuthGate.allowsBadges(null), "sin EasyAuth las insignias se muestran");
		check(json.contains("\"filantropia\""), "la config incluye filantropia");
		check(json.contains("Filantropía"), "nombre Filantropía");
		check(json.contains("❤") || json.contains("\\u2764"), "icono corazón");
		check(json.contains("#AA0000"), "color de filantropia");
		check(json.contains("\"leyenda\""), "la config incluye leyenda");
		check(StarlightConfig.get().medal("leyenda").bold, "leyenda va en negrita");
		check("\u2605".equals(StarlightConfig.get().medal("leyenda").icon), "icono estrella de leyenda");
		check("#FFAA00".equals(StarlightConfig.get().medal("leyenda").color), "leyenda es dorada");
		check(StarlightConfig.get().medal("leyenda").description.contains("Su historia ya forma parte del mapa"), "hover de leyenda");
		check(json.contains("\"dragon\""), "la config incluye dragon");
		check(json.contains("Dragón"), "nombre Dragón");
		check("🔶".equals(StarlightConfig.get().medal("dragon").icon), "icono rombo de dragón");
		check("#D4A5F5".equals(StarlightConfig.get().medal("dragon").color), "dragón es lila");
		check(!StarlightConfig.get().medal("dragon").bold, "dragón no va en negrita");
		check(StarlightConfig.get().medal("dragon").description.contains("Participó en la batalla contra el dragón"), "hover de dragón");
		com.google.gson.JsonObject storedConfig = com.google.gson.JsonParser.parseString(Files.readString(config)).getAsJsonObject();
		storedConfig.getAsJsonObject("medals").remove("dragon");
		Files.writeString(config, new com.google.gson.GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(storedConfig) + "\n");
		StarlightConfig.load();
		check("🔶".equals(StarlightConfig.get().medal("dragon").icon), "una config vieja recupera el rombo");
		check("#D4A5F5".equals(StarlightConfig.get().medal("dragon").color), "el relleno conserva el lila");
		check(!StarlightConfig.get().medal("filantropia").bold, "filantropia no va en negrita");
		check(StarlightConfig.get().medal("filantropia").description.contains("donado su tiempo"), "hover de filantropia");
		check(json.contains("\"useTeams\": true"), "los equipos reales están activos");
		check(json.contains("\"showHealth\": true"), "la vida en el tab está activa");
		check(json.contains("[Miembro]") && json.contains("[MOD]") && json.contains("[Invitado+]"), "rangos por defecto");
		check(json.contains("\"maxVisibleMedals\": 3"), "máximo de medallas visibles");
		check(json.contains("\"profileNotesMaxLength\": 256"), "límite de notas");
		check(StarlightConfig.get().maxVisibleMedals() == 3, "maxVisibleMedals en memoria");
		check(json.contains("\"levelLockDays\": 7"), "bloqueo de nivel de 7 días");
		check(json.contains("\"pvpToggleCooldownSeconds\": 60"), "cooldown de pvp");
		check(json.contains("\"configurador\""), "la config incluye configurador");
		check(json.contains("{ }"), "el icono del configurador es { }");
		check(json.contains("\"bold\": true"), "el configurador tiene bold");
		check(json.contains("Configurador del servidor"), "nombre de la medalla");
		check(json.contains("#55FFFF"), "color aqua");
		check(StarlightConfig.get().medal("configurador").bold, "flag bold en memoria");
		check(!StarlightConfig.get().medal("serendipia").bold, "serendipia no va en negrita");

		OptionalLong week = DurationParser.parseMillis("7d");
		check(week.isPresent() && week.getAsLong() == 7L * 86_400_000L, "7d");
		check(DurationParser.parseMillis("12h").orElse(0L) == 12L * 3_600_000L, "12h");
		check(DurationParser.parseMillis("1d2h30m5s").isPresent(), "combinación");
		check(DurationParser.parseMillis("7").isEmpty(), "duración inválida");
		check(PvpGuard.blocksPvp(false, false, false), "sin + no hay PvP");
		check(PvpGuard.blocksPvp(true, false, false), "hace falta + en los dos");
		check(!PvpGuard.blocksPvp(true, true, false), "los dos con + pueden pelear");
		check(!PvpGuard.blocksPvp(false, false, true), "el daño propio no se bloquea");

		server.services().nameToIdCache().add(new NameAndId(PLAYER_ID, PLAYER_NAME));
		runCommand(server, "prank list");
		runCommand(server, "medalla lista");
		runCommand(server, "prank");
		runCommand(server, "prank set TestPlayer elite");
		StarlightSavedData data = StarlightSavedData.get(server);
		check(PrankLevels.ELITE.equals(data.level(PLAYER_ID)), "nivel elite");
		runCommand(server, "prank set TestPlayer noexiste");
		check(PrankLevels.ELITE.equals(data.level(PLAYER_ID)), "un nivel inválido no pisa el anterior");
		runCommand(server, "prank get TestPlayer");
		runCommand(server, "medalla dar TestPlayer configurador");
		MedalGrant configurador = data.players().get(PLAYER_ID).medal("configurador").orElseThrow();
		check(configurador.permanent(), "configurador permanente");
		runCommand(server, "medalla dar TestPlayer serendipia 7d");
		MedalGrant serendipia = data.players().get(PLAYER_ID).medal("serendipia").orElseThrow();
		long left = serendipia.expiresAt().orElseThrow() - System.currentTimeMillis();
		check(Math.abs(left - 7L * 86_400_000L) < 120_000L, "serendipia caduca en 7 días");
		runCommand(server, "medalla lista TestPlayer");
		runCommand(server, "medalla quitar TestPlayer serendipia");
		check(data.players().get(PLAYER_ID).medal("serendipia").isEmpty(), "serendipia retirada");
		check(data.players().get(PLAYER_ID).medal("configurador").isPresent(), "configurador se mantiene");

		MutableComponent badges = BadgeRenderer.badges(PrankLevels.EXTREMAS, true, java.util.List.of(new MedalGrant("configurador", Optional.empty()), new MedalGrant("serendipia", Optional.of(System.currentTimeMillis() + 1000))));
		check(badges.getString().contains("☠+") && !badges.getString().contains("☠ +"), "el + va pegado a la calavera");
		HoverEvent plusHover = find(badges, "☠+").getStyle().getHoverEvent();
		check(plusHover instanceof HoverEvent.ShowText && ((HoverEvent.ShowText) plusHover).value().getString().contains("+ PvP activado"), "el hover del nivel explica el +");
		Component configuradorIcon = find(badges, "{ }");
		check(configuradorIcon != null && configuradorIcon.getStyle().isBold(), "icono configurador en negrita");
		check(configuradorIcon.getStyle().getColor() != null && configuradorIcon.getStyle().getColor().getValue() == 0x55FFFF, "color del icono");
		HoverEvent hover = configuradorIcon.getStyle().getHoverEvent();
		check(hover instanceof HoverEvent.ShowText, "hover del configurador");
		String hoverText = ((HoverEvent.ShowText) hover).value().getString();
		check(hoverText.contains("Configurador del servidor"), "hover con el nombre");
		check(hoverText.contains("tras bambalinas"), "hover con la descripción");
		Component serendipiaIcon = find(badges, "✪");
		check(serendipiaIcon != null && !serendipiaIcon.getStyle().isBold(), "serendipia sin negrita");
		Component suffix = DisplayTeams.composeSuffix(badges, Component.literal(" ★"));
		String suffixText = suffix.getString();
		check(suffixText.startsWith(" ☠"), "hay un espacio antes del icono");
		int skull = suffixText.indexOf('☠');
		int medal = suffixText.indexOf("{ }");
		int star = suffixText.lastIndexOf('★');
		check(skull > 0 && skull < medal && medal < star, "orden: espacio, nivel, medallas, sufijo vanilla (" + suffixText + ")");
		check(!suffixText.contains("[Rojo]"), "el rango no va en el sufijo");

		StarlightConfig.get().skinFetch().providers.clear();
		UUID offlineId = UUIDUtil.createOfflinePlayerUUID("CrackedGuy");
		check(!PlayerIdentity.isPremiumUuid(offlineId, "CrackedGuy"), "UUID offline");
		UUID premiumId = UUID.fromString("069a79f4-44e9-4726-a5be-fca90e38aaf5");
		check(PlayerIdentity.isPremiumUuid(premiumId, "NotchLocal"), "UUID premium no se recalcula");
		check(!premiumId.equals(UUIDUtil.createOfflinePlayerUUID("NotchLocal")), "el UUID premium no es el offline del nombre");
		data.setLevel(premiumId, "NotchLocal", PrankLevels.BASICAS);
		runCommand(server, "prank get NotchLocal");
		check(PrankLevels.BASICAS.equals(data.level(premiumId)), "el nombre resuelve al UUID guardado");
		check(data.players().get(UUIDUtil.createOfflinePlayerUUID("NotchLocal")) == null, "no se crea un UUID offline a partir del nombre");
		check(SkinTextures.parse("{\"properties\":[{\"name\":\"textures\",\"value\":\"abc\",\"signature\":\"sig\"}]}").orElseThrow().value().equals("abc"), "json de Mojang");
		check(SkinTextures.parse("{\"raw\":{\"properties\":[{\"name\":\"textures\",\"value\":\"mine\",\"signature\":\"s\"}]}}").orElseThrow().value().equals("mine"), "json de MineTools");
		check(SkinTextures.parse("{\"textures\":{\"raw\":[{\"name\":\"textures\",\"value\":\"ash\",\"signature\":\"s\"}]}}").orElseThrow().value().equals("ash"), "json de Ashcon");
		var properties = ArrayListMultimap.<String, Property>create();
		properties.put("textures", new Property("textures", "tailor-value", "tailor-sig"));
		GameProfile tailored = new GameProfile(offlineId, "CrackedGuy", new PropertyMap(properties));
		ResolvableProfile tailoredProfile = SkinService.profileFor(tailored);
		check(tailoredProfile instanceof ResolvableProfile.Static, "la cabeza con texturas no se resuelve por nombre");
		check(tailoredProfile.partialProfile().properties().get("textures").iterator().next().value().equals("tailor-value"), "FabricTailor tiene prioridad");
		ResolvableProfile fallback = SkinService.profileFor(new GameProfile(offlineId, "CrackedGuy"));
		check(fallback.partialProfile().properties().get("textures").isEmpty(), "sin texturas, skin por defecto");
		check(fallback.partialProfile().name().isEmpty(), "la skin por defecto no lleva el nombre");
		Component decorated = ChatDecoration.decorateName(new GameProfile(PLAYER_ID, PLAYER_NAME), Component.literal("Nombre"));
		check(!decorated.getSiblings().isEmpty() && decorated.getSiblings().getFirst().getContents() instanceof ObjectContents contents
			&& contents.contents() instanceof PlayerSprite, "la cabeza es un componente object");
		check(decorated.getString().contains("Nombre"), "el nombre firmado no se sustituye");

		data.grantMedal(PLAYER_ID, PLAYER_NAME, "serendipia", Optional.of(System.currentTimeMillis() - 5_000L));
		check(data.purgeExpired(System.currentTimeMillis()).contains(PLAYER_ID), "la medalla caducada se elimina");
		check(data.players().get(PLAYER_ID).medal("serendipia").isEmpty(), "serendipia caducada");
		check(data.players().get(PLAYER_ID).medal("configurador").isPresent(), "la permanente no caduca");

		data.setDirty();
		server.getDataStorage().saveAndJoin();
		Path dataDir = server.getWorldPath(LevelResource.DATA);
		boolean saved = Files.walk(dataDir).anyMatch(path -> path.getFileName().toString().contains("starlight_core"));
		check(saved, "datos guardados en el mundo: " + dataDir);
		StoredPlayer stored = data.players().get(PLAYER_ID);
		check(stored != null && PrankLevels.ELITE.equals(stored.level), "el nivel sigue en el estado persistente");

		runCommand(server, "medalla dar TestPlayer filantropia");
		check(data.players().get(PLAYER_ID).medal("filantropia").orElseThrow().permanent(), "filantropia permanente");
		String medalInput = "medalla dar TestPlayer ";
		var medalCustom = (net.minecraft.commands.suggestions.ServerOnlyCustomSuggestion) net.minecraft.commands.suggestions.CustomSuggestion.unwrapOrThrow(CommandSuggestions.medals());
		var medalSuggestions = medalCustom.generate(server, null, new com.mojang.brigadier.suggestion.SuggestionsBuilder(medalInput, medalInput.length())).join();
		check(medalSuggestions.getList().stream().anyMatch(suggestion -> "dragon".equals(suggestion.getText())), "el tabulador de /medalla sugiere dragon");
		var medalIdCustom = (net.minecraft.commands.suggestions.ServerOnlyCustomSuggestion) net.minecraft.commands.suggestions.CustomSuggestion.unwrapOrThrow(CommandSuggestions.medalIds());
		var removeSuggestions = medalIdCustom.generate(server, null, new com.mojang.brigadier.suggestion.SuggestionsBuilder("", 0)).join();
		check(removeSuggestions.getList().stream().anyMatch(suggestion -> "dragon".equals(suggestion.getText())), "el tabulador de /medalla quitar sugiere dragon");
		runCommand(server, "medalla dar TestPlayer dragon");
		check(data.players().get(PLAYER_ID).medal("dragon").orElseThrow().permanent(), "dragón permanente");
		Tag dragonSaved = StoredPlayer.CODEC.encodeStart(NbtOps.INSTANCE, data.players().get(PLAYER_ID)).getOrThrow(IllegalStateException::new);
		StoredPlayer dragonLoaded = StoredPlayer.CODEC.parse(NbtOps.INSTANCE, dragonSaved).getOrThrow(IllegalStateException::new);
		check(dragonLoaded.medal("dragon").orElseThrow().permanent(), "dragón sobrevive al codec");
		MutableComponent dragonBadges = BadgeRenderer.badges(PrankLevels.ELITE, false, java.util.List.of(new MedalGrant("dragon", Optional.empty())));
		Component dragonIcon = find(dragonBadges, "🔶");
		check(dragonIcon != null && !dragonIcon.getStyle().isBold(), "el rombo no va en negrita");
		check(dragonIcon.getStyle().getColor() != null && dragonIcon.getStyle().getColor().getValue() == 0xD4A5F5, "el rombo se tiñe de lila");
		HoverEvent dragonHover = dragonIcon.getStyle().getHoverEvent();
		check(dragonHover instanceof HoverEvent.ShowText && ((HoverEvent.ShowText) dragonHover).value().getString().contains("Participó en la batalla contra el dragón"), "hover del rombo");
		check(DisplayTeams.composeSuffix(dragonBadges, Component.empty()).getString().contains("🔶"), "el nametag incluye el rombo");
		runCommand(server, "medalla quitar TestPlayer dragon");
		check(data.players().get(PLAYER_ID).medal("dragon").isEmpty(), "dragón retirado");
		runCommand(server, "medalla dar TestPlayer dragon");
		check(data.players().get(PLAYER_ID).medal("dragon").isPresent(), "dragón se puede volver a dar");
		runCommand(server, "prank pvp TestPlayer on");
		check(data.pvpPlus(PLAYER_ID), "el operador activa +");
		runCommand(server, "prank set TestPlayer sin_pranks");
		check(!data.pvpPlus(PLAYER_ID), "sin pranks quita el +");
		check(PvpToggle.trySet(server, PLAYER_ID, PLAYER_NAME, true, true) == PvpToggle.Result.NEEDS_LEVEL, "sin pranks no puede llevar +");
		runCommand(server, "prank set TestPlayer elite");
		check(PvpToggle.trySet(server, PLAYER_ID, PLAYER_NAME, true, false) == PvpToggle.Result.OK, "autocambio de +");
		check(PvpToggle.trySet(server, PLAYER_ID, PLAYER_NAME, false, false) == PvpToggle.Result.COOLDOWN, "cooldown de autocambio");
		check(PvpToggle.trySet(server, PLAYER_ID, PLAYER_NAME, false, true) == PvpToggle.Result.OK, "el operador ignora el cooldown");
		PvpGuard.tagCombat(PLAYER_ID);
		data.setPvpPlus(PLAYER_ID, PLAYER_NAME, true);
		check(PvpToggle.trySet(server, PLAYER_ID, PLAYER_NAME, false, false) == PvpToggle.Result.COMBAT || PvpToggle.trySet(server, PLAYER_ID, PLAYER_NAME, false, false) == PvpToggle.Result.COOLDOWN, "el combate o el cooldown impiden quitar +");
		check(PvpToggle.trySet(server, PLAYER_ID, PLAYER_NAME, false, true) == PvpToggle.Result.OK, "el operador ignora el combate");

		long now = System.currentTimeMillis();
		data.clearLevelLock(PLAYER_ID);
		check(data.selfSetLevel(PLAYER_ID, PLAYER_NAME, PrankLevels.BASICAS, now) == StarlightSavedData.SelfLevelResult.OK, "el primer autocambio de nivel es libre");
		check(data.pvpPlus(PLAYER_ID) || !PrankLevels.SIN_PRANKS.equals(data.level(PLAYER_ID)), "sigue en un nivel con pranks");
		check(data.selfSetLevel(PLAYER_ID, PLAYER_NAME, PrankLevels.ELITE, now) == StarlightSavedData.SelfLevelResult.LOCKED, "el autocambio queda bloqueado");
		long stamp = data.levelChangedAt(PLAYER_ID);
		runCommand(server, "prank set TestPlayer intermedias");
		check(data.levelChangedAt(PLAYER_ID) == stamp, "el set de operador no reinicia el bloqueo");
		runCommand(server, "prank unlock TestPlayer");
		check(data.levelChangedAt(PLAYER_ID) == 0L, "unlock quita el bloqueo");
		check(data.selfSetLevel(PLAYER_ID, PLAYER_NAME, PrankLevels.SIN_PRANKS, now) == StarlightSavedData.SelfLevelResult.OK, "puede volver a sin pranks");
		check(!data.pvpPlus(PLAYER_ID), "volver a sin pranks quita el +");
		runCommand(server, "prank set TestPlayer elite reiniciar");
		check(data.levelChangedAt(PLAYER_ID) > 0L, "reiniciar empieza el bloqueo");
		check(data.levelLockRemainingMillis(PLAYER_ID, System.currentTimeMillis()) > 6L * 86_400_000L, "quedan casi 7 días");

		check("Hola\nlinea".equals(ProfileText.sanitizeNotes("Hola§\u0007\nlinea", 256)), "las notas se limpian");
		check(ProfileText.sanitizeNotes("a".repeat(300), 256).length() == 256, "las notas se recortan");
		check(ProfileText.birthday("3/11").orElse("").equals("03/11"), "cumpleaños normalizado");
		check(ProfileText.birthday("").orElse("x").isEmpty(), "cumpleaños vacío");
		check(ProfileText.birthday("32/01").isEmpty(), "cumpleaños inválido");
		check(ProfileText.birthday("1/13").isEmpty(), "mes inválido");

		UUID profileId = UUID.fromString("33333333-4444-5555-6666-777777777777");
		String profileName = "PerfilTest";
		data.rememberName(profileId, profileName);
		server.services().nameToIdCache().add(new NameAndId(profileId, profileName));
		StoredPlayer profile = data.getOrCreate(profileId);
		profile.medals.clear();
		profile.visibleMedals.clear();
		profile.medalVisibilitySet = false;
		profile.hideAllMedals = false;
		profile.pvpPlus = false;
		data.setDirty();

		CompoundTag form = new CompoundTag();
		form.putString("notas", "Hola§\u0007\nlinea");
		form.putString("cumple", "3/11");
		form.putString("compartir", "no");
		check(ProfileService.applyTag(server, profileId, profileName, form), "el formulario guarda un cumpleaños válido");
		profile = data.players().get(profileId);
		check("Hola\nlinea".equals(profile.notes), "notas guardadas");
		check("03/11".equals(profile.birthday), "cumpleaños guardado");
		check(!profile.shareLocation, "la ubicación deja de compartirse");
		CompoundTag badDay = new CompoundTag();
		badDay.putString("notas", "Sigue");
		badDay.putString("cumple", "32/01");
		check(!ProfileService.applyTag(server, profileId, profileName, badDay), "un cumpleaños inválido se rechaza");
		profile = data.players().get(profileId);
		check("03/11".equals(profile.birthday), "el cumpleaños anterior se conserva");
		check("Sigue".equals(profile.notes), "las notas sí se actualizan");
		data.setBase(profileId, profileName, new SavedSpot("minecraft:overworld", 4, 64, 8));
		data.setPortal(profileId, profileName, new SavedSpot("minecraft:the_nether", 1, 2, 3));
		check("4, 64, 8 (overworld)".equals(profile.base.format()), "la base se lee sin el prefijo minecraft");
		String hidden = text(ProfileService.viewLines(server, profileId, profileName, false));
		check(!hidden.contains("Base:") && !hidden.contains("Portal:"), "sin compartir, base y portal no se ven");
		check(hidden.contains("Cumpleaños: 03/11") && hidden.contains("Notas: Sigue"), "el perfil de chat muestra notas y cumpleaños");
		String opened = text(ProfileService.viewLines(server, profileId, profileName, true));
		check(opened.contains("Base: 4, 64, 8 (overworld)") && opened.contains("Portal: 1, 2, 3 (the_nether)"), "un operador ve base y portal");
		data.setExplicitRank(profileId, profileName, "admin");
		check(text(ProfileService.viewLines(server, profileId, profileName, false)).contains("[Admin]"), "el perfil muestra el rango");
		Component adminLabel = find(dev.isnom.starlight.rank.Ranks.label(StarlightConfig.get().rank("admin")), "[Admin]");
		check(adminLabel != null && adminLabel.getStyle().isBold(), "el rango admin va en negrita");
		check(adminLabel.getStyle().getColor() != null && adminLabel.getStyle().getColor().getValue() == 0xAA0000, "el rango admin es rojo oscuro");
		data.setExplicitRank(profileId, profileName, null);

		long medalNow = System.currentTimeMillis();
		data.grantMedal(profileId, profileName, "serendipia", Optional.empty());
		data.grantMedal(profileId, profileName, "filantropia", Optional.empty());
		check(MedalDisplay.visible(profile, medalNow).size() == 2, "las dos primeras medallas se ven solas");
		data.grantMedal(profileId, profileName, "leyenda", Optional.empty());
		check(MedalDisplay.visible(profile, medalNow).stream().map(MedalGrant::id).toList().equals(java.util.List.of("serendipia", "filantropia", "leyenda")), "la tercera entra sola");
		data.grantMedal(profileId, profileName, "configurador", Optional.empty());
		check(MedalDisplay.visible(profile, medalNow).size() == 3, "la cuarta no cabe");
		check(MedalDisplay.visible(profile, medalNow).stream().noneMatch(grant -> grant.id().equals("configurador")), "configurador queda oculto");
		check(MedalDisplay.show(profile, "configurador", null, medalNow) != null, "mostrar la cuarta avisa del máximo");
		check(MedalDisplay.hide(profile, "serendipia", medalNow) == null, "se oculta una");
		check(MedalDisplay.visible(profile, medalNow).stream().noneMatch(grant -> grant.id().equals("serendipia")), "serendipia ya no se dibuja");
		data.grantMedal(profileId, profileName, "extra", Optional.empty());
		check(MedalDisplay.visible(profile, medalNow).stream().anyMatch(grant -> grant.id().equals("extra")), "una medalla nueva ocupa el hueco");
		check(MedalDisplay.order(profile, java.util.List.of("leyenda", "leyenda"), medalNow) != null, "no se repite una medalla");
		check(MedalDisplay.order(profile, java.util.List.of("leyenda", "filantropia", "extra"), medalNow) == null, "el orden lo elige el jugador");
		check(MedalDisplay.visible(profile, medalNow).stream().map(MedalGrant::id).toList().equals(java.util.List.of("leyenda", "filantropia", "extra")), "el orden visible es el elegido");
		MutableComponent shown = BadgeRenderer.badges(profile, medalNow);
		check(shown.getString().contains("\u2605") && shown.getString().contains("\u2764"), "leyenda y filantropia siguen en la fila");
		check(!shown.getString().contains("{ }"), "una medalla oculta no entra en la fila");
		Component leyendaIcon = find(shown, "\u2605");
		check(leyendaIcon != null && leyendaIcon.getStyle().isBold(), "la estrella de leyenda se pinta en negrita");
		HoverEvent leyendaHover = leyendaIcon.getStyle().getHoverEvent();
		check(leyendaHover instanceof HoverEvent.ShowText && ((HoverEvent.ShowText) leyendaHover).value().getString().contains("Su historia ya forma parte del mapa"), "hover de la estrella");
		String badgeSuffix = DisplayTeams.composeSuffix(shown, Component.empty()).getString();
		check(badgeSuffix.startsWith(" ") && badgeSuffix.indexOf('\u2605') < badgeSuffix.indexOf('\u2764'), "chat y nametag usan el orden visible");
		MedalDisplay.hideAll(profile);
		check(MedalDisplay.visible(profile, medalNow).isEmpty(), "ocultar todas vacía la fila");
		check(profile.medals.size() >= 4, "ocultar todas no quita la propiedad");
		check(MedalDisplay.show(profile, "leyenda", 1, medalNow) == null, "se puede volver a mostrar una");
		check(java.util.List.of("leyenda").equals(MedalDisplay.visible(profile, medalNow).stream().map(MedalGrant::id).toList()), "queda solo en la posición 1");
		MedalDisplay.hideAll(profile);
		data.grantMedal(profileId, profileName, "otra", Optional.empty());
		check(MedalDisplay.visible(profile, medalNow).isEmpty(), "con ocultar todas no entra sola");
		MedalDisplay.showAll(profile, medalNow);
		check(MedalDisplay.visible(profile, medalNow).size() == 3, "mostrar todas rellena hasta 3");
		check(MedalDisplay.visible(profile, medalNow).getFirst().id().equals("serendipia"), "mostrar todas sigue el orden de concesión");
		String opMedals = text(ProfileService.viewLines(server, profileId, profileName, true));
		check(opMedals.contains("(oculta)"), "un operador ve las medallas ocultas");
		String publicMedals = text(ProfileService.viewLines(server, profileId, profileName, false));
		check(!publicMedals.contains("(oculta)"), "el resto solo ve las visibles");
		check(MedalCommands.describe(profile, medalNow).getFirst().getString().contains("Visibles: 3/3"), "el listado marca el cupo");

		data.clearLevelLock(profileId);
		String currentLevel = data.level(profileId);
		String firstLevel = PrankLevels.BASICAS.equals(currentLevel) ? PrankLevels.ELITE : PrankLevels.BASICAS;
		check(data.selfSetLevel(profileId, profileName, firstLevel, System.currentTimeMillis()) == StarlightSavedData.SelfLevelResult.OK, "el perfil puede cambiar de nivel la primera vez");
		String secondLevel = PrankLevels.BASICAS.equals(data.level(profileId)) ? PrankLevels.ELITE : PrankLevels.BASICAS;
		check(data.selfSetLevel(profileId, profileName, secondLevel, System.currentTimeMillis()) == StarlightSavedData.SelfLevelResult.LOCKED, "el segundo cambio del perfil queda bloqueado");
		String levelDialog = encode(server, ProfileScreens.levelPicker(server, profileId));
		check(levelDialog.contains("Podr") && levelDialog.contains("cambiar tu nivel"), "el selector muestra el bloqueo");
		String editor = encode(server, ProfileScreens.editor(server, profileId));
		check(editor.contains("Editando tu perfil"), "título del editor");
		check(editor.contains("notas") && editor.contains("cumple") && editor.contains("compartir"), "el diálogo manda notas, cumpleaños y ubicación");
		check(editor.contains("starlight_core:perfil"), "Hecho usa el click personalizado");
		int pauseAt = editor.indexOf("pause");
		String pauseBits = pauseAt < 0 ? editor : editor.substring(pauseAt, Math.min(editor.length(), pauseAt + 12));
		check(pauseBits.startsWith("pause:0"), "el diálogo no pausa el servidor (" + pauseBits + ")");
		String viewer = encode(server, ProfileScreens.view(profileName, ProfileService.viewLines(server, profileId, profileName, true)));
		check(viewer.contains("Perfil de PerfilTest"), "título del perfil");
		data.grantMedal(profileId, profileName, "dragon", Optional.empty());
		String medalsDialog = encode(server, ProfileScreens.medallero(server, profileId));
		check(medalsDialog.contains("Ocultar todas") && medalsDialog.contains("Mostrar todas") && medalsDialog.contains("Listo"), "el medallero cierra con Listo");
		check(medalsDialog.contains("Dragón") && medalsDialog.contains("🔶"), "el medallero lista Dragón");
		check(medalsDialog.contains("batalla contra el dragón"), "el medallero lleva el lore");
		check(medalsDialog.contains("Visibles:") && medalsDialog.contains("Clic en una medalla para mostrarla u ocultarla"), "el medallero muestra el cupo y la pista");
		check(medalsDialog.contains("columns:3"), "el medallero usa tres columnas");
		check(!medalsDialog.contains("\u2192"), "ya no hay un botón por cada posición");
		check("Máximo 3 visibles".equals(MedalDisplay.fullMessage().getString()), "aviso de cupo");
		check(MedalDisplay.fullMessage().getStyle().getColor() != null && MedalDisplay.fullMessage().getStyle().getColor().getValue() == 0xFF5555, "el aviso es rojo");
		StoredPlayer rows = new StoredPlayer();
		rows.medals.add(new MedalGrant("leyenda", Optional.empty()));
		rows.medals.add(new MedalGrant("serendipia", Optional.empty()));
		rows.medals.add(new MedalGrant("filantropia", Optional.empty()));
		rows.visibleMedals.add("filantropia");
		rows.medalVisibilitySet = true;
		check(java.util.List.of("filantropia", "leyenda", "serendipia").equals(MedalDisplay.dialogOrder(rows, System.currentTimeMillis()).stream().map(MedalGrant::id).toList()), "visibles primero y ocultas por nombre");

		Tag encodedPlayer = StoredPlayer.CODEC.encodeStart(NbtOps.INSTANCE, data.players().get(profileId)).getOrThrow(IllegalStateException::new);
		StoredPlayer loaded = StoredPlayer.CODEC.parse(NbtOps.INSTANCE, encodedPlayer).getOrThrow(IllegalStateException::new);
		check("Sigue".equals(loaded.notes) && "03/11".equals(loaded.birthday) && !loaded.shareLocation, "el perfil sobrevive al codec");
		check(loaded.base != null && loaded.base.x() == 4 && loaded.portal != null && loaded.portal.z() == 3, "base y portal sobreviven al codec");
		check(loaded.visibleMedals.size() == 3 && !loaded.hideAllMedals, "la visibilidad sobrevive al codec");

		checkParses(server, "medallas");
		checkParses(server, "medalla dar TestPlayer dragon");
		checkParses(server, "medalla quitar TestPlayer dragon");
		checkParses(server, "medallas mostrar dragon 1");
		checkParses(server, "medallas mostrar leyenda 1");
		checkParses(server, "medallas ocultar leyenda");
		checkParses(server, "medallas orden leyenda filantropia serendipia");
		checkParses(server, "medallas ocultar-todas");
		checkParses(server, "medallas mostrar-todas");
		checkParses(server, "perfil");
		checkParses(server, "perfil ver PerfilTest");
		checkParses(server, "perfil medalla mostrar leyenda 2");
		checkParses(server, "perfil medalla alternar leyenda");
		checkParses(server, "perfil medalla subir leyenda");
		checkParses(server, "perfil medalla bajar leyenda");
		runCommand(server, "perfil ver PerfilTest");
		runCommand(server, "medallas");
		runCommand(server, "perfil");
		check(net.minecraft.commands.CommandPermissionLevels.LEVEL_GAMEMASTERS.check(server.createCommandSourceStack().permissions()), "la consola cuenta como operador");

		check("miembro".equals(dev.isnom.starlight.rank.Ranks.effectiveId(server, profileId, profileName)), "sin asignación el rango es Miembro");
		MutableComponent plate = dev.isnom.starlight.display.NamePlate.line(server, profileId, profileName);
		String plateText = plate.getString();
		check(plateText.indexOf("[Miembro]") >= 0 && plateText.indexOf("[Miembro]") < plateText.indexOf(profileName), "el orden es rango y luego nombre");
		check(plateText.indexOf(profileName) < plateText.indexOf('☠'), "después del nombre va el icono de prank");
		Component miembro = find(plate, "[Miembro]");
		check(miembro != null && miembro.getStyle().isBold() && miembro.getStyle().getColor().getValue() == 0x55FF55, "Miembro es verde y negrita");
		check(StarlightConfig.get().rank("mod").bold() && "#00AA00".equals(StarlightConfig.get().rank("mod").color), "MOD es verde oscuro");
		check("[Invitado+]".equals(StarlightConfig.get().rank("invitado").label), "Invitado+ solo es una etiqueta");

		DisplayTeams.sync(server, profileId, profileName);
		PlayerTeam shownTeam = server.getScoreboard().getPlayersTeam(profileName);
		check(shownTeam != null && shownTeam.getName().startsWith("starlight_"), "el equipo real se llama starlight_");
		check(shownTeam.getPlayerPrefix().getString().startsWith("[Miembro] "), "el prefijo es el rango y un espacio");
		check(shownTeam.getPlayerSuffix().getString().startsWith(" ") && shownTeam.getPlayerSuffix().getString().contains("☠"), "el sufijo es espacio, calavera y medallas");
		check(!shownTeam.getPlayerPrefix().getString().contains("\n") && !shownTeam.getPlayerSuffix().getString().contains("\n"), "el nametag es una sola línea");
		check(shownTeam.isAllowFriendlyFire(), "el equipo de presentación no bloquea el PvP");
		check(shownTeam.getColor().isEmpty(), "el color del equipo queda en el blanco por defecto");
		String shared = shownTeam.getName();
		DisplayTeams.sync(server, profileId, profileName);
		check(shared.equals(server.getScoreboard().getPlayersTeam(profileName).getName()), "no se recrea el equipo si no cambia nada");

		UUID twin = UUID.fromString("44444444-5555-6666-7777-888888888888");
		data.rememberName(twin, "Gemelo");
		data.setLevel(twin, "Gemelo", data.level(profileId));
		data.setPvpPlus(twin, "Gemelo", data.pvpPlus(profileId));
		data.players().get(twin).medals.clear();
		data.players().get(twin).visibleMedals.clear();
		data.players().get(twin).medalVisibilitySet = true;
		data.players().get(twin).hideAllMedals = true;
		DisplayTeams.sync(server, twin, "Gemelo");
		check(!shared.equals(server.getScoreboard().getPlayersTeam("Gemelo").getName()), "medallas distintas, equipo distinto");

		PlayerTeam foreign = server.getScoreboard().getPlayerTeam("ajeno_starlight");
		if (foreign == null) {
			foreign = server.getScoreboard().addPlayerTeam("ajeno_starlight");
		}
		server.getScoreboard().addPlayerToTeam("Ajeno", foreign);
		UUID foreignId = UUID.fromString("55555555-6666-7777-8888-999999999999");
		data.rememberName(foreignId, "Ajeno");
		DisplayTeams.sync(server, foreignId, "Ajeno");
		check(server.getScoreboard().getPlayersTeam("Ajeno") == foreign, "un equipo ajeno no se toca");

		boolean previousTeams = StarlightConfig.get().ranks().useTeams;
		StarlightConfig.get().ranks().useTeams = Boolean.FALSE;
		DisplayTeams.sync(server, profileId, profileName);
		PlayerTeam parked = server.getScoreboard().getPlayersTeam(profileName);
		check(parked == null || !parked.getName().startsWith("starlight_"), "con useTeams en false no hay equipo de Starlight");
		StarlightConfig.get().ranks().useTeams = previousTeams;
		DisplayTeams.sync(server, profileId, profileName);

		StarlightConfig.get().rank("admin").existingTeam = "ajeno_starlight";
		runCommand(server, "rango set PerfilTest admin");
		check("admin".equals(data.explicitRank(profileId)), "el rango explícito se guarda");
		check(server.getScoreboard().getPlayersTeam(profileName) == foreign, "existingTeam usa el equipo ya creado");
		check(foreign.getPlayerPrefix().getString().contains("[Admin]"), "ese equipo recibe el prefijo del rango");
		StarlightConfig.get().rank("admin").existingTeam = "";
		runCommand(server, "rango quitar PerfilTest");
		check(data.explicitRank(profileId) == null, "quitar vuelve al rango automático");
		check(server.getScoreboard().getPlayersTeam(profileName) == foreign, "un equipo que no creamos no se abandona solo");
		UUID cleanId = UUID.fromString("77777777-8888-9999-aaaa-bbbbbbbbbbbb");
		data.rememberName(cleanId, "Limpio");
		DisplayTeams.sync(server, cleanId, "Limpio");
		check(server.getScoreboard().getPlayersTeam("Limpio").getName().startsWith("starlight_"), "sin equipo previo se crea starlight_");

		UUID opId = UUID.fromString("66666666-7777-8888-9999-aaaaaaaaaaaa");
		data.rememberName(opId, "OpTest");
		data.setExplicitRank(opId, "OpTest", null);
		server.getPlayerList().deop(new NameAndId(opId, "OpTest"));
		server.getPlayerList().op(new NameAndId(opId, "OpTest"), Optional.of(net.minecraft.server.permissions.LevelBasedPermissionSet.forLevel(net.minecraft.server.permissions.PermissionLevel.byId(1))), Optional.empty());
		check("miembro".equals(dev.isnom.starlight.rank.Ranks.effectiveId(server, opId, "OpTest")), "un op por debajo del nivel no es admin");
		server.getPlayerList().op(new NameAndId(opId, "OpTest"), Optional.of(net.minecraft.server.permissions.LevelBasedPermissionSet.forLevel(net.minecraft.server.permissions.PermissionLevel.byId(2))), Optional.empty());
		check("admin".equals(dev.isnom.starlight.rank.Ranks.effectiveId(server, opId, "OpTest")), "un op del nivel configurado es admin");
		data.setExplicitRank(opId, "OpTest", "mod");
		check("mod".equals(dev.isnom.starlight.rank.Ranks.effectiveId(server, opId, "OpTest")), "un rango explícito gana al automático de op");
		server.getPlayerList().deop(new NameAndId(opId, "OpTest"));
		check(!dev.isnom.starlight.rank.Ranks.isOperator(net.minecraft.server.permissions.LevelBasedPermissionSet.forLevel(net.minecraft.server.permissions.PermissionLevel.byId(0))), "nivel 0 no administra");
		check(dev.isnom.starlight.rank.Ranks.isOperator(server.createCommandSourceStack().permissions()), "la consola sí administra /starlight");

		PlayerTeam vanilla = server.getScoreboard().getPlayerTeam("equipo_vanilla_test");
		if (vanilla == null) {
			vanilla = server.getScoreboard().addPlayerTeam("equipo_vanilla_test");
		}
		runCommand(server, "starlight equipos limpiar todos");
		check(server.getScoreboard().getPlayerTeam("equipo_vanilla_test") != null, "sin confirmar no se borra nada");
		runCommand(server, "starlight equipos limpiar todos confirmar");
		check(server.getScoreboard().getPlayerTeam("equipo_vanilla_test") == null, "confirmar borra todos los equipos");
		runCommand(server, "starlight equipos limpiar");
		checkParses(server, "rango set PerfilTest miembro");
		checkParses(server, "rango quitar PerfilTest");
		checkParses(server, "rango ver PerfilTest");
		Tag ranked = StoredPlayer.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, data.players().get(opId)).getOrThrow(IllegalStateException::new);
		StoredPlayer rankedLoaded = StoredPlayer.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, ranked).getOrThrow(IllegalStateException::new);
		check("mod".equals(rankedLoaded.explicitRank), "el rango asignado sobrevive al codec");

		var board = server.getScoreboard();
		net.minecraft.world.scores.Objective other = board.getObjective("otro_lista");
		if (other == null) {
			other = board.addObjective("otro_lista", net.minecraft.world.scores.criteria.ObjectiveCriteria.DUMMY, Component.literal("Otro"), net.minecraft.world.scores.criteria.ObjectiveCriteria.RenderType.INTEGER, false, null);
		}
		board.setDisplayObjective(net.minecraft.world.scores.DisplaySlot.LIST, other);
		StarlightConfig.get().tab().showHealth = Boolean.TRUE;
		StarlightConfig.get().tab().forceHealth = Boolean.FALSE;
		dev.isnom.starlight.display.TabHealth.apply(server);
		check(board.getDisplayObjective(net.minecraft.world.scores.DisplaySlot.LIST) == other, "no pisa otro objetivo de la lista");
		StarlightConfig.get().tab().forceHealth = Boolean.TRUE;
		dev.isnom.starlight.display.TabHealth.apply(server);
		net.minecraft.world.scores.Objective vida = board.getObjective("starlight_vida");
		check(vida != null && vida.getCriteria() == net.minecraft.world.scores.criteria.ObjectiveCriteria.HEALTH, "criterio health");
		check(vida.getRenderType() == net.minecraft.world.scores.criteria.ObjectiveCriteria.RenderType.HEARTS, "los corazones");
		check(board.getDisplayObjective(net.minecraft.world.scores.DisplaySlot.LIST) == vida, "forceHealth pone la vida");
		StarlightConfig.get().tab().showHealth = Boolean.FALSE;
		StarlightConfig.get().tab().forceHealth = Boolean.FALSE;
		dev.isnom.starlight.display.TabHealth.apply(server);
		check(board.getDisplayObjective(net.minecraft.world.scores.DisplaySlot.LIST) == null, "showHealth false quita solo el nuestro");
		board.setDisplayObjective(net.minecraft.world.scores.DisplaySlot.LIST, other);
		dev.isnom.starlight.display.TabHealth.apply(server);
		check(board.getDisplayObjective(net.minecraft.world.scores.DisplaySlot.LIST) == other, "showHealth false no quita un objetivo ajeno");
		StarlightConfig.get().tab().showHealth = Boolean.TRUE;
		board.setDisplayObjective(net.minecraft.world.scores.DisplaySlot.LIST, null);
		dev.isnom.starlight.display.TabHealth.apply(server);
		check(board.getDisplayObjective(net.minecraft.world.scores.DisplaySlot.LIST) == vida, "con el slot libre se muestran los corazones");

		check(PlayerIdentity.looksAlike("Nameless_K1ng", "Nameless_Klng"), "1 y l se confunden");
		check(!PlayerIdentity.looksAlike("Nameless_K1ng", "Nameless_K1ng"), "el mismo nombre no es un parecido");
		UUID digitId = UUID.fromString("99999999-aaaa-bbbb-cccc-dddddddddddd");
		UUID letterId = UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");
		data.setLevel(digitId, "Nameless_K1ng", PrankLevels.ELITE);
		data.setExplicitRank(digitId, "Nameless_K1ng", "mod");
		data.grantMedal(digitId, "Nameless_K1ng", "leyenda", Optional.empty());
		data.getOrCreate(letterId).name = "Nameless_Klng";
		server.services().nameToIdCache().add(new NameAndId(letterId, "Nameless_Klng"));
		runCommand(server, "prank list");
		check(PlayerIdentity.lookalikeNames(server, "Nameless_K1ng").contains("Nameless_Klng"), "la lista puede señalar el parecido");
		check(PlayerIdentity.resolveKnown(server, "Nameless_K1ng").isEmpty(), "el nombre que no entró no tiene UUID");
		int before = data.players().size();
		runCommand(server, "prank set Nameless_K1ng extremas");
		check(data.players().size() == before, "set no crea un registro sin UUID");
		check(PrankLevels.ELITE.equals(data.level(digitId)), "el registro parecido no cambia de nivel por un set rechazado");
		runCommand(server, "prank migrar Nameless_K1ng Nameless_Klng");
		check(data.players().get(digitId) == null, "migrar borra el registro viejo");
		check(PrankLevels.ELITE.equals(data.level(letterId)), "migrar mueve el nivel");
		check(data.players().get(letterId).medal("leyenda").isPresent(), "migrar mueve las medallas");
		check("mod".equals(data.explicitRank(letterId)), "migrar mueve el rango");
		data.setLevel(letterId, "Nameless_Klng", PrankLevels.SIN_PRANKS);
		UUID legacyId = UUID.fromString("bbbbbbbb-cccc-dddd-eeee-ffffffffffff");
		data.setLevel(legacyId, "Nameless_Klng", PrankLevels.EXTREMAS);
		check(dev.isnom.starlight.identity.PlayerRecords.migrateInto(server, letterId, "Nameless_Klng") == 1, "al entrar se fusiona el registro legado del mismo nombre");
		check(data.players().get(legacyId) == null, "el UUID legado desaparece");
		check(PrankLevels.EXTREMAS.equals(data.level(letterId)), "el nivel legado pasa al UUID real");

		UUID suffixId = UUID.fromString("88888888-9999-aaaa-bbbb-cccccccccccc");
		String suffixName = "SuffixTest";
		server.services().nameToIdCache().add(new NameAndId(suffixId, suffixName));
		data.setLevel(suffixId, suffixName, PrankLevels.EXTREMAS);
		DisplayTeams.sync(server, suffixId, suffixName);
		PlayerTeam extremasTeam = server.getScoreboard().getPlayersTeam(suffixName);
		Component extremasSkull = findStyled(extremasTeam.getPlayerSuffix(), "\u2620");
		check(extremasSkull != null && extremasSkull.getStyle().getColor().getValue() == 0xCC33CC, "el nametag usa el color de extremas");
		String previousTeam = extremasTeam.getName();
		data.setLevel(suffixId, suffixName, PrankLevels.ELITE);
		DisplayTeams.sync(server, suffixId, suffixName);
		PlayerTeam eliteTeam = server.getScoreboard().getPlayersTeam(suffixName);
		Component eliteSkull = findStyled(eliteTeam.getPlayerSuffix(), "\u2620");
		check(eliteSkull != null && eliteSkull.getStyle().getColor() != null && eliteSkull.getStyle().getColor().getValue() == 0xFF5555, "el segundo cambio de nivel repinta el nametag");
		check(!previousTeam.equals(eliteTeam.getName()), "el jugador cambia al equipo del nivel nuevo");
		PlayerTeam abandoned = server.getScoreboard().getPlayerTeam(previousTeam);
		check(abandoned == null || abandoned.getPlayers().isEmpty(), "el equipo anterior queda vacío");
		runCommand(server, "prank borrar SuffixTest");
		check(data.players().get(suffixId) == null, "borrar quita el registro");
	}

	private static Component findStyled(Component root, String text) {
		if (text.equals(root.getString()) && root.getStyle().getColor() != null && root.getSiblings().isEmpty()) {
			return root;
		}
		for (Component sibling : root.getSiblings()) {
			Component found = findStyled(sibling, text);
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	private static Component find(Component root, String text) {
		if (text.equals(root.getString())) {
			return root;
		}
		for (Component sibling : root.getSiblings()) {
			Component found = find(sibling, text);
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	private static String text(java.util.List<Component> lines) {
		StringBuilder out = new StringBuilder();
		for (Component line : lines) {
			out.append(line.getString()).append('\n');
		}
		return out.toString();
	}

	private static String encode(MinecraftServer server, Dialog dialog) {
		var ops = server.registryAccess().createSerializationContext(NbtOps.INSTANCE);
		Tag tag = Dialog.DIRECT_CODEC.encodeStart(ops, dialog).getOrThrow(IllegalStateException::new);
		return tag.toString();
	}

	private static void checkParses(MinecraftServer server, String command) {
		var parsed = server.getCommands().parseBox().parse(command, net.minecraft.commands.ParseContext.of(server.createCommandSourceStack()));
		String leftover = "";
		try {
			parsed.unpack();
		} catch (com.mojang.brigadier.exceptions.CommandSyntaxException error) {
			leftover = error.getMessage();
		}
		check(leftover.isEmpty() && !parsed.isEmpty(), "parse /" + command + " " + leftover);
	}

	private static void runCommand(MinecraftServer server, String command) {
		StarlightCore.LOGGER.info("STARLIGHT_TEST comando /{}", command);
		server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new IllegalStateException(message);
		}
		StarlightCore.LOGGER.info("STARLIGHT_TEST OK {}", message);
	}

	private static void write(MinecraftServer server, String text) throws IOException {
		Path path = server.getServerDirectory().resolve("starlight-test-result.txt");
		Files.writeString(path, text);
	}
}
