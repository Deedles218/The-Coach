package tests;

import lib.MobileCaseFixture;
import lib.TourScreenText;
import lib.DailyPlanTourEvidence;
import lib.DailyPlanTourAnalytics;
import lib.ui.DailyPlanTourPageObject;
import org.junit.*;
import org.openqa.selenium.*;
import org.openqa.selenium.interactions.Sequence;
import org.openqa.selenium.json.Json;
import org.openqa.selenium.remote.*;
import org.w3c.dom.*;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import static lib.ui.DailyPlanTourPageObject.Stage.*;

/** Replay the redacted native/OCR evidence from Him #3651 and Android 1.46.3 (363). */
public class DailyPlanTourContractUnitTests {
    private String previous;
    private final Path root = Paths.get("src/test/resources/daily-plan-tour/contracts");
    @Before public void ios() { previous = System.getProperty("platform"); System.setProperty("platform", "ios"); }
    @After public void restore() { if (previous == null) System.clearProperty("platform"); else System.setProperty("platform", previous); }

    private MobileCaseFixture fixture(boolean modules) {
        Properties p = new Properties(); p.setProperty("COA-9919.program", "Last Longer");
        p.setProperty("COA-9919.module.step", String.valueOf(modules));
        return new MobileCaseFixture(p, "COA-9919");
    }
    private DailyPlanTourPageObject page(String screen) throws Exception {
        return new DailyPlanTourPageObject(new NativeDriver(root.resolve(screen + ".xml")), fixture(true));
    }

