package tests;

import lib.*;
import lib.Platform;
import lib.ui.*;
import lib.ui.ios.ProgramCompletionPageObject;
import lib.ui.factories.DailyPlanPageObjectFactory;
import lib.ui.factories.CoachFlowPageObjectFactory;
import org.junit.*;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.openqa.selenium.*;
import org.openqa.selenium.json.Json;
import org.openqa.selenium.support.ui.WebDriverWait;
import java.time.Duration;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

@RunWith(Parameterized.class)
public class ProgramCompletionTests extends IOSPreprodTestCase {
    private final Map<String,Object> program;
    private Path folder;
    public ProgramCompletionTests(String id, Map<String,Object> program) { this.program = program; }

    @Parameterized.Parameters(name="{0}")
    @SuppressWarnings("unchecked")
    public static Collection<Object[]> programs() throws Exception {
        String path = System.getProperty("coach.completion.inventory");
        Assert.assertNotNull("Supply the current API inventory", path);
        Map<String,Object> inventory = new Json().toType(new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8), Map.class);
        Assert.assertEquals("Inventory is not a successful fixture inventory", "OK", inventory.get("result"));
        Assert.assertEquals("Wrong fixture operation", "inventory", inventory.get("operation"));
        Assert.assertEquals("Inventory belongs to another app", Platform.getInstance().getIOSBundleId(), inventory.get("bundle"));
        List<Object[]> rows = new ArrayList<>();
        String only = System.getProperty("coach.completion.program");
        Set<String> ids = new HashSet<>();
        for (Map<String,Object> p : (List<Map<String,Object>>)inventory.get("programs")) {
            Assert.assertTrue("Inventory contains a missing or duplicated program ID",
                    p.get("id") instanceof String && ids.add((String) p.get("id")));
            if (only == null || only.equals(p.get("id"))) rows.add(new Object[]{p.get("id"),p});
        }
        Assert.assertFalse("Requested program is absent from the current API inventory", rows.isEmpty());
        return rows;
    }

    @Before @Override public void setUp() throws Exception {
        Assert.assertTrue("Use iOS preprod", Platform.getInstance().isIOS()
                && Platform.getInstance().getIOSBundleId().startsWith("com.vamapps.preprod."));
        Assert.assertFalse("Use the explicit fixture reset command before running the completion test",
                Boolean.getBoolean("coach.completion.resetOnly"));
        Path output = Paths.get(System.getProperty("coach.completion.output", "target/program-completion"));
        Files.createDirectories(output);
        String id = (String) program.get("id");
        Assert.assertTrue("Invalid inventory program ID", id != null && id.matches("[a-z0-9_]{1,80}"));
        AllureReportSupport.addParameters("programId", id);
        folder = Files.createTempDirectory(output, id + "-");
        super.setUp();
        closeAndReopenCoachApplication();
    }
    @Override protected void cleanupSessionForNextTest() { }

    @Test @SuppressWarnings("unchecked")
    public void completingFinalDayActivityRetainsOrTransitionsAndSurvivesRestart() throws Throwable {
        Map<String,Object> report = new LinkedHashMap<>(program);
        report.remove("initial_daily");
        // Older saved inventories included their own expected outcome.
        report.remove("expected_program");
        report.remove("expected_day");
        report.put("bundle", Platform.getInstance().getIOSBundleId());
        report.put("status", "BLOCKED");
        List<String> issues = new ArrayList<>();
        String stage = "preparation";
        try {
            saveAccountUserData(System.getenv("COACH_PROGRAM_COMPLETION_EMAIL"),
                    System.getenv("COACH_PROGRAM_COMPLETION_UID"));
            ProgramCompletionEvidence api = new ProgramCompletionEvidence(folder);
            String id = (String)program.get("id"), total = String.valueOf(((Number)program.get("total_days")).intValue());
            Map<String,Object> before = api.call("prepare", "before", "--program", id, "--total-days", total,
                    "--inventory", System.getProperty("coach.completion.inventory"));
            String expectedProgram = (String) before.get("expected_program");
            int expectedDay = ((Number) before.get("expected_day")).intValue();
            report.put("expected_program", expectedProgram);
            report.put("expected_day", expectedDay);
            String startDate = deviceDate();
            Map<String,Object> activity = (Map<String,Object>)before.get("activity");
            report.put("activity", activity); report.put("before", before);
            closeAndReopenCoachApplication();
            new ProgramCompletionPageObject(driver).dismissOptionalPrompts();
            DailyPlanPageObject daily = DailyPlanPageObjectFactory.get(driver);
            daily.openTodayTab();
            new ProgramSwitchFeaturePageObject(driver).dismissProgramTooltipsIfPresent();
            report.put("status", "FAILED");
            assertUi(before, daily, issues, "before");
            screenshot("before");
            Assert.assertTrue("Final-day UI/API preconditions disagree: " + issues, issues.isEmpty());
            stage = "activity_ui";
            new ProgramCompletionPageObject(driver).complete(activity);
            report.put("ui_activity_finished", true);
            stage = "after_completion";
            Map<String,Object> after = api.call("observe", "after", "--expected-program",
                    expectedProgram, "--expected-day", Integer.toString(expectedDay));
            report.put("after", after);
            assertExpected(after, expectedProgram, expectedDay, issues, "after"); assertUi(after, daily, issues, "after");
            assertRetainedProgress(before, after, issues, "after");
            screenshot("after");
            stage = "cold_restart";
            closeAndReopenCoachApplication();
            new ProgramCompletionPageObject(driver).dismissOptionalPrompts();
            daily.openTodayTab();
            Map<String,Object> restarted = api.call("observe", "restart");
            report.put("restart", restarted);
            assertExpected(restarted, expectedProgram, expectedDay, issues, "restart"); assertUi(restarted, daily, issues, "restart");
            assertRetainedProgress(before, restarted, issues, "restart");
            Map<?,?> a = (Map<?,?>)after.get("daily"), r = (Map<?,?>)restarted.get("daily");
            if (!Objects.equals(a.get("section_id"),r.get("section_id"))
                    || !Objects.equals(a.get("day_in_program"),r.get("day_in_program"))) issues.add("Cold restart changed program/day");
            screenshot("restart");
            Assert.assertEquals("This same-day test crossed midnight; use the calendar scenario", startDate, deviceDate());
            stage = "backend_completion_audit";
            Map<String,Object> source = api.call("source", "source-completion", "--program", id,
                    "--total-days", total, "--activity", (String)activity.get("name"));
            report.put("backend_completion", source);
            if (!Boolean.TRUE.equals(source.get("activity_completed"))) issues.add("Backend did not retain the UI-completed activity");
            report.put("issues", issues);
            Assert.assertTrue("Final-day behavior differs: " + issues, issues.isEmpty());
            report.put("status", "PASSED");
        } catch (Throwable failure) {
            report.put("failure_stage", stage);
            report.put("error", TestData.sanitizeSensitiveData(failure.getMessage()));
            screenshot("failure");
            Files.write(folder.resolve("failure.xml"), TestData.sanitizeSensitiveData(driver.getPageSource()).getBytes(StandardCharsets.UTF_8));
            throw failure;
        } finally {
            report.put("issues", issues);
            Files.write(folder.resolve("result.json"), new Json().toJson(report).getBytes(StandardCharsets.UTF_8));
        }
    }
    @SuppressWarnings("unchecked")
    private void assertExpected(Map<String,Object> observed, String expectedProgram, int expectedDay,
                                List<String> issues, String phase) {
        Map<String,Object> s = (Map<String,Object>)observed.get("state"), d = (Map<String,Object>)observed.get("daily");
        if (!expectedProgram.equals(s.get("active"))
                || !expectedProgram.equals(d.get("section_id"))) issues.add(phase + ": expected "
                + expectedProgram + ", got active=" + s.get("active") + ", daily=" + d.get("section_id"));
        if (expectedDay != ((Number)d.get("day_in_program")).intValue())
            issues.add(phase + ": expected day " + expectedDay + ", got " + d.get("day_in_program"));
    }
    @SuppressWarnings("unchecked")
    private void assertUi(Map<String,Object> observed, DailyPlanPageObject daily, List<String> issues, String phase) {
        Map<String,Object> d = (Map<String,Object>)observed.get("daily");
        if ("after".equals(phase)) {
            long started = System.nanoTime();
            try {
                new WebDriverWait(driver, Duration.ofSeconds(20)).until(ignored -> {
                    String counter = daily.getCurrentDayLabel();
                    String absolute = "Day " + number(d.get("day_in_program"));
                    String stage = "Stage " + number(d.get("module_current_day")) + " of " + number(d.get("module_total_days"));
                    return d.get("headline").equals(daily.getActiveProgramName())
                            && (counter.equals(absolute) || counter.equals(absolute + " of " + number(d.get("total_days")))
                            || counter.equals(stage));
                });
            } catch (TimeoutException staleDailyPlan) {
                observed.put("ui_wait_timed_out", true);
            }
            observed.put("ui_wait_seconds", (System.nanoTime() - started) / 1_000_000_000.0);
        }
        String title = daily.getActiveProgramName(), label = daily.getCurrentDayLabel();
        observed.put("ui_title", title); observed.put("ui_day", label);
        // Programs with module metadata can intentionally render an absolute Day counter.
        String expected = label.startsWith("Stage ")
                ? "Stage " + number(d.get("module_current_day")) + " of " + number(d.get("module_total_days"))
                : "Day " + number(d.get("day_in_program")) + " of " + number(d.get("total_days"));
        if (!d.get("headline").equals(title)) issues.add(phase + ": UI title " + title + " differs from API " + d.get("headline"));
        if (!expected.equals(label) && !expected.split(" of ", 2)[0].equals(label))
            issues.add(phase + ": UI day " + label + " differs from API " + expected);
        List<String> matchingCards = new ArrayList<>();
        for (Map<String,Object> question : (List<Map<String,Object>>)d.get("questions")) {
            String headline = (String)question.get("headline");
            if (headline != null && !driver.findElements(By.xpath("//XCUIElementTypeOther[@name='DailyPlanItem']"
                    + "//XCUIElementTypeStaticText[@name=" + org.openqa.selenium.support.ui.Quotes.escape(headline) + "]")).isEmpty())
                matchingCards.add(headline);
        }
        observed.put("ui_matching_api_cards", matchingCards);
        if (matchingCards.isEmpty()) issues.add(phase + ": Daily Plan has no cards matching its API content");
    }
    @SuppressWarnings("unchecked")
    private void assertRetainedProgress(Map<String,Object> before, Map<String,Object> after, List<String> issues, String phase) {
        String id = (String)program.get("id");
        if (!id.equals(before.get("expected_program"))) return;
        Map<String,Object> b = new ProgramSelectionState((Map<String,Object>)before.get("state")).program(id);
        Map<String,Object> a = new ProgramSelectionState((Map<String,Object>)after.get("state")).program(id);
        if (((Number)a.get("current_program_day")).intValue() != ((Number)program.get("total_days")).intValue()
                || ((Number)a.get("progress_percent")).doubleValue() < ((Number)b.get("progress_percent")).doubleValue())
            issues.add(phase + ": final-day program progress was reset or moved beyond the last day");
    }
    private String deviceDate() {
        String time = String.valueOf(driver.executeScript("mobile: getDeviceTime", Collections.emptyMap()));
        return java.time.OffsetDateTime.parse(time).toLocalDate().toString();
    }

    private String number(Object value) { return value instanceof Number ? String.valueOf(((Number)value).intValue()) : String.valueOf(value); }
    private void screenshot(String name) throws Exception {
        Files.write(folder.resolve(name + ".png"), ((TakesScreenshot)driver).getScreenshotAs(OutputType.BYTES));
        Files.write(folder.resolve(name + ".xml"), TestData.sanitizeSensitiveData(driver.getPageSource()).getBytes(StandardCharsets.UTF_8));
    }
}
