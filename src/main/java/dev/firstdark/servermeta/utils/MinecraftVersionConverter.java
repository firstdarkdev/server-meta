package dev.firstdark.servermeta.utils;

import org.apache.maven.artifact.versioning.DefaultArtifactVersion;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * @author HypherionSA
 * Helper Class to convert Minecraft Version numbers into valid SemVer versions
 */
public class MinecraftVersionConverter {

    final static Pattern RELEASE_PATTERN = Pattern.compile("^\\d+\\.\\d+(?:\\.\\d+)?$");
    final static Pattern SNAPSHOT_PATTERN = Pattern.compile("^(\\d{2})w(\\d{2})([a-z])$", Pattern.CASE_INSENSITIVE);
    private static final Pattern DEVELOPMENT_PATTERN = Pattern.compile("^(\\d+\\.\\d+(?:\\.\\d+)?)[-_\\s]+(snapshot|pre(?:[-\\s]?release)?|rc|release[-\\s]?candidate)[-_\\s]?(\\d+)$", Pattern.CASE_INSENSITIVE);

    public static DefaultArtifactVersion parse(String input) {
        input = input.trim();

        String special = normalizeSpecialVersion(input);
        if (special != null)
            return new DefaultArtifactVersion(special);

        if (RELEASE_PATTERN.matcher(input).matches())
            return new DefaultArtifactVersion(input);

        Matcher development = DEVELOPMENT_PATTERN.matcher(input);
        if (development.matches()) {
            String type = development.group(2).toLowerCase(Locale.ROOT);
            String qualifier = switch (type) {
                case "snapshot" -> "alpha";
                case "rc", "release candidate", "release-candidate", "releasecandidate" -> "rc";
                default -> "beta";
            };

            return new DefaultArtifactVersion("%s-%s.%s".formatted(development.group(1), qualifier, development.group(3)));
        }

        Matcher snapshot = SNAPSHOT_PATTERN.matcher(input);
        if (snapshot.matches()) {
            String prefix = getSnapshotPrefix(snapshot.group(1), snapshot.group(2));
            if (prefix == null)
                throw new IllegalArgumentException("Unknown weekly Minecraft snapshot: " + input);

            return new DefaultArtifactVersion("%s-alpha.%s.%s.%s".formatted(prefix, snapshot.group(1), snapshot.group(2), snapshot.group(3).toLowerCase(Locale.ROOT)));
        }

        throw new IllegalArgumentException("Invalid Minecraft version: " + input);
    }

