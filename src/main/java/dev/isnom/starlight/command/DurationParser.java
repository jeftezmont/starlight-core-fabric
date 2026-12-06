package dev.isnom.starlight.command;

import java.util.OptionalLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class DurationParser {
	private static final Pattern PATTERN = Pattern.compile("^(?:(\\d+)d)?(?:(\\d+)h)?(?:(\\d+)m)?(?:(\\d+)s)?$", Pattern.CASE_INSENSITIVE);

	private DurationParser() {
	}

	public static OptionalLong parseMillis(String raw) {
		if (raw == null) {
			return OptionalLong.empty();
		}
		Matcher matcher = PATTERN.matcher(raw.trim());
		if (!matcher.matches()) {
			return OptionalLong.empty();
		}
		boolean any = false;
		long total = 0L;
		try {
			total = Math.addExact(total, unit(matcher.group(1), 86_400_000L));
			any |= matcher.group(1) != null;
			total = Math.addExact(total, unit(matcher.group(2), 3_600_000L));
			any |= matcher.group(2) != null;
			total = Math.addExact(total, unit(matcher.group(3), 60_000L));
			any |= matcher.group(3) != null;
			total = Math.addExact(total, unit(matcher.group(4), 1_000L));
			any |= matcher.group(4) != null;
		} catch (ArithmeticException overflow) {
			return OptionalLong.empty();
		}
		if (!any || total <= 0L) {
			return OptionalLong.empty();
		}
		return OptionalLong.of(total);
	}

	public static String formatRemaining(long millis) {
		if (millis < 0L) {
			millis = 0L;
		}
		long seconds = millis / 1000L;
		long days = seconds / 86_400L;
		seconds %= 86_400L;
		long hours = seconds / 3_600L;
		seconds %= 3_600L;
		long minutes = seconds / 60L;
		seconds %= 60L;
		StringBuilder builder = new StringBuilder();
		if (days > 0) {
			builder.append(days).append("d ");
		}
		if (hours > 0 || days > 0) {
			builder.append(hours).append("h ");
		}
		if (minutes > 0 || hours > 0 || days > 0) {
			builder.append(minutes).append("m ");
		}
		builder.append(seconds).append("s");
		String text = builder.toString().trim();
		while (text.contains(" ") && (text.endsWith(" 0s") || text.endsWith(" 0m") || text.endsWith(" 0h"))) {
			text = text.substring(0, text.lastIndexOf(' '));
		}
		return text;
	}

	private static long unit(String group, long multiplier) {
		if (group == null) {
			return 0L;
		}
		return Math.multiplyExact(Long.parseLong(group), multiplier);
	}
}
