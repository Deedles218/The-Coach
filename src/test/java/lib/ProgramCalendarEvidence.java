package lib;

import io.qameta.allure.Allure;
import org.junit.Assert;
import org.openqa.selenium.json.Json;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/** Reads the default Today response created by the current physical iPhone launch. */
public final class ProgramCalendarEvidence {
    private ProgramCalendarEvidence() { }

    public static Map<String, Object> read(long launchBoundary) throws Exception {
        Platform platform = Platform.getInstance();
        Assert.assertTrue("Calendar evidence requires an installed preprod iOS app",
                platform.isIOS() && platform.isTestFlightAttachConfigured()
                        && platform.getIOSBundleId().startsWith("com.vamapps.preprod."));
        String device = System.getProperty("ios.udid", System.getenv("IOS_UDID"));
        String build = System.getProperty("coach.calendar.build");
        Assert.assertNotNull("Supply the explicit physical iPhone UDID", device);
        Assert.assertTrue("Supply the reviewed TestFlight build as coach.calendar.build",
                build != null && build.matches("[0-9]+"));
        Files.createDirectories(Paths.get("target"));
        Path folder = Files.createTempDirectory(Paths.get("target"), "program-calendar-");
        Path result = folder.resolve("calendar.json"), log = folder.resolve("reader.log");
        Process reader = new ProcessBuilder("python3", "scripts/read_program_calendar.py",
                "--device", device, "--bundle", platform.getIOSBundleId(),
                "--not-before-ms", Long.toString(launchBoundary), "--expected-build", build,
                "--output", result.toString()).redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try {
            Assert.assertTrue("Native calendar reader timed out; see " + log,
                    reader.waitFor(60, TimeUnit.SECONDS));
            Allure.addAttachment("Native calendar reader", new String(Files.readAllBytes(log), StandardCharsets.UTF_8));
            Assert.assertEquals("No verified current native calendar response; see " + log, 0, reader.exitValue());
            String json = new String(Files.readAllBytes(result), StandardCharsets.UTF_8);
            Allure.addAttachment("Native calendar response", "application/json", json, "json");
            return new Json().toType(json, Map.class);
        } finally {
            if (reader.isAlive()) reader.destroyForcibly();
        }
    }
}
