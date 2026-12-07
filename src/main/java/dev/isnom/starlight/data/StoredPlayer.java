package dev.isnom.starlight.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.isnom.starlight.prank.PrankLevels;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class StoredPlayer {
	public static final Codec<StoredPlayer> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Codec.STRING.optionalFieldOf("name", "").forGetter(player -> player.name),
		Codec.STRING.optionalFieldOf("level", PrankLevels.SIN_PRANKS).forGetter(player -> player.level),
		Codec.STRING.optionalFieldOf("logical_team", "").forGetter(player -> player.logicalTeam == null ? "" : player.logicalTeam),
		MedalGrant.CODEC.listOf().optionalFieldOf("medals", List.of()).forGetter(player -> player.medals),
		Codec.BOOL.optionalFieldOf("pvp_plus", false).forGetter(player -> player.pvpPlus),
		Codec.LONG.optionalFieldOf("level_changed_at", 0L).forGetter(player -> player.levelChangedAt),
		Codec.STRING.optionalFieldOf("notes", "").forGetter(player -> player.notes),
		Codec.STRING.optionalFieldOf("birthday", "").forGetter(player -> player.birthday),
		Codec.BOOL.optionalFieldOf("share_location", true).forGetter(player -> player.shareLocation),
		SavedSpot.CODEC.optionalFieldOf("base").forGetter(player -> Optional.ofNullable(player.base)),
		SavedSpot.CODEC.optionalFieldOf("portal").forGetter(player -> Optional.ofNullable(player.portal)),
		Codec.STRING.listOf().optionalFieldOf("visible_medals", List.of()).forGetter(player -> player.visibleMedals),
		Codec.BOOL.optionalFieldOf("medal_visibility_set", false).forGetter(player -> player.medalVisibilitySet),
		Codec.BOOL.optionalFieldOf("hide_all_medals", false).forGetter(player -> player.hideAllMedals),
		Codec.STRING.optionalFieldOf("rank", "").forGetter(player -> player.explicitRank == null ? "" : player.explicitRank)
	).apply(instance, StoredPlayer::new));

	public String name;
	public String level;
	public String logicalTeam;
	public final List<MedalGrant> medals;
	public boolean pvpPlus;
	public long levelChangedAt;
	public String notes;
	public String birthday;
	public boolean shareLocation;
	public SavedSpot base;
	public SavedSpot portal;
	public final List<String> visibleMedals;
	public boolean medalVisibilitySet;
	public boolean hideAllMedals;
	public String explicitRank;

	public StoredPlayer() {
		this("", PrankLevels.SIN_PRANKS, "", List.of(), false, 0L, "", "", true, Optional.empty(), Optional.empty(), List.of(), false, false, "");
	}

	public StoredPlayer(
		String name,
		String level,
		String logicalTeam,
		List<MedalGrant> medals,
		boolean pvpPlus,
		long levelChangedAt,
		String notes,
		String birthday,
		boolean shareLocation,
		Optional<SavedSpot> base,
		Optional<SavedSpot> portal,
		List<String> visibleMedals,
		boolean medalVisibilitySet,
		boolean hideAllMedals,
		String explicitRank
	) {
		this.name = name == null ? "" : name;
		this.level = level == null || level.isBlank() ? PrankLevels.SIN_PRANKS : level;
		this.logicalTeam = logicalTeam == null || logicalTeam.isBlank() ? null : logicalTeam;
		this.medals = new ArrayList<>(medals == null ? List.of() : medals);
		this.pvpPlus = pvpPlus && !PrankLevels.SIN_PRANKS.equals(this.level);
		this.levelChangedAt = Math.max(0L, levelChangedAt);
		this.notes = notes == null ? "" : notes;
		this.birthday = birthday == null ? "" : birthday;
		this.shareLocation = shareLocation;
		this.base = base == null ? null : base.orElse(null);
		this.portal = portal == null ? null : portal.orElse(null);
		this.visibleMedals = new ArrayList<>(visibleMedals == null ? List.of() : visibleMedals);
		this.medalVisibilitySet = medalVisibilitySet;
		this.hideAllMedals = hideAllMedals;
		this.explicitRank = explicitRank == null || explicitRank.isBlank() ? null : explicitRank;
	}

	public Optional<MedalGrant> medal(String id) {
		for (MedalGrant medal : medals) {
			if (medal.id().equals(id)) {
				return Optional.of(medal);
			}
		}
		return Optional.empty();
	}
}
