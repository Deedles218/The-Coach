package lib;

import io.qameta.allure.Allure;
import org.junit.Assert;
import org.openqa.selenium.json.Json;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** A fresh GET oracle for the currently leased device/account, never a saved baseline. */
public final class DailyPlanTourEvidence {
    public final boolean eligible, enabled;
    public final ProgramSelectionState state;
    private final Map<String, Object> raw;

    @SuppressWarnings("unchecked")
    public DailyPlanTourEvidence(Map<String, Object> raw) {
        this.raw = raw;
        Assert.assertTrue("Missing backend eligibility", raw.get("eligible") instanceof Boolean);
        Map<String, Object> config = (Map<String, Object>)raw.get("config");
        Assert.assertNotNull("Missing activated tour config", config);
        Assert.assertTrue("Missing activated tour flag", config.get("enabled") instanceof Boolean);
        eligible = (Boolean)raw.get("eligible"); enabled = (Boolean)config.get("enabled");
        state = new ProgramSelectionState((Map<String, Object>)raw.get("state"));
    }

    @SuppressWarnings("unchecked")
    public static DailyPlanTourEvidence read() throws Exception {
        Platform platform = Platform.getInstance();
        String os = platform.isAndroid() ? "android" : "ios";
        String device = System.getProperty(os + ".udid");
        Assert.assertNotNull("Set the explicitly leased device UDID", device);
        String runOutput = System.getenv("COACH_TOUR_OUTPUT");
        Path folder = Files.createTempDirectory(Paths.get(runOutput == null ? "target" : runOutput), "tour-api-");
        Path output = folder.resolve("state.json");
        Process process = new ProcessBuilder("python3", "scripts/read_daily_plan_tour.py", "--platform", os,
                "--device", device, "--app", platform.isAndroid() ? platform.getAndroidAppPackage() : platform.getIOSBundleId(),
                "--output", output.toString()).redirectErrorStream(true).redirectOutput(folder.resolve("reader.log").toFile()).start();
        try {
            Assert.assertTrue("Tour API reader timed out; see " + folder, process.waitFor(120, TimeUnit.SECONDS));
            Assert.assertEquals("Tour API precondition failed; see " + folder, 0, process.exitValue());
            try (java.io.InputStream data = Files.newInputStream(output)) {
                Allure.addAttachment("Fresh tour eligibility and program state", "application/json", data, "json");
            }
            return new DailyPlanTourEvidence(new Json().toType(new String(Files.readAllBytes(output), StandardCharsets.UTF_8), Map.class));
        } finally { if (process.isAlive()) process.destroyForcibly(); }
    }

    public void assertSameProgress(DailyPlanTourEvidence before) {
        Assert.assertEquals("Activated tour group changed during the run", before.enabled, enabled);
        Assert.assertEquals("Tour changed account", before.raw.get("identity"), raw.get("identity"));
        state.assertSameRoles(before.state); state.assertSameProgress(before.state); state.assertActive(before.state.active());
        Assert.assertEquals("Tour changed completion achievements", before.state.raw().get("achievements"), state.raw().get("achievements"));
        Assert.assertNotNull("Active Daily Plan oracle is absent", raw.get("daily"));
        Assert.assertEquals("Tour changed activities, completion or unlock state", before.raw.get("daily"), raw.get("daily"));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> firstContent() {
        Map<String, Object> daily = (Map<String, Object>)raw.get("daily");
        Assert.assertNotNull("Missing active Daily Plan", daily);
        Map<String, Object> first = (Map<String, Object>)daily.get("first_content");
        Assert.assertNotNull("Read the first content type before opening its CTA", first);
        Assert.assertTrue("Review the first content tracking contract", first.get("backend_tracked") instanceof Boolean);
        Assert.assertTrue("Unsupported first content type", Arrays.asList("coach_lesson", "coach_video").contains(first.get("kind")));
        return first;
    }

    public void assertFirstContentSupported() { firstContent(); }

    public boolean firstContentIsVideo() { return "coach_video".equals(firstContent().get("kind")); }

    public void assertEligibilityAfterOpeningFirstContent(DailyPlanTourEvidence before) {
        // COA-9830 comment 52354: only backend-tracked openings revoke this flag.
        // Android's client intro video has no top-level backend lesson_id.
        if ((Boolean)before.firstContent().get("backend_tracked"))
            Assert.assertFalse("Opening a backend lesson must revoke tour eligibility", eligible);
    }

    @SuppressWarnings("unchecked")
    public void assertFirstVideoOpened(Map<String, Object> capture) {
        Map<String, Object> first = firstContent();
        Assert.assertEquals("The SDK identity check requires the first video", "coach_video", first.get("kind"));
        String target = (String)first.get("target_sha256");
        Assert.assertTrue("First video content ID is absent", target != null && target.matches("[a-f0-9]{64}"));
        List<Map<String, Object>> events = (List<Map<String, Object>>)capture.get("events");
        String lesson = (String)first.get("lesson_id_sha256");
        Assert.assertTrue("First video lesson ID is absent", lesson != null && lesson.matches("[a-f0-9]{64}"));
        boolean matchedItem = false, matchedLesson = false;
        for (Map<String, Object> event : events) {
            if ("ProgramVideoPlay".equals(event.get("name"))) {
                Assert.assertEquals("CTA opened a different video item", target, event.get("content_id_sha256")); matchedItem = true;
            }
            if ("LessonOpen".equals(event.get("name"))) {
                Assert.assertEquals("CTA opened a different video lesson", lesson, event.get("lesson_id_sha256")); matchedLesson = true;
            }
        }
        Assert.assertTrue("No fresh first-video item/lesson identity pair was captured", matchedItem && matchedLesson);
    }

    public void assertBuild(String version, String build) {
        Map<?, ?> installed = (Map<?, ?>)raw.get("build");
        Assert.assertEquals("Another app version is installed", version, installed.get("version"));
        Assert.assertEquals("Another app build is installed", build, installed.get("build"));
    }
}