    @Test public void eachObservedIOSScreenHasExactlyItsOwnTourStep() throws Exception {
        String[] files = {"ios-first", "ios-programs", "ios-module", "ios-days", "ios-completion"};
        DailyPlanTourPageObject.Stage[] stages = {FIRST, PROGRAMS, MODULE, DAYS, COMPLETION};
        for (int i = 0; i < files.length; i++) {
            DailyPlanTourPageObject page = page(files[i]);
            page.assertStage(stages[i]);
            for (DailyPlanTourPageObject.Stage other : stages) if (other != stages[i]) Assert.assertFalse(page.shown(other));
        }
    }
    @Test public void skippedFirstStepIsNotAcceptedAsAValidFirstShow() throws Exception {
        DailyPlanTourPageObject page = page("ios-days");
        Assert.assertFalse("COA-9946 must not be mistaken for FIRST", page.shown(FIRST)); Assert.assertTrue(page.shown(DAYS));
    }
    @Test public void selectorTitleAndChevronUseDifferentObservedHitAreas() throws Exception {
        NativeDriver driver = new NativeDriver(root.resolve("ios-first.xml"));
        DailyPlanTourPageObject page = new DailyPlanTourPageObject(driver, fixture(true));
        page.tapUnderlying(page.programTarget()); int nameX = driver.lastX;
        page.tapUnderlying(page.programTarget() + "/following-sibling::XCUIElementTypeImage");
        Assert.assertTrue("The arrow test must not retap the title", driver.lastX > nameX); Assert.assertEquals(68, driver.lastY);
    }
    @Test public void iosFirstBackgroundTapUsesEmptyMarginInsteadOfTheExploreControl() throws Exception {
        NativeDriver driver = new NativeDriver(root.resolve("ios-first.xml"));
        DailyPlanTourPageObject page = new DailyPlanTourPageObject(driver, fixture(true));
        page.tapBackground(FIRST);
        Assert.assertEquals("Background check looked up an underlying control", 0, driver.findCalls);
        Assert.assertTrue(driver.lastX > 400 && driver.lastX < 414);
        Assert.assertTrue(driver.lastY > 300 && driver.lastY < 600);
    }
    @Test public void aCombinedIOSHeadingAndDescriptionStillMatchesBothTexts() throws Exception {
        page("ios-programs").assertStage(PROGRAMS);
    }
    @Test public void iosStartupPreparationPreservesEveryExistingHintAndDoesNothingOnAndroid() throws Exception {
        for (String screen : Arrays.asList("ios-first", "ios-programs", "ios-days")) {
            NativeDriver driver = new NativeDriver(root.resolve(screen + ".xml"));
            DailyPlanTourPageObject page = new DailyPlanTourPageObject(driver, fixture(true));
            page.closeIOSStartupOffersKeepingTour();
            Assert.assertTrue(page.shown(screen.equals("ios-first") ? FIRST : screen.equals("ios-programs") ? PROGRAMS : DAYS));
        }
        System.setProperty("platform", "android");
        NativeDriver driver = new NativeDriver(root.resolve("android-programs.xml"));
        new DailyPlanTourPageObject(driver, fixture(true)).closeIOSStartupOffersKeepingTour();
        Assert.assertEquals("iOS startup preparation touched Android UI", 0, driver.findCalls);
    }
    @Test public void foregroundSheetStateDoesNotRequireTheHiddenDailyHeaderOnEitherPlatform() throws Exception {
        for (String platform : Arrays.asList("ios", "android")) {
            System.setProperty("platform", platform);
            Properties p = new Properties(); p.setProperty("COA-9919.program", "Last Longer");
            p.setProperty("COA-9919.switch.program", "Sex Is a Skill");
            DailyPlanTourPageObject sheet = new DailyPlanTourPageObject(new NativeDriver(root.resolve(platform + "-programs.xml")),
                    new MobileCaseFixture(p, "COA-9919"));
            List<String> rows = sheet.blockedState(PROGRAMS);
            Assert.assertTrue(rows.contains("Last Longer")); Assert.assertTrue(rows.contains("Sex Is a Skill"));
            Assert.assertTrue(rows.contains("MAIN JOURNEY"));
        }
    }
    @Test public void accountWalkthroughPreparationPreservesEveryNavigationTourStep() throws Exception {
        String[] screens = {"ios-first", "ios-programs", "ios-module", "ios-days", "ios-completion"};
        DailyPlanTourPageObject.Stage[] stages = {FIRST, PROGRAMS, MODULE, DAYS, COMPLETION};
        for (int i = 0; i < screens.length; i++) {
            NativeDriver driver = new NativeDriver(root.resolve(screens[i] + ".xml"));
            new lib.ui.ios.iOSCoachFlowPageObject(driver).dismissAccountWalkthroughIfPresent();
            Assert.assertTrue(new DailyPlanTourPageObject(driver, fixture(true)).shown(stages[i]));
        }
    }
    @Test public void herProgramWithoutModulesRetainsItsObservedProgramAndDay() throws Exception {
        Properties p = new Properties(); p.setProperty("COA-9919.program", "Path to Desire");
        p.setProperty("COA-9919.day", "Day 1 of 35"); p.setProperty("COA-9919.module.step", "false");
        DailyPlanTourPageObject page = new DailyPlanTourPageObject(new NativeDriver(root.resolve("ios-her-header.xml")), new MobileCaseFixture(p, "COA-9919"));
        Assert.assertEquals(Arrays.asList("Path to Desire", "Day 1 of 35"), page.dailyState());
    }
    @Test @SuppressWarnings("unchecked") public void androidOCRHandlesObservedMultilineBodyAndCompactCounter() throws Exception {
        TourScreenText screen = new TourScreenText(new Json().toType(new String(Files.readAllBytes(root.resolve("android-first-ocr.json")), StandardCharsets.UTF_8), List.class));
        Assert.assertTrue(screen.contains("Tap your program")); Assert.assertTrue(screen.contains("You can switch between your programs anytime."));
        Assert.assertTrue(screen.contains("1 of 3")); Assert.assertNotNull(screen.uniqueLine("OPEN"));
        Assert.assertFalse(screen.contains("Your programs live here"));
    }
    @Test public void ambiguousOCRActionFailsInsteadOfTappingAnotherControl() {
        Map<String, Object> line = new HashMap<>(); line.put("text", "GOT IT");
        try { new TourScreenText(Arrays.asList(line, line)).uniqueLine("GOT IT"); Assert.fail("Ambiguous tap accepted"); }
        catch (AssertionError expected) { Assert.assertTrue(expected.getMessage().contains("one OCR tap target")); }
    }

