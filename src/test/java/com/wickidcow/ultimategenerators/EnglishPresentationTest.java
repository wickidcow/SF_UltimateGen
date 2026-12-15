package com.wickidcow.ultimategenerators;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** A limited regression guard for the English-only source and resource baseline. */
class EnglishPresentationTest {

    private static final Set<String> TEXT_EXTENSIONS = Set.of(
            "java", "yml", "yaml", "json", "properties", "lang", "txt", "xml", "md");

    @Test
    void addonSourcesAndTextResourcesUseLatinScript() throws IOException {
        Path root = Path.of("src", "main");
        assertTrue(Files.isDirectory(root), "Missing addon source directory");
        List<String> violations = new ArrayList<>();
        int scanned = 0;
        try (var paths = Files.walk(root)) {
            for (Path path : paths.filter(Files::isRegularFile).toList()) {
                String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
                int dot = name.lastIndexOf('.');
                if (dot < 0 || !TEXT_EXTENSIONS.contains(name.substring(dot + 1))) {
                    continue;
                }
                scanned++;
                List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
                for (int i = 0; i < lines.size(); i++) {
                    if (lines.get(i).codePoints().anyMatch(EnglishPresentationTest::isNonLatinLetter)) {
                        violations.add(path + ":" + (i + 1));
                    }
                }
            }
        }
        assertTrue(scanned > 0, "No text sources scanned");
        assertTrue(violations.isEmpty(), "Non-Latin letters in English-only addon files: " + violations);
    }

    @Test
    void guardAllowsEnglishAndDecorativeSymbolsButRejectsNonLatinLetters() {
        assertTrue("Ultimate Generators \u2699 \u26A1".codePoints().noneMatch(EnglishPresentationTest::isNonLatinLetter));
        assertTrue(isNonLatinLetter(0x4E2D));
        assertTrue(isNonLatinLetter(0x3042));
        assertTrue(isNonLatinLetter(0x0411));
    }

    private static boolean isNonLatinLetter(int codePoint) {
        return Character.isLetter(codePoint)
                && Character.UnicodeScript.of(codePoint) != Character.UnicodeScript.LATIN;
    }
}
