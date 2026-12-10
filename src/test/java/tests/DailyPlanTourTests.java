package tests;

import io.qameta.allure.*;
import lib.*;
import lib.ui.*;
import org.junit.*;
import java.util.*;
import static lib.ui.DailyPlanTourPageObject.Stage.*;

/** Each method/entry/action uses an independently prepared, leased QA state. See the scoped runner. */
@Epic("Daily Plan") @Feature("COA-9830 / COA-9784 Navigation tour")
public class DailyPlanTourTests extends DailyPlanTourTestCase {
    private MobileCaseFixture fixture;
    private DailyPlanTourPageObject tour;
    private DailyPlanTourEvidence before;
    private DailyPlanTourAnalytics analytics;

    @Before @Override public void setUp() throws Exception {
        Assert.assertEquals("Use scripts/run_daily_plan_tour.py to reserve device, account and ports", "1", System.getenv("COACH_TOUR_LEASED"));
        PreparedMobileProfile.assertPreservationAllowed();
        String key = System.getProperty("coach.tour.case");
        fixture = MobileCaseFixture.load(key);
        before = DailyPlanTourEvidence.read();
        before.assertBuild(fixture.required("version"), fixture.required("build"));
        if ("COA-9930".equals(key) || ("COA-9927".equals(key) && Platform.getInstance().isAndroid() && before.firstContentIsVideo()))
            analytics = new DailyPlanTourAnalytics();
        super.setUp();
        tour = new DailyPlanTourPageObject(driver, fixture);
        if (analytics != null || Boolean.getBoolean("coach.tour.reopen")) closeAndReopenCoachApplication();
        else ((io.appium.java_client.InteractsWithApps)driver).activateApp(Platform.getInstance().isAndroid()
                ? Platform.getInstance().getAndroidAppPackage() : Platform.getInstance().getIOSBundleId());
        if (!"COA-9928".equals(key)) tour.closeIOSStartupOffersKeepingTour();
    }

    // These tests attach to prepared sessions. Never log out/reinstall/reset their account in cleanup.
    @Override protected void cleanupSessionForNextTest() { }
    @After public void closeAnalytics() { if (analytics != null) analytics.close(); }

    private void caseIs(String key) { Assert.assertEquals("Runner/case mismatch", key, System.getProperty("coach.tour.case")); }
    private boolean body() {
        String action = System.getProperty("coach.tour.action", "button");
        Assert.assertTrue("Use body or button on an independent initial state", Arrays.asList("body", "button").contains(action));
        return "body".equals(action);
    }
    private void eligible() {
        Assert.assertTrue("Prepare an eligible QA profile and the activated ON group before running", before.eligible && before.enabled);
        tour.waitFor(FIRST);
    }
    private void unchanged(List<String> ui) throws Exception {
        DailyPlanTourEvidence.read().assertSameProgress(before);
        // Modal completion replaces the underlying native tree on the reviewed builds.
        if (tour.shown(COMPLETION)) tour.closeCompletion();
        Assert.assertEquals("Tour changed program/module/day", ui, tour.dailyState());
    }
    private void blocked(DailyPlanTourPageObject.Stage stage, Runnable tap) {
        List<String> state = tour.blockedState(stage);
        tap.run(); tour.assertStage(stage);
        Assert.assertEquals("Blocked tap changed the visible program state", state, tour.blockedState(stage));
    }

    @Test @Issue("COA-9916") @Issue("COA-9946")
    public void firstShowPreservesDailyPlan() throws Exception {
        caseIs("COA-9916"); eligible();
        List<String> ui = tour.dailyState(); tour.assertStage(FIRST);
        blocked(FIRST, () -> tour.tapBackground(FIRST)); unchanged(ui);
    }

    @Test @Issue("COA-9917")
    public void ineligibleProfileDoesNotStartTour() throws Exception {
        caseIs("COA-9917"); Assert.assertTrue("Use ON to isolate the server flag", before.enabled);
        Assert.assertFalse("Prepare a profile that already opened a tracked backend item", before.eligible);
        DailyPlanPageObject today = lib.ui.factories.DailyPlanPageObjectFactory.get(driver);
        today.assertTodayTabIsSelected(); today.assertDailyLessonsAreDisplayed(); tour.assertNoTour();
        DailyPlanTourEvidence.read().assertSameProgress(before);
    }

