package com.wickidcow.ultimategenerators;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Conservative detection of known upstream installation markers.
 * No data is moved, rewritten, deleted, or migrated. No world or DB scan.
 */
final class HistoricalInstallGuard {
    private static final Pattern REWRITE_CONFIG_KEY = Pattern.compile(
            "(?m)^[ \\t]*(?:auto-update|lang|glass-electricity-transmitter|ender-crystal-generator)[ \\t]*:");
    private static final Pattern CURRENT_CONFIG_KEY = Pattern.compile(
            "(?m)^creative-endless-generator[ \\t]*:");
    private static final long CONFIG_LIMIT = 128L * 1024L;

    private HistoricalInstallGuard() {}

    static List<String> inspect(Path ownDirectory) throws IOException {
        List<String> problems = new ArrayList<>();
        // The original v1.x and this addon share the Bukkit name UltimateGenerators.
        // Its documented config.properties is not used by this implementation.
        if (exists(ownDirectory.resolve("config.properties"))) {
            problems.add("Original UltimateGenerators config.properties is present.");
        }
        inspectConfig(ownDirectory.resolve("config.yml"), true, problems);

        // The Kotlin rewrite uses its own plugin directory. Even an inactive old
        // installation may have live world data. Do not auto-convert or co-install.
        Path parent = ownDirectory.getParent();
        if (parent != null) {
            Path rewrite = parent.resolve("UltimateGenerators2");
            if (exists(rewrite)) {
                problems.add("Historical UltimateGenerators2 data directory is present.");
            }
        }
        return List.copyOf(problems);
    }

    private static void inspectConfig(Path path, boolean own, List<String> problems) throws IOException {
        if (!exists(path)) return;
        // A configuration symlink may be legitimate on some hosts, but do not
        // inspect or overwrite it as part of a new installation decision.
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) || Files.size(path) > CONFIG_LIMIT) {
            problems.add("Existing UltimateGenerators configuration cannot be safely identified.");
            return;
        }
        String config = Files.readString(path);
        if (REWRITE_CONFIG_KEY.matcher(config).find()) {
            problems.add("Historical UltimateGenerators2 configuration keys are present.");
        } else if (own && !CURRENT_CONFIG_KEY.matcher(config).find()) {
            problems.add("Existing UltimateGenerators configuration has no recognized 3.0.X setting.");
        }
    }

    private static boolean exists(Path path) {
        return Files.exists(path, LinkOption.NOFOLLOW_LINKS);
    }
}