    @SuppressWarnings("unchecked") private Map<String, Object> baseline() {
        return new Json().toType("{\"identity\":\"fixture-account\",\"eligible\":true,\"config\":{\"enabled\":true},"
                + "\"state\":{\"main\":{\"program_id\":\"a\",\"membership_status\":\"main_journey\",\"is_active\":true,"
                + "\"status\":\"in_progress\",\"current_module_name\":\"Module 1\",\"current_stage\":1,\"total_stages\":7,\"progress_percent\":0},"
                + "\"secondary\":[],\"active\":\"a\",\"achievements\":{\"lessons_completed\":0}},"
                + "\"daily\":{\"questions\":[{\"name\":\"First lesson\",\"completed\":false}],\"last_available_day\":1}}", Map.class);
    }
    @Test public void eligibilityMayChangeWithoutCompletingALesson() {
        Map<String, Object> after = baseline(); after.put("eligible", false);
        new DailyPlanTourEvidence(after).assertSameProgress(new DailyPlanTourEvidence(baseline()));
    }
    @Test public void remoteConfigDriftIsNotAcceptedAsAStableTourRun() {
        Map<String, Object> after = baseline(); after.put("config", Collections.singletonMap("enabled", false));
        try { new DailyPlanTourEvidence(after).assertSameProgress(new DailyPlanTourEvidence(baseline())); Assert.fail("Config drift accepted"); }
        catch (AssertionError expected) { Assert.assertTrue(expected.getMessage().contains("group changed")); }
    }
    @Test @SuppressWarnings("unchecked") public void unchangedPercentageCannotHideACompletedActivity() {
        Map<String, Object> after = baseline();
        Map<String, Object> daily = (Map<String, Object>)after.get("daily");
        ((List<Map<String, Object>>)daily.get("questions")).get(0).put("completed", true);
        try { new DailyPlanTourEvidence(after).assertSameProgress(new DailyPlanTourEvidence(baseline())); Assert.fail("Completion was hidden by unchanged percentage"); }
        catch (AssertionError expected) { Assert.assertTrue(expected.getMessage().contains("completion or unlock")); }
    }
    @Test @SuppressWarnings("unchecked") public void openingATourMustNotUnlockTheNextDay() {
        Map<String, Object> after = baseline(); ((Map<String, Object>)after.get("daily")).put("last_available_day", 2);
        try { new DailyPlanTourEvidence(after).assertSameProgress(new DailyPlanTourEvidence(baseline())); Assert.fail("Unlock was hidden by unchanged percentage"); }
        catch (AssertionError expected) { Assert.assertTrue(expected.getMessage().contains("completion or unlock")); }
    }

    @SuppressWarnings("unchecked") private Map<String, Object> analyticsFixture(String variant) throws Exception {
        Map<String, Object> fixtures = new Json().toType(new String(Files.readAllBytes(root.resolve("ios-navigation-events.json")), StandardCharsets.UTF_8), Map.class);
        return (Map<String, Object>)fixtures.get(variant);
    }

    @Test public void requiredAnalyticsPathsAcceptExtraMetadataWithoutLosingTheRawTrace() throws Exception {
        for (String variant : Arrays.asList("him", "her")) {
            Map<String, Object> trace = analyticsFixture(variant);
            String original = new Json().toJson(trace);
            DailyPlanTourAnalytics.assertCapturedContract(trace, variant.equals("him"), true);
            Assert.assertEquals("Contract validation must retain extra SDK evidence", original, new Json().toJson(trace));
        }
    }

    @Test @SuppressWarnings("unchecked") public void missingDuplicateOutOfOrderAndWrongBranchEventsStillFail() throws Exception {
        for (String variant : Arrays.asList("him", "her")) for (String mutation : Arrays.asList("missing", "duplicate", "order", "switch", "switch-metadata", "opposite", "unknown-action", "alias")) {
            Map<String, Object> trace = analyticsFixture(variant);
            List<Map<String, Object>> events = (List<Map<String, Object>>)trace.get("events");
            if (mutation.equals("missing")) events.remove(0);
            if (mutation.equals("duplicate")) events.add(0, new HashMap<>(events.get(0)));
            if (mutation.equals("order")) Collections.swap(events, 0, 1);
            if (mutation.equals("alias")) events.get(0).put("name", "ToolTipDailyTourSelectorShown");
            if (mutation.equals("switch") || mutation.equals("switch-metadata") || mutation.equals("opposite") || mutation.equals("unknown-action")) {
                Map<String, Object> extra = new HashMap<>(); extra.put("timestamp", 999999);
                extra.put("name", mutation.equals("switch") ? "NavigationTourSwitchBackHighlightShown"
                        : mutation.equals("switch-metadata") ? "NavigationTourSwitchBackClosed"
                        : mutation.equals("opposite") ? "NavigationTourCompletionStartLessonTapped" : "NavigationTourUndocumentedTapped");
                events.add(extra);
            }
            try { DailyPlanTourAnalytics.assertCapturedContract(trace, variant.equals("him"), true); Assert.fail("Accepted " + variant + "/" + mutation); }
            catch (AssertionError expected) { Assert.assertTrue(expected.getMessage().contains("tour")); }
        }
    }