    @Test @Issue("COA-9917")
    public void disabledOrIneligibleProfileHasNoOverlay() throws Exception {
        caseIs("COA-9917");
        Assert.assertTrue("This smoke subset needs at least one denying gate", !before.eligible || !before.enabled);
        DailyPlanPageObject today = lib.ui.factories.DailyPlanPageObjectFactory.get(driver);
        today.assertTodayTabIsSelected(); today.assertDailyLessonsAreDisplayed(); tour.assertNoTour();
        DailyPlanTourEvidence.read().assertSameProgress(before);
    }

    @Test @Issue("COA-9917")
    public void openingTrackedItemRevokesEligibilityWithoutCompletion() throws Exception {
        caseIs("COA-9917"); Assert.assertTrue("Prepare an eligible account", before.eligible);
        Assert.assertFalse("Use OFF so the item is reachable independently of finishing the tour", before.enabled);
        tour.assertNoTour();
        tour.waitForElementAndClick(fixture.selector("tracked.item"), "Prepared lesson/Kegel is absent", 15);
        tour.waitForElementVisible(fixture.selector("tracked.ready"), "Tracked item did not open", 15);
        DailyPlanTourEvidence opened = DailyPlanTourEvidence.read();
        Assert.assertFalse("Opening (without completing) a lesson/Kegel must revoke the tour", opened.eligible);
        opened.assertSameProgress(before);
        tour.waitForElementAndClick(fixture.selector("tracked.close"), "Cannot return without completing the item", 10);
        tour.waitForElementVisible(fixture.selector("daily.ready"), "Daily Plan did not return", 15);
        tour.assertNoTour();
    }

    @Test @Issue("COA-9918")
    public void offGroupRetainsOrdinaryNavigation() throws Exception {
        caseIs("COA-9918"); Assert.assertTrue("Isolate OFF with server eligibility true", before.eligible);
        Assert.assertFalse("Prepare the activated OFF group", before.enabled);
        tour.assertNoTour(); switchAndRestore(); tour.assertNoTour();
        List<String> ui = tour.dailyState();
        tour.tapUnderlying(tour.moduleTarget());
        tour.waitForElementVisible(fixture.selector("modules.ready"), "Ordinary module list did not open", 15);
        tour.waitForElementAndClick(fixture.selector("modules.close"), "Cannot return from ordinary module list", 10);
        try {
            tour.tapUnderlying(tour.dayTargets()[1]);
            tour.waitForElementVisible(fixture.selector("next.day.ready"), "Ordinary day navigation did not work", 15);
        } finally {
            tour.tapUnderlying(tour.dayTargets()[0]);
        }
        Assert.assertEquals("Ordinary navigation did not restore the source day", ui, tour.dailyState());
        DailyPlanTourEvidence.read().assertSameProgress(before);
    }

    @Test @Issue("COA-9919") @Issue("COA-9944")
    public void firstHintOpensProgramsFromEachHitArea() throws Exception {
        caseIs("COA-9919"); eligible();
        List<String> ui = tour.dailyState();
        tour.openPrograms(System.getProperty("coach.tour.entry", "button")); tour.assertStage(PROGRAMS);
        tour.waitForElementVisible(tour.otherProgramTarget(), "Prepare a second visible saved program", 10);
        DailyPlanTourEvidence.read().assertSameProgress(before);
        tour.advance(PROGRAMS, false); tour.assertStage(tour.moduleStep() ? MODULE : DAYS); unchanged(ui);
    }

    @Test @Issue("COA-9920") @Issue("COA-9945")
    public void programsBackgroundDoesNotDismissSheet() throws Exception {
        caseIs("COA-9920"); eligible(); List<String> ui = tour.dailyState(); tour.to(PROGRAMS, false);
        blocked(PROGRAMS, () -> tour.tapBackground(PROGRAMS));
        tour.advance(PROGRAMS, body()); tour.assertStage(tour.moduleStep() ? MODULE : DAYS); unchanged(ui);
    }

    @Test @Issue("COA-9921") @Issue("COA-9933")
    public void programSelectionIsBlockedDuringTour() throws Exception {
        caseIs("COA-9921"); eligible(); List<String> ui = tour.dailyState(); tour.to(PROGRAMS, false);
        blocked(PROGRAMS, () -> tour.tapUnderlying(tour.otherProgramTarget()));
        DailyPlanTourEvidence.read().assertSameProgress(before);
        tour.advance(PROGRAMS, false); tour.assertStage(tour.moduleStep() ? MODULE : DAYS); unchanged(ui);
    }

