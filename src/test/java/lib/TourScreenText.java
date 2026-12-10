package lib;

import org.junit.Assert;
import org.openqa.selenium.json.Json;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Android tour popovers are drawn outside UIA. Reuse the existing macOS Vision reader. */
public final class TourScreenText {
    private final List<Map<String, Object>> lines;

    public TourScreenText(List<Map<String, Object>> lines) { this.lines = lines; }

    @SuppressWarnings("unchecked")
    public static TourScreenText read(byte[] png) throws Exception {
        Path folder = Files.createTempDirectory(Paths.get("target"), "tour-ocr-");
        try {
            Path screenshot = folder.resolve("screen.png"), result = folder.resolve("text.json");
            Files.write(screenshot, png);
            Process process = new ProcessBuilder("swift", "scripts/read_android_questionnaire_text.swift", screenshot.toString())
                    .redirectOutput(result.toFile()).redirectError(folder.resolve("error.log").toFile()).start();
            try {
                Assert.assertTrue("Android tour OCR timed out", process.waitFor(20, TimeUnit.SECONDS));
                Assert.assertEquals("Android tour OCR failed; macOS Vision is required", 0, process.exitValue());
                return new TourScreenText(new Json().toType(new String(Files.readAllBytes(result), StandardCharsets.UTF_8), List.class));
            } finally { if (process.isAlive()) process.destroyForcibly(); }
        } finally {
            for (String name : Arrays.asList("screen.png", "text.json", "error.log")) Files.deleteIfExists(folder.resolve(name));
            Files.deleteIfExists(folder);
        }
    }

    public static String normalize(String value) {
        return value.replace('\u2019', '\'').replace('\u00a0', ' ').replaceAll("\\s+", " ").trim().toLowerCase(Locale.ROOT)
                .replaceAll("\\b([123])\\s*of\\s*3\\b", "$1 of 3");
    }

    public boolean contains(String expected) {
        StringBuilder text = new StringBuilder();
        for (Map<String, Object> line : lines) text.append(line.get("text")).append(' ');
        return normalize(text.toString()).contains(normalize(expected));
    }

    public Map<String, Object> uniqueLine(String expected) {
        List<Map<String, Object>> matches = new ArrayList<>();
        for (Map<String, Object> line : lines)
            if (normalize(expected).equals(normalize((String) line.get("text")))) matches.add(line);
        Assert.assertEquals("Expected one OCR tap target: " + expected, 1, matches.size());
        return matches.get(0);
    }
}
