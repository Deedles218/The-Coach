package tests;

import io.qameta.allure.*;
import lib.*;
import lib.ui.OnboardingPageObject;
import lib.ui.factories.OnboardingPageObjectFactory;
import lib.ui.ios.IOSMyProgramsPageObject;
import lib.ui.ios.iOSKegelCustomizationPageObject;
import org.junit.*;
import java.nio.file.*;
import java.util.*;

@Epic("COA-9583 Program activation")
@Feature("Real calendar rollover on iOS")
public class IOSProgramCalendarScenarios extends IOSPreprodTestCase {
    private IOSMyProgramsPageObject today;
    private iOSKegelCustomizationPageObject practice;

    @Before @Override public void setUp() throws Exception {
        requireIOSPlatform();
        Assert.assertTrue("Attach to the reviewed TestFlight installation without reset",
                Platform.getInstance().isTestFlightAttachConfigured());
        PreparedMobileProfile.assertPreservationAllowed();
        super.setUp();
        Assert.assertEquals("Bind this prepared calendar profile to COA-9583",
                "COA-9583", System.getenv("COACH_PROGRAM_SELECTION_CASE"));
        String uid = System.getenv("COACH_PROGRAM_SELECTION_UID");
        Assert.assertTrue("A dedicated calendar profile UID is required",
                uid != null && uid.matches("[A-Za-z0-9_-]{20,128}"));
        // Verify locally before launching; an overnight SDK token may need
        // the app's normal cold start before an authenticated API observation.
        Assert.assertTrue("Current installation differs from the prepared calendar profile",
                uid.equals(SimulatorTestIdentity.currentUid()));
        today = new IOSMyProgramsPageObject(driver);
        practice = new iOSKegelCustomizationPageObject(driver);
    }

    @Override protected void cleanupSessionForNextTest() {
        // The account and progress must survive until the next calendar phase.
        if (today != null) today.returnToToday();
    }

    @Test public void recordPostponedPracticeBeforeCalendarDay() throws Exception {
        String id = required("coach.calendar.actionId");
        ProgramCalendarState state = observe();
        state.assertPostponedReady(id);
        String section = ((String) state.question(id).get("section")).toUpperCase(Locale.ROOT);
        String title = (String) state.question(id).get("headline");
        if ("TO CATCH-UP".equals(section)) practice.assertExactCatchUp(title);
        else practice.assertIncompletePracticeStillDisplayed(title);
        practice.assertExactPracticePostponed(section, title);
        state.saveNew(checkpoint(), "postponed", id);
        practice.returnToDayHeader();
    }

    @Test public void verifyPostponedPracticeAfterCalendarDay() throws Exception {
        ProgramCalendarState before = ProgramCalendarState.load(checkpoint());
        ProgramCalendarState after = observe();
        after.assertPostponedArrived(before);
        String title = (String) after.question(before.actionId()).get("headline");
        practice.assertExactCatchUp(title);
        ProgramCalendarState cold = observe();
        cold.assertPostponedArrived(before);
        practice.assertExactCatchUp(title);
    }

    @Test public void postponeCatchUpAgain() throws Exception {
        ProgramCalendarState before = ProgramCalendarState.load(checkpoint());
        ProgramCalendarState after = observe();
        after.assertPostponedArrived(before);
        String title = (String) after.question(before.actionId()).get("headline");
        practice.postponeExactCatchUp(title);
        ProgramCalendarState cold = observe();
        cold.selection().assertActive(after.program());
        cold.selection().assertSameRoles(after.selection());
        cold.selection().assertSameProgress(after.selection());
        Assert.assertEquals("Repeat postponement changed the current day", after.day(), cold.day());
        cold.assertPostponedPractice(before.actionId());
        practice.assertExactCatchUp(title);
        practice.assertExactPracticePostponed("TO CATCH-UP", title);
    }

    @Test public void recordCompletedProgramBeforeCalendarDay() throws Exception {
        ProgramCalendarState state = observe();
        state.saveNew(checkpoint(), "completion", null);
    }

    @Test public void verifyCompletedProgramAfterCalendarDay() throws Exception {
        ProgramCalendarState before = ProgramCalendarState.load(checkpoint());
        ProgramCalendarState after = observe();
        String keepHardPolicy = System.getProperty("coach.calendar.keepHardContinuation");
        after.assertCompletionAfterCalendar(before, keepHardPolicy);
        ProgramCalendarState cold = observe();
        cold.assertCompletionAfterCalendar(before, keepHardPolicy);
        cold.selection().assertSameRoles(after.selection());
        cold.selection().assertSameProgress(after.selection());
        today.openProgramSelector();
        today.assertActiveProgramMarked((String) cold.selection().program(cold.program()).get("title"));
        today.closeProgramSelector();
    }

    private ProgramCalendarState observe() throws Exception {
        long boundary = System.currentTimeMillis();
        closeAndReopenCoachApplication();
        OnboardingPageObject onboarding = OnboardingPageObjectFactory.get(driver);
        onboarding.closePaywallsAndPopups();
        onboarding.waitForToday();
        today.openTodayTab();
        today.getFirstDailyContentTitle();
        Map<String, Object> observation = ProgramCalendarEvidence.read(boundary);
        ProgramSelectionState selection = new ProgramSelectionState((Map<String, Object>) observation.get("selection"));
        Map<String, Object> content = (Map<String, Object>) observation.get("content");
        String deviceTime = String.valueOf(driver.executeScript("mobile: getDeviceTime", Collections.emptyMap()));
        ProgramCalendarState state = ProgramCalendarState.capture(System.getenv("COACH_PROGRAM_SELECTION_UID"),
                Platform.getInstance().getIOSBundleId(), deviceTime, content, selection);
        today.assertCurrentDailyContent(content, selection.active());
        saveAccountUserData(System.getenv("COACH_PROGRAM_SELECTION_EMAIL"),
                System.getenv("COACH_PROGRAM_SELECTION_UID"));
        Allure.addAttachment("Calendar observation", "application/json",
                new org.openqa.selenium.json.Json().toJson(state.raw()), "json");
        return state;
    }

    private Path checkpoint() { return Paths.get(required("coach.calendar.checkpoint")); }
    private String required(String key) {
        String value = System.getProperty(key);
        Assert.assertTrue("Supply the prepared calendar fixture: " + key, value != null && !value.trim().isEmpty());
        return value;
    }
}