    @Test @Issue("COA-9922")
    public void repeatedOutsideTapsCannotBypassTour() throws Exception {
        caseIs("COA-9922"); eligible(); List<String> ui = tour.dailyState(); tour.to(PROGRAMS, false);
        for (int tap = 0; tap < 3; tap++) blocked(PROGRAMS, () -> tour.tapUnderlying(tour.otherProgramTarget()));
        tour.advance(PROGRAMS, body());
        if (tour.moduleStep()) {
            for (int tap = 0; tap < 3; tap++) blocked(MODULE, () -> tour.tapUnderlying(tour.moduleTarget()));
            tour.advance(MODULE, body());
        }
        for (String arrow : tour.dayTargets()) for (int tap = 0; tap < 3; tap++) blocked(DAYS, () -> tour.tapUnderlying(arrow));
        blocked(DAYS, () -> tour.tapBackground(DAYS));
        tour.advance(DAYS, body()); tour.waitFor(COMPLETION); unchanged(ui);
    }

    @Test @Issue("COA-9923")
    public void ordinarySwitchingWorksAfterTour() throws Exception {
        caseIs("COA-9923"); eligible(); tour.to(COMPLETION, false); tour.closeCompletion(); switchAndRestore();
    }

    private void switchAndRestore() throws Exception {
        boolean android = Platform.getInstance().isAndroid();
        String destination = fixture.required("switch.program"), original = fixture.required("program");
        String flag = fixture.required("switch.confirmation");
        Assert.assertTrue("Review ordinary first-switch confirmation", "true".equals(flag) || "false".equals(flag));
        boolean confirmation = Boolean.parseBoolean(flag);
        RestoringTestAction.run(() -> {
            if (android) tour.switchAndroidProgram(destination, confirmation);
            else tour.switchIOSProgram(destination, confirmation);
            tour.waitForElementVisible(fixture.selector("switch.content.ready"), "Destination program content did not load", 15);
            DailyPlanTourEvidence after = DailyPlanTourEvidence.read();
            after.state.assertActive(fixture.required("switch.id")); after.state.assertSameRoles(before.state); after.state.assertSameProgress(before.state);
        }, () -> {
            if (android) tour.switchAndroidProgram(original, false);
            else tour.switchIOSProgram(original, false);
        });
        DailyPlanTourEvidence.read().assertSameProgress(before);
    }

    @Test @Issue("COA-9924")
    public void moduleHintAdvancesDirectlyToDays() throws Exception {
        caseIs("COA-9924"); eligible(); List<String> ui = tour.dailyState(); tour.to(MODULE, false); tour.assertStage(MODULE);
        blocked(MODULE, () -> tour.tapUnderlying(tour.moduleTarget()));
        tour.advance(MODULE, body()); tour.assertStage(DAYS); unchanged(ui);
    }

    @Test @Issue("COA-9925")
    public void dayArrowsAreBlockedAndFinishPreservesProgress() throws Exception {
        caseIs("COA-9925"); eligible(); List<String> ui = tour.dailyState(); tour.to(DAYS, false); tour.assertStage(DAYS);
        for (String arrow : tour.dayTargets()) blocked(DAYS, () -> tour.tapUnderlying(arrow));
        tour.advance(DAYS, body()); tour.waitFor(COMPLETION); unchanged(ui);
    }

    @Test @Issue("COA-9926") @Issue("COA-9948")
    public void finalCopyAndCloseDoNotStartLesson() throws Exception {
        caseIs("COA-9926"); eligible(); List<String> ui = tour.dailyState(); tour.to(COMPLETION, false);
        tour.assertStage(COMPLETION); tour.closeCompletion();
        lib.ui.factories.DailyPlanPageObjectFactory.get(driver).assertTodayTabIsSelected(); unchanged(ui);
        // No expectation about replay after closing X: that requirement is still unresolved.
    }

    @Test @Issue("COA-9927")
    public void finalCtaOpensFirstLessonWithoutCompletingIt() throws Exception {
        caseIs("COA-9927"); before.assertFirstContentSupported(); eligible(); tour.to(COMPLETION, false);
        RestoringTestAction.run(() -> {
            tour.advance(COMPLETION, false);
            tour.waitForElementVisible(fixture.selector("lesson.ready"), "CTA opened another lesson or practice", 15);
            if (analytics != null) analytics.assertFirstVideo(before);
            DailyPlanTourEvidence.read().assertSameProgress(before);
        }, () -> {
            if (Platform.getInstance().isIOS())
                lib.ui.factories.DailyPlanPageObjectFactory.get(driver).returnFromDailyLessonToDailyPlan();
            else if (tour.isElementPresent("id:" + Platform.getInstance().getAndroidAppPackage() + ":id/viewPlayer"))
                new VideoLessonPlayerPageObject(driver).closePlayer();
            else if (tour.isElementVisible(fixture.selector("lesson.close")))
                tour.waitForElementAndClick(fixture.selector("lesson.close"), "Cannot return from uncompleted lesson", 10);
            tour.waitForElementVisible(fixture.selector("daily.ready"), "Daily Plan did not return", 15);
        });
        DailyPlanTourEvidence returned = DailyPlanTourEvidence.read();
        returned.assertEligibilityAfterOpeningFirstContent(before);
        returned.assertSameProgress(before); tour.assertNoTour();
    }

