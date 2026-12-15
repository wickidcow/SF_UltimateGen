package com.wickidcow.ultimategenerators;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class HistoricalInstallGuardTest {
    @TempDir Path plugins;

    @Test
    void permitsFreshAndCurrentPreviewWithoutWritingAnything() throws Exception {
        Path own = plugins.resolve("UltimateGenerators");
        assertTrue(HistoricalInstallGuard.inspect(own).isEmpty());
        assertFalse(Files.exists(own));
        Files.createDirectory(own);
        Path config = own.resolve("config.yml");
        String before = "# Current config\ncreative-endless-generator: true\n";
        Files.writeString(config, before);
        assertTrue(HistoricalInstallGuard.inspect(own).isEmpty());
        assertEquals(before, Files.readString(config));
    }

    @Test
    void refusesOriginalPropertiesWithoutChangingIt() throws Exception {
        Path own = Files.createDirectory(plugins.resolve("UltimateGenerators"));
        Path old = own.resolve("config.properties");
        String before = "enable-update-notification = \"false\"\n";
        Files.writeString(old, before);
        assertFalse(HistoricalInstallGuard.inspect(own).isEmpty());
        assertEquals(before, Files.readString(old));
        assertFalse(Files.exists(own.resolve("config.yml")));
    }

    @Test
    void refusesRewriteDirectoryAndMixedConfiguration() throws Exception {
        Path own = Files.createDirectory(plugins.resolve("UltimateGenerators"));
        Path rewrite = Files.createDirectory(plugins.resolve("UltimateGenerators2"));
        Files.writeString(rewrite.resolve("config.yml"), "lang: en\n");
        assertFalse(HistoricalInstallGuard.inspect(own).isEmpty());
        Files.delete(rewrite.resolve("config.yml"));
        Files.delete(rewrite);
        Path config = own.resolve("config.yml");
        String mixed = "creative-endless-generator: false\nlang: en\n";
        Files.writeString(config, mixed);
        assertFalse(HistoricalInstallGuard.inspect(own).isEmpty());
        assertEquals(mixed, Files.readString(config));
    }

    @Test
    void refusesUnknownOrOversizedConfiguration() throws Exception {
        Path own = Files.createDirectory(plugins.resolve("UltimateGenerators"));
        Path config = own.resolve("config.yml");
        Files.writeString(config, "unknown-setting: true\n");
        assertFalse(HistoricalInstallGuard.inspect(own).isEmpty());
        Files.writeString(config, "x".repeat(128 * 1024 + 1));
        assertFalse(HistoricalInstallGuard.inspect(own).isEmpty());
    }
}
