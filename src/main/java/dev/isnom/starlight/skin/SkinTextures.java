package dev.isnom.starlight.skin;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.properties.Property;

import java.util.Optional;

public record SkinTextures(String value, String signature) {
	public static Optional<SkinTextures> parse(String json) {
		if (json == null || json.isBlank()) {
			return Optional.empty();
		}
		try {
			return walk(JsonParser.parseString(json));
		} catch (RuntimeException ignored) {
			return Optional.empty();
		}
	}

	public Property toProperty() {
		if (signature == null || signature.isBlank()) {
			return new Property("textures", value);
		}
		return new Property("textures", value, signature);
	}

	private static Optional<SkinTextures> walk(JsonElement element) {
		if (element == null || element.isJsonNull()) {
			return Optional.empty();
		}
		if (element.isJsonObject()) {
			JsonObject object = element.getAsJsonObject();
			if (object.has("name") && object.has("value") && object.get("name").isJsonPrimitive() && "textures".equals(object.get("name").getAsString())) {
				String value = object.get("value").getAsString();
				if (value != null && !value.isBlank()) {
					String signature = "";
					if (object.has("signature") && object.get("signature").isJsonPrimitive()) {
						signature = object.get("signature").getAsString();
					}
					return Optional.of(new SkinTextures(value, signature == null ? "" : signature));
				}
			}
			for (var entry : object.entrySet()) {
				Optional<SkinTextures> found = walk(entry.getValue());
				if (found.isPresent()) {
					return found;
				}
			}
			return Optional.empty();
		}
		if (element.isJsonArray()) {
			for (JsonElement child : element.getAsJsonArray()) {
				Optional<SkinTextures> found = walk(child);
				if (found.isPresent()) {
					return found;
				}
			}
		}
		return Optional.empty();
	}
}