    private static String getSnapshotPrefix(String y, String w) {
        int year = Integer.parseInt(y);
        int week = Integer.parseInt(w);

        if (year == 25 && week >= 41 && week <= 46) {
            return "1.21.11";
        } else if (year == 25 && week >= 31 && week <= 37) {
            return "1.21.9";
        } else if (year == 25 && week >= 15 && week <= 21) {
            return "1.21.6";
        } else if (year == 25 && week >= 2 && week <= 10) {
            return "1.21.5";
        } else if (year == 24 && week >= 44 && week <= 46) {
            return "1.21.4";
        } else if (year == 24 && week >= 33 && week <= 40) {
            return "1.21.2";
        } else if (year == 24 && week >= 18 && week <= 21) {
            return "1.21";
        } else if ((year == 23 && week == 51) || (year == 24 && week >= 3 && week <= 14)) {
            return "1.20.5";
        } else if (year == 23 && week >= 40 && week <= 46) {
            return "1.20.3";
        } else if (year == 23 && week >= 31 && week <= 35) {
            return "1.20.2";
        } else if (year == 23 && week >= 12 && week <= 18) {
            return "1.20";
        } else if (year == 23 && week >= 3 && week <= 7) {
            return "1.19.4";
        } else if (year == 22 && week >= 42 && week <= 46) {
            return "1.19.3";
        } else if (year == 22 && week == 24) {
            return "1.19.1";
        } else if (year == 22 && week >= 11 && week <= 19) {
            return "1.19";
        } else if (year == 22 && week >= 3 && week <= 7) {
            return "1.18.2";
        } else if (year == 21 && week >= 37 && week <= 44) {
            return "1.18";
        } else if ((year == 20 && week >= 45 && week <= 51) || (year == 21 && week >= 3 && week <= 20)) {
            return "1.17";
        } else if (year == 20 && week >= 27 && week <= 30) {
            return "1.16.2";
        } else if (year == 20 && week >= 6 && week <= 22) {
            return "1.16";
        } else if (year == 19 && week >= 34 && week <= 46) {
            return "1.15";
        } else if ((year == 18 && week >= 43 && week <= 50) || (year == 19 && week >= 2 && week <= 14)) {
            return "1.14";
        } else if (year == 18 && week >= 30 && week <= 33) {
            return "1.13.1";
        } else if ((year == 17 && week >= 43 && week <= 50) || (year == 18 && week >= 1 && week <= 22)) {
            return "1.13";
        } else if (year == 17 && week == 31) {
            return "1.12.1";
        } else if (year == 17 && week >= 6 && week <= 18) {
            return "1.12";
        } else if (year == 16 && week == 50) {
            return "1.11.1";
        } else if (year == 16 && week >= 32 && week <= 44) {
            return "1.11";
        } else if (year == 16 && week >= 20 && week <= 21) {
            return "1.10";
        } else if (year == 16 && week >= 14 && week <= 15) {
            return "1.9.3";
        } else if ((year == 15 && week >= 31 && week <= 51) || (year == 16 && week >= 2 && week <= 7)) {
            return "1.9";
        } else if (year == 14 && week >= 2 && week <= 34) {
            return "1.8";
        } else if (year == 13 && week >= 47 && week <= 49) {
            return "1.7.4";
        } else if (year == 13 && week >= 36 && week <= 43) {
            return "1.7.2";
        } else if (year == 13 && week >= 16 && week <= 26) {
            return "1.6.1";
        } else if (year == 13 && week == 11) {
            return "1.5.1";
        } else if (year == 13 && week >= 1 && week <= 10) {
            return "1.5";
        } else if (year == 12 && week >= 49 && week <= 50) {
            return "1.4.6";
        } else if (year == 12 && week >= 32 && week <= 42) {
            return "1.4.2";
        } else if (year == 12 && week >= 15 && week <= 30) {
            return "1.3.1";
        } else if (year == 12 && week >= 3 && week <= 8) {
            return "1.2.1";
        } else if ((year == 11 && week >= 47 && week <= 50) || (year == 12 && week == 1)) {
            return "1.1";
        }

        return null;
    }

    private static String normalizeSpecialVersion(String version) {
        return switch (version.toLowerCase(Locale.ROOT)) {
            case "13w12~" -> "1.5.1-alpha.13.12.a";
            case "22w13oneblockatatime" -> "1.18.2-alpha.22.13.oneblockatatime";
            case "15w14a" -> "1.8.4-alpha.15.14.a+loveandhugs";
            case "1.rv-pre1" -> "1.9.2-rv+trendy";
            case "3d shareware v1.34" -> "1.14-alpha.19.13.shareware";
            case "20w14infinite" -> "1.16-alpha.20.13.inf";
            case "1.14.3 - combat test" -> "1.14.3-rc.4.combat.1";
            case "combat test 2" -> "1.14.5-combat.2";
            case "combat test 3" -> "1.14.5-combat.3";
            case "combat test 4" -> "1.15-rc.3.combat.4";
            case "combat test 5" -> "1.15.2-rc.2.combat.5";
            case "combat test 6" -> "1.16.2-beta.3.combat.6";
            case "combat test 7" -> "1.16.3-combat.7";
            case "1.16_combat-2" -> "1.16.3-combat.7.b";
            case "1.16_combat-3" -> "1.16.3-combat.7.c";
            case "1.16_combat-4" -> "1.16.3-combat.8";
            case "1.16_combat-5" -> "1.16.3-combat.8.b";
            case "1.16_combat-6" -> "1.16.3-combat.8.c";
            case "2point0_red" -> "1.5.2-red";
            case "2point0_purple" -> "1.5.2-purple";
            case "2point0_blue" -> "1.5.2-blue";
            case "23w13a_or_b" -> "1.20-alpha.23.13.ab";
            case "24w14potato" -> "1.20.5-alpha.24.12.potato";
            case "25w14craftmine" -> "1.21.5-alpha.25.14.craftmine";
            case "26w14a" -> "26.1.1-alpha.26.14.herdcraft";
            default -> null;
        };
    }

}
