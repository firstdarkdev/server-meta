package dev.firstdark.servermeta.utils;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MinecraftVersionResolver {

    private static final Pattern FORGE = Pattern.compile("^(.+?)-(?:\\d+\\.){2}\\d+(?:[.\\-+].*)?$");
    private static final Pattern LEGACY_NEOFORGE = Pattern.compile("^(\\d+)\\.(\\d+)\\.\\d+(?:[-+].*)?$");
    private static final Pattern NEOFORGE = Pattern.compile("^(\\d+)\\.(\\d+)\\.(\\d+)\\.\\d+(?:[-+].*)?$");
    private static final Pattern NEOFORGE_PRERELEASE = Pattern.compile("\\+((?:snapshot|pre|rc)-\\d+)$");
    private static final Pattern NEOFORGE_SPECIAL = Pattern.compile("^0\\.([^.]+)\\.\\d+(?:[-+].*)?$");

    private MinecraftVersionResolver() {}

    public static String resolve(String platform, String version) {
        if (version == null)
            return null;

        return switch (platform) {
            case "vanilla" -> version;
            case "fabric", "quilt" -> prefix(version, version.indexOf('+'));
            case "paper" -> prefix(version, version.lastIndexOf('-'));
            case "forge" -> forge(version);
            case "neoforge" -> neoForge(version);
            default -> null;
        };
    }

    private static String prefix(String version, int separator) {
        return separator > 0 ? version.substring(0, separator) : null;
    }

    private static String forge(String version) {
        Matcher matcher = FORGE.matcher(version);
        return matcher.matches() ? matcher.group(1) : null;
    }

    private static String neoForge(String version) {
        if (version.startsWith("1."))
            return forge(version);

        Matcher special = NEOFORGE_SPECIAL.matcher(version);
        if (special.matches())
            return special.group(1);

        Matcher modern = NEOFORGE.matcher(version);

        if (modern.matches()) {
            String minecraft = modern.group(1) + "." + modern.group(2);
            if (!modern.group(3).equals("0"))
                minecraft += "." + modern.group(3);

            Matcher prerelease = NEOFORGE_PRERELEASE.matcher(version);
            if (prerelease.find())
                minecraft += "-" + prerelease.group(1);

            return minecraft;
        }

        Matcher legacy = LEGACY_NEOFORGE.matcher(version);
        if (legacy.matches()) {
            String minecraft = "1." + legacy.group(1);
            if (!legacy.group(2).equals("0"))
                minecraft += "." + legacy.group(2);

            return minecraft;
        }

        return null;
    }
}