    @Test @Issue("COA-9928")
    public void notificationsKeepTheirReviewedBaselineOrder() throws Exception {
        caseIs("COA-9928");
        int count = fixture.positiveInt("notifications.count");
        for (int index = 1; index <= count; index++) {
            tour.waitForElementVisible(fixture.selector("notification." + index + ".ready"), "Notification order differs from the equivalent OFF baseline", 20);
            for (int later = index + 1; later <= count; later++) Assert.assertFalse("Two interactive notifications overlap",
                    tour.isElementVisible(fixture.selector("notification." + later + ".ready")));
            tour.waitForElementAndClick(fixture.selector("notification." + index + ".action"), "Cannot complete the existing notification", 10);
        }
        if (before.enabled && before.eligible) { tour.assertStage(FIRST); tour.to(COMPLETION, false); tour.closeCompletion(); }
        else tour.assertNoTour();
        tour.waitForElementVisible(fixture.selector("daily.ready"), "Daily Plan is not usable after notifications", 15);
    }

    @Test @Issue("COA-9929")
    public void reviewedLocaleCopyAndActionsRemainReachable() throws Exception {
        caseIs("COA-9929"); eligible(); List<String> ui = tour.dailyState();
        tour.assertStage(FIRST); tour.openPrograms(body() ? "body" : "button"); tour.assertStage(PROGRAMS);
        blocked(PROGRAMS, () -> tour.tapBackground(PROGRAMS)); tour.advance(PROGRAMS, body());
        if (tour.moduleStep()) { tour.assertStage(MODULE); tour.advance(MODULE, body()); }
        tour.assertStage(DAYS); tour.advance(DAYS, body()); tour.assertStage(COMPLETION); tour.closeCompletion(); unchanged(ui);
    }

    @Test @Issue("COA-9931")
    public void typeformOpeningKeepsBackendEligibility() throws Exception {
        caseIs("COA-9931"); Assert.assertTrue("Prepare a fresh Typeform-only profile", before.eligible);
        Assert.assertFalse("Prepare OFF so Typeform is reachable before the tour", before.enabled);
        tour.waitForElementAndClick(fixture.selector("typeform.item"), "Prepared Typeform card is absent (known Android fixture gap)", 15);
        tour.waitForElementVisible(fixture.selector("typeform.ready"), "Typeform did not open", 15);
        DailyPlanTourEvidence after = DailyPlanTourEvidence.read(); Assert.assertTrue("Typeform bypass must retain backend eligibility", after.eligible);
        after.assertSameProgress(before);
        tour.waitForElementAndClick(fixture.selector("typeform.close"), "Cannot return from Typeform", 10);
    }

    @Test @Issue("COA-9930") @Issue("COA-9947")
    public void analyticsMatchesAllowedAndBlockedActions() throws Exception {
        caseIs("COA-9930"); eligible(); tour.openPrograms("button");
        analytics.mark("programs-block-start"); blocked(PROGRAMS, () -> tour.tapUnderlying(tour.otherProgramTarget())); analytics.mark("programs-block-end");
        tour.advance(PROGRAMS, false);
        if (tour.moduleStep()) {
            tour.waitFor(MODULE); analytics.mark("module-block-start"); blocked(MODULE, () -> tour.tapUnderlying(tour.moduleTarget())); analytics.mark("module-block-end");
            tour.advance(MODULE, false);
        }
        tour.waitFor(DAYS); analytics.mark("days-block-start"); blocked(DAYS, () -> tour.tapUnderlying(tour.dayTargets()[1])); analytics.mark("days-block-end");
        tour.advance(DAYS, false); tour.waitFor(COMPLETION);
        boolean close = "close".equals(System.getProperty("coach.tour.final", "start"));
        if (close) tour.closeCompletion();
        else { tour.advance(COMPLETION, false); tour.waitForElementVisible(fixture.selector("lesson.ready"), "Final CTA did not open the first lesson", 15); }
        analytics.assertContract(tour.moduleStep(), close);
    }
}
