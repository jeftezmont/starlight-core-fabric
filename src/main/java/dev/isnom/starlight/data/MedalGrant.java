package dev.isnom.starlight.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.Optional;

public record MedalGrant(String id, Optional<Long> expiresAt) {
	public static final Codec<MedalGrant> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Codec.STRING.fieldOf("id").forGetter(MedalGrant::id),
		Codec.LONG.optionalFieldOf("expires_at").forGetter(MedalGrant::expiresAt)
	).apply(instance, MedalGrant::new));

	public boolean expired(long now) {
		return expiresAt.isPresent() && expiresAt.get() <= now;
	}

	public boolean permanent() {
		return expiresAt.isEmpty();
	}
}
