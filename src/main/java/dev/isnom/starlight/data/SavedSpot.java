package dev.isnom.starlight.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record SavedSpot(String dimension, int x, int y, int z) {
	public static final Codec<SavedSpot> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Codec.STRING.fieldOf("dimension").forGetter(SavedSpot::dimension),
		Codec.INT.fieldOf("x").forGetter(SavedSpot::x),
		Codec.INT.fieldOf("y").forGetter(SavedSpot::y),
		Codec.INT.fieldOf("z").forGetter(SavedSpot::z)
	).apply(instance, SavedSpot::new));

	public String format() {
		String world = dimension == null ? "" : dimension;
		if (world.startsWith("minecraft:")) {
			world = world.substring("minecraft:".length());
		}
		return x + ", " + y + ", " + z + (world.isBlank() ? "" : " (" + world + ")");
	}
}