    @Test @SuppressWarnings("unchecked") public void blockedSuccessfulActionsAreCheckedEvenWhenExtraMetadataExists() throws Exception {
        for (String variant : Arrays.asList("him", "her")) for (String action : Arrays.asList("ProgramModalSelect", "NavigationTourSheetCardTapped")) {
            Map<String, Object> trace = analyticsFixture(variant);
            List<Map<String, Object>> events = (List<Map<String, Object>>)trace.get("events");
            List<Map<String, Object>> markers = (List<Map<String, Object>>)trace.get("markers");
            long at = ((Number)markers.get(0).get("timestamp")).longValue();
            if (action.equals("ProgramModalSelect")) {
                Map<String, Object> event = new HashMap<>(); event.put("name", action); event.put("timestamp", at); events.add(event);
            } else for (Map<String, Object> event : events) if (action.equals(event.get("name"))) event.put("timestamp", at);
            try { DailyPlanTourAnalytics.assertCapturedContract(trace, variant.equals("him"), true); Assert.fail("Blocked action was accepted"); }
            catch (AssertionError expected) { Assert.assertTrue(expected.getMessage().contains("Blocked tap")); }
        }
    }

    @Test @SuppressWarnings("unchecked") public void firstContentTrackingDoesNotConfuseClientVideoWithBackendLesson() {
        for (String kind : Arrays.asList("coach_video", "coach_lesson")) {
            Map<String, Object> data = baseline(); Map<String, Object> first = new HashMap<>();
            first.put("kind", kind); first.put("backend_tracked", kind.equals("coach_lesson"));
            ((Map<String, Object>)data.get("daily")).put("first_content", first);
            DailyPlanTourEvidence before = new DailyPlanTourEvidence(data);
            if (kind.equals("coach_video")) before.assertEligibilityAfterOpeningFirstContent(before);
            else {
                try { before.assertEligibilityAfterOpeningFirstContent(before); Assert.fail("Tracked lesson kept eligibility"); }
                catch (AssertionError expected) { Assert.assertTrue(expected.getMessage().contains("backend lesson")); }
                data.put("eligible", false); new DailyPlanTourEvidence(data).assertEligibilityAfterOpeningFirstContent(before);
            }
        }
    }

    @Test @SuppressWarnings("unchecked") public void firstVideoRequiresItsExactFreshContentIdentity() {
        Map<String, Object> data = baseline(); Map<String, Object> first = new HashMap<>();
        String target = String.join("", Collections.nCopies(64, "a"));
        first.put("kind", "coach_video"); first.put("backend_tracked", false); first.put("target_sha256", target); first.put("lesson_id_sha256", target);
        ((Map<String, Object>)data.get("daily")).put("first_content", first);
        DailyPlanTourEvidence before = new DailyPlanTourEvidence(data);
        Map<String, Object> event = new HashMap<>(); event.put("name", "ProgramVideoPlay"); event.put("content_id_sha256", target);
        Map<String, Object> lesson = new HashMap<>(); lesson.put("name", "LessonOpen"); lesson.put("lesson_id_sha256", target);
        Map<String, Object> trace = new HashMap<>(); trace.put("events", Arrays.asList(event, lesson));
        before.assertFirstVideoOpened(trace);
        trace.put("events", Collections.singletonList(event));
        try { before.assertFirstVideoOpened(trace); Assert.fail("Missing video lesson identity was accepted"); }
        catch (AssertionError expected) { Assert.assertTrue(expected.getMessage().contains("No fresh")); }
        trace.put("events", Arrays.asList(event, lesson));
        lesson.put("lesson_id_sha256", String.join("", Collections.nCopies(64, "b")));
        try { before.assertFirstVideoOpened(trace); Assert.fail("Different nested video lesson was accepted"); }
        catch (AssertionError expected) { Assert.assertTrue(expected.getMessage().contains("different video lesson")); }
        lesson.put("lesson_id_sha256", target);
        event.put("content_id_sha256", String.join("", Collections.nCopies(64, "b")));
        try { before.assertFirstVideoOpened(trace); Assert.fail("A different video was accepted"); }
        catch (AssertionError expected) { Assert.assertTrue(expected.getMessage().contains("different video")); }
        trace.put("events", Collections.emptyList());
        try { before.assertFirstVideoOpened(trace); Assert.fail("Missing video event was accepted"); }
        catch (AssertionError expected) { Assert.assertTrue(expected.getMessage().contains("No fresh")); }
    }

