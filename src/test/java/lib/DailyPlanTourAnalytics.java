package lib;

import io.qameta.allure.Allure;
import org.junit.Assert;
import org.openqa.selenium.json.Json;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/** Arms before opening the app, captures both allowed and blocked actions in this run. */
public final class DailyPlanTourAnalytics implements AutoCloseable {
    private final Process process;
    private final Path output;
    private final BufferedReader reader;
    private final PrintWriter writer;
    private final ExecutorService io = Executors.newSingleThreadExecutor();

    public DailyPlanTourAnalytics() throws Exception {
        Platform p = Platform.getInstance(); String os = p.isAndroid() ? "android" : "ios";
        String runOutput = System.getenv("COACH_TOUR_OUTPUT");
        Path folder = Files.createTempDirectory(Paths.get(runOutput == null ? "target" : runOutput), "tour-analytics-"); output = folder.resolve("events.json");
        process = new ProcessBuilder("python3", "scripts/observe_daily_plan_tour.py", "--platform", os,
                "--device", System.getProperty(os + ".udid"), "--app", p.isAndroid() ? p.getAndroidAppPackage() : p.getIOSBundleId(),
                "--output", output.toString()).redirectError(folder.resolve("reader.log").toFile()).start();
        reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8));
        writer = new PrintWriter(process.getOutputStream(), true);
        try { Assert.assertEquals("Analytics capture did not arm", "READY", line()); }
        catch (Throwable failure) { close(); throw failure; }
    }

    private String line() throws Exception { return io.submit(() -> reader.readLine()).get(45, TimeUnit.SECONDS); }
    public void mark(String label) throws Exception { writer.println(label); Assert.assertEquals("Analytics boundary was not recorded", "MARKED", line()); }

    @SuppressWarnings("unchecked")
    private Map<String, Object> finishCapture() throws Exception {
        writer.println("FINISH");
        Assert.assertTrue("Analytics collector did not finish", process.waitFor(45, TimeUnit.SECONDS));
        Assert.assertEquals("Analytics collector failed; see " + output, 0, process.exitValue());
        try (InputStream data = Files.newInputStream(output)) { Allure.addAttachment("Fresh tour event sequence", "application/json", data, "json"); }
        return new Json().toType(new String(Files.readAllBytes(output), StandardCharsets.UTF_8), Map.class);
    }

    public void assertFirstVideo(DailyPlanTourEvidence before) throws Exception {
        before.assertFirstVideoOpened(finishCapture());
    }

    public void assertContract(boolean module, boolean close) throws Exception {
        assertCapturedContract(finishCapture(), module, close);
    }

    @SuppressWarnings("unchecked")
    public static void assertCapturedContract(Map<String, Object> report, boolean module, boolean close) {
        List<Map<String, Object>> events = (List<Map<String, Object>>)report.get("events");
        List<String> expected = new ArrayList<>(Arrays.asList("NavigationTourProgramSelectorHighlightShown", "NavigationTourProgramSelectorHighlightTapped",
                "NavigationTourSheetCardShown", "NavigationTourSheetCardTapped"));
        if (module) expected.addAll(Arrays.asList("NavigationTourModuleNameHighlightShown", "NavigationTourModuleNameHighlightTapped"));
        expected.addAll(Arrays.asList("NavigationTourDaysHighlightShown", "NavigationTourDaysHighlightTapped", "NavigationTourCompletionShown",
                "NavigationTourCompletionStartLesson" + (close ? "Closed" : "Tapped")));
        Set<String> documented = new HashSet<>(expected);
        documented.addAll(Arrays.asList("NavigationTourModuleNameHighlightShown", "NavigationTourModuleNameHighlightTapped",
                "NavigationTourSwitchBackHighlightShown", "NavigationTourSwitchBackHighlightTapped",
                "NavigationTourCompletionStartLessonClosed", "NavigationTourCompletionStartLessonTapped"));
        List<String> actual = new ArrayList<>();
        for (Map<String, Object> event : events) {
            String name = (String)event.get("name");
            Assert.assertFalse("Unexpected tour SwitchBack event: " + name, name.startsWith("NavigationTourSwitchBack"));
            if (documented.contains(name)) actual.add(name);
            else Assert.assertFalse("Undocumented tour appearance/action event: " + name,
                    name.startsWith("NavigationTour") && (name.endsWith("Shown") || name.endsWith("Tapped")));
        }
        // COA-9784/9830 and COA-9930 define the shown/action path, not an exhaustive
        // catalogue of SDK metadata. Preserve extra metadata in the raw attachment.
        Assert.assertEquals("Required tour events differ in names, order or multiplicity; aliases are not accepted", expected, actual);
        List<Map<String, Object>> markers = (List<Map<String, Object>>)report.get("markers");
        Assert.assertEquals("Each blocked interval needs a start/end boundary", 0, markers.size() % 2);
        for (int n = 0; n < markers.size(); n += 2) {
            long start = ((Number)markers.get(n).get("timestamp")).longValue(), end = ((Number)markers.get(n+1).get("timestamp")).longValue();
            for (Map<String, Object> event : events) {
                long at = ((Number)event.get("timestamp")).longValue(); String name = (String)event.get("name");
                Assert.assertFalse("Blocked tap emitted an action event", at >= start && at < end &&
                        (name.endsWith("Tapped") || "ProgramModalSelect".equals(name)));
            }
        }
    }

    @Override public void close() {
        if (process.isAlive()) process.destroyForcibly(); io.shutdownNow(); writer.close();
    }
}
