package dev.isnom.starlight.profile;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ProfileText {
	private static final Pattern BIRTHDAY = Pattern.compile("^(\\d{1,2})/(\\d{1,2})$");

	private ProfileText() {
	}

	public static String sanitizeNotes(String raw, int maxLength) {
		if (raw == null) {
			return "";
		}
		String cleaned = raw.replace('\r', '\n').replace("§", "").replaceAll("[\\p{Cntrl}&&[^\\n]]", "");
		cleaned = cleaned.strip();
		int limit = Math.max(1, maxLength);
		if (cleaned.length() > limit) {
			cleaned = cleaned.substring(0, limit);
		}
		return cleaned;
	}

	public static Optional<String> birthday(String raw) {
		if (raw == null || raw.isBlank()) {
			return Optional.of("");
		}
		Matcher matcher = BIRTHDAY.matcher(raw.trim());
		if (!matcher.matches()) {
			return Optional.empty();
		}
		int day = Integer.parseInt(matcher.group(1));
		int month = Integer.parseInt(matcher.group(2));
		if (day < 1 || day > 31 || month < 1 || month > 12) {
			return Optional.empty();
		}
		return Optional.of("%02d/%02d".formatted(day, month));
	}
}