    @Test @SuppressWarnings("unchecked") public void onlyTheCtaRequiresAReviewedFirstContentContract() {
        Map<String, Object> data = baseline(); Map<String, Object> first = new HashMap<>();
        first.put("kind", "unreviewed"); first.put("backend_tracked", null);
        ((Map<String, Object>)data.get("daily")).put("first_content", first);
        DailyPlanTourEvidence evidence = new DailyPlanTourEvidence(data);
        evidence.assertSameProgress(evidence);
        try { evidence.assertFirstContentSupported(); Assert.fail("An unreviewed CTA content type was accepted"); }
        catch (AssertionError expected) { Assert.assertTrue(expected.getMessage().contains("tracking contract")); }
    }

    private static final class NativeDriver extends RemoteWebDriver {
        private final Document xml;
        int lastX, lastY, findCalls;
        NativeDriver(Path path) throws Exception { xml = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(path.toFile()); }
        @Override public List<WebElement> findElements(By by) {
            findCalls++;
            try {
                String expression = by.toString();
                if (expression.startsWith("By.xpath: ")) expression = expression.substring(10);
                else if (expression.startsWith("AppiumBy.accessibilityId: ")) expression = "//*[@name='" + expression.substring(26) + "']";
                else if (expression.startsWith("By.id: ")) expression = "//*[@name='" + expression.substring(7) + "']";
                else throw new IllegalArgumentException(expression);
                NodeList nodes = (NodeList)XPathFactory.newInstance().newXPath().evaluate(expression, xml, XPathConstants.NODESET);
                List<WebElement> result = new ArrayList<>();
                for (int n = 0; n < nodes.getLength(); n++) {
                    Element e = (Element)nodes.item(n);
                    result.add(new RemoteWebElement() {
                        @Override public boolean isDisplayed() { return "true".equals(e.getAttribute("visible")); }
                        @Override public String getAttribute(String name) { return e.getAttribute(name); }
                        @Override public Rectangle getRect() { return new Rectangle(Integer.parseInt(e.getAttribute("x")), Integer.parseInt(e.getAttribute("y")), Integer.parseInt(e.getAttribute("height")), Integer.parseInt(e.getAttribute("width"))); }
                    });
                }
                return result;
            } catch (Exception invalid) { throw new IllegalStateException(invalid); }
        }
        @Override public WebElement findElement(By by) { List<WebElement> rows = findElements(by); if (rows.isEmpty()) throw new org.openqa.selenium.NoSuchElementException(by.toString()); return rows.get(0); }
        @Override protected Response execute(String command, Map<String, ?> params) {
            Response response = new Response(); Map<String, Object> size = new HashMap<>();
            size.put("x", 0); size.put("y", 0); size.put("width", 414); size.put("height", 896); response.setValue(size); return response;
        }
        @Override @SuppressWarnings("unchecked") public void perform(Collection<Sequence> actions) {
            Map<String, Object> action = ((List<Map<String, Object>>)actions.iterator().next().encode().get("actions")).get(0);
            lastX = ((Number)action.get("x")).intValue(); lastY = ((Number)action.get("y")).intValue();
        }
    }
}
