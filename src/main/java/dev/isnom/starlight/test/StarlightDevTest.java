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
import net.minecraft.ChatFormatting;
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
		check("§6§lStarlight Core (ISNOM) 26.3§r".equals(server.getServerModName()), "marca F3/getServerModName=" + server.getServerModName());
		check("§6§lHola§r".equals(StarlightConfig.legacyCodes("&6&lHola&r")), "los códigos & se traducen a §");
		Path config = FabricLoader.getInstance().getConfigDir().resolve("starlight_core.json");
		String json = Files.readString(config);
		check(json.contains("&6&lStarlight Core (ISNOM) 26.3&r"), "la config guarda la marca con códigos &");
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
		check(!StarlightConfig.get().medal("filantropia").bold, "filantropia no va en negrita");
		check(StarlightConfig.get().medal("filantropia").description.contains("donado su tiempo"), "hover de filantropia");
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

		PlayerTeam red = server.getScoreboard().addPlayerTeam("rojo_test");
		red.setAllowFriendlyFire(false);
		UUID other = UUID.fromString("22222222-3333-4444-5555-666666666666");
		data.setLogicalTeam(PLAYER_ID, "rojo_test");
		data.setLogicalTeam(other, "rojo_test");
		check(DisplayTeams.sameLogicalTeamBlocksDamage(server, PLAYER_ID, other), "fuego amigo del equipo lógico");
		red.setAllowFriendlyFire(true);
		check(!DisplayTeams.sameLogicalTeamBlocksDamage(server, PLAYER_ID, other), "fuego amigo permitido");
		data.setLogicalTeam(PLAYER_ID, null);
		data.setLogicalTeam(other, null);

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
		PlayerTeam rank = server.getScoreboard().getPlayerTeam("rango_perfil");
		if (rank == null) {
			rank = server.getScoreboard().addPlayerTeam("rango_perfil");
		}
		rank.setPlayerPrefix(Component.literal("[Admin]").withStyle(ChatFormatting.RED));
		data.setLogicalTeam(profileId, "rango_perfil");
		check(text(ProfileService.viewLines(server, profileId, profileName, false)).contains("[Admin]"), "el rango es el prefijo del equipo");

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
		String medalsDialog = encode(server, ProfileScreens.medallero(server, profileId));
		check(medalsDialog.contains("Ocultar todas"), "el medallero ofrece ocultar todas");

		Tag encodedPlayer = StoredPlayer.CODEC.encodeStart(NbtOps.INSTANCE, data.players().get(profileId)).getOrThrow(IllegalStateException::new);
		StoredPlayer loaded = StoredPlayer.CODEC.parse(NbtOps.INSTANCE, encodedPlayer).getOrThrow(IllegalStateException::new);
		check("Sigue".equals(loaded.notes) && "03/11".equals(loaded.birthday) && !loaded.shareLocation, "el perfil sobrevive al codec");
		check(loaded.base != null && loaded.base.x() == 4 && loaded.portal != null && loaded.portal.z() == 3, "base y portal sobreviven al codec");
		check(loaded.visibleMedals.size() == 3 && !loaded.hideAllMedals, "la visibilidad sobrevive al codec");

		checkParses(server, "medallas");
		checkParses(server, "medallas mostrar leyenda 1");
		checkParses(server, "medallas ocultar leyenda");
		checkParses(server, "medallas orden leyenda filantropia serendipia");
		checkParses(server, "medallas ocultar-todas");
		checkParses(server, "medallas mostrar-todas");
		checkParses(server, "perfil");
		checkParses(server, "perfil ver PerfilTest");
		checkParses(server, "perfil medalla mostrar leyenda 2");
		runCommand(server, "perfil ver PerfilTest");
		runCommand(server, "medallas");
		runCommand(server, "perfil");
		check(Commands.LEVEL_GAMEMASTERS.check(server.createCommandSourceStack().permissions()), "la consola cuenta como operador");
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
		var parsed = server.getCommands().getDispatcher().parse(command, server.createCommandSourceStack());
		check(parsed.getReader().getRemaining().isEmpty(), "parse /" + command + " sobra «" + parsed.getReader().getRemaining() + "»");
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
