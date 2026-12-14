package tests;

import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Features;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Step;
import io.qameta.allure.junit4.DisplayName;
import lib.CoreTestCase;
import lib.Platform;
import lib.ExploreStateRestorer;
import lib.TestData;
import lib.RestoringTestAction;
import lib.ui.CoachFlowPageObject;
import lib.ui.DailyPlanPageObject;
import lib.ui.factories.CoachFlowPageObjectFactory;
import lib.ui.factories.DailyPlanPageObjectFactory;
import lib.ui.ios.iOSDailyPlanPageObject;
import lib.ui.ios.iOSModulesPageObject;
import lib.ui.ios.iOSProgramSelectorPageObject;
import org.junit.Assert;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runners.MethodSorters;


@Epic(value = "The Coach Daily Plan")
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class DailyPlanTests extends CoreTestCase {
    @Test
    @Features(value = {
            @Feature(value = "Daily Plan"),
            @Feature(value = "Daily Practice")
    })
    @DisplayName("COA-7967 Daily Plan shows current day and practice")
    @Description("Opens Today and verifies the Daily Plan day switcher and Daily Practice content visible for the existing-progress account.")
    @Step("Start test test01DailyPlanLessonsAndPracticeDisplayed")
    @Severity(value = SeverityLevel.NORMAL)
    public void test01DailyPlanLessonsAndPracticeDisplayed() {
        requireMobilePlatform();

        DailyPlanPageObject dailyPlan = DailyPlanPageObjectFactory.get(driver);
        Assert.assertNotNull("Daily Plan page object is not available for current platform", dailyPlan);

        ensureExistingProgressDailyPlanState();
        dailyPlan.openTodayTab();
        dailyPlan.assertDailyPlanDaySwitcherIsDisplayed();
        dailyPlan.assertDailyPracticeIsDisplayed();
    }

    @Test
    @Features(value = {
            @Feature(value = "Daily Plan"),
            @Feature(value = "Program arrows")
    })
    @io.qameta.allure.Issue("COA-7961")
    @io.qameta.allure.Issue("COA-7985")
    @DisplayName("COA-7961 COA-7985 Daily Plan navigation with unfinished activities")
    @Description("Verify each day inside the module and the lock at its boundary. For a non-modular plan verify the next-day lock.")
    @Step("Start test test02DailyPlanLockedNextDayAndFirstDayLeftArrow")
    @Severity(value = SeverityLevel.CRITICAL)
    public void test02DailyPlanLockedNextDayAndFirstDayLeftArrow() throws Exception {
        requireMobilePlatform();

        DailyPlanPageObject dailyPlan = DailyPlanPageObjectFactory.get(driver);
        Assert.assertNotNull("Daily Plan page object is not available for current platform", dailyPlan);

        ensureExistingProgressDailyPlanState();
        dailyPlan.openTodayTab();
        onProgramFixture("coach.dailyPlan.lockedDayProgram", "coach.dailyPlan.lockedDay", () -> {
            dailyPlan.assertDailyPlanDaySwitcherIsDisplayed();
            iOSModulesPageObject modules = null;
            lib.ui.BookmarksPageObject access = null;
            if (Platform.getInstance().isIOS()) {
                modules = new iOSModulesPageObject(driver);
                access = lib.ui.factories.BookmarksPageObjectFactory.get(driver);
                access.assertNoPaywall();
                String pending = System.getProperty("coach.dailyPlan.lockedDayPendingTitle");
                if (pending != null) {
                    access.assertDailyPlanItemNotCompleted(pending);
                    io.qameta.allure.Allure.addAttachment("Unfinished Daily Plan activity", "application/xml",
                            TestData.sanitizeSensitiveData(driver.getPageSource()), "xml");
                    new lib.ui.ios.iOSKegelCustomizationPageObject(driver).returnToDayHeader();
                    io.qameta.allure.Allure.addAttachment("Daily Plan fixture before tap",
                            dailyPlan.getActiveProgramName() + "; " + dailyPlan.getCurrentDayLabel()
                                    + "; verified unfinished: " + pending);
                }
            }
            if (modules != null && modules.hasModuleHeader()) {
                modules.assertNavigationWithinModule();
            } else {
                dailyPlan.assertRightArrowDoesNotChangeCurrentDayWhenLocked();
            }
            if (access != null) access.assertNoPaywall();
        });
    }

    @Test
    @Features(value = {
            @Feature(value = "Daily Plan"),
            @Feature(value = "Daily Lessons")
    })
    @DisplayName("COA-7966 Daily Plan lesson opens and returns")
    @Description("Starts from the progress-dependent Daily Plan, opens the first available Daily Lesson when the current program day exposes one, verifies content, and returns to Daily Plan.")
    @Step("Start test test03DailyPlanLessonOpensAndReturns")
    @Severity(value = SeverityLevel.CRITICAL)
    public void test03DailyPlanLessonOpensAndReturns() throws Exception {
        requireMobilePlatform();

        DailyPlanPageObject dailyPlan = DailyPlanPageObjectFactory.get(driver);
        Assert.assertNotNull("Daily Plan page object is not available for current platform", dailyPlan);

        ensureExistingProgressDailyPlanState();
        dailyPlan.openTodayTab();
        onLessonFixture(() -> {
            Assert.assertTrue(
                    "Current existing-progress Daily Plan state does not expose Daily Lessons; lesson-opening coverage needs a day/program fixture with a visible lesson.",
                    dailyPlan.hasDailyLessonsAvailable()
            );
            dailyPlan.openFirstDailyLesson();
            RestoringTestAction.run(dailyPlan::assertDailyLessonScreenIsDisplayed,
                    dailyPlan::returnFromDailyLessonToDailyPlan);
        });
    }

    @Test
    @Features(value = {
            @Feature(value = "Daily Plan"),
            @Feature(value = "Daily Practice"),
            @Feature(value = "Exercises")
    })
    @DisplayName("COA-7967 Daily Plan exercise opens and returns")
    @Description("Starts from the progress-dependent Daily Plan, opens the first Daily Practice exercise, verifies its native start screen or guide-video controls, and returns without completing the activity.")
    @Step("Start test test04DailyPlanExerciseOpensAndReturns")
    @Severity(value = SeverityLevel.CRITICAL)
    public void test04DailyPlanExerciseOpensAndReturns() {
        requireMobilePlatform();

        DailyPlanPageObject dailyPlan = DailyPlanPageObjectFactory.get(driver);
        Assert.assertNotNull("Daily Plan page object is not available for current platform", dailyPlan);

        ensureExistingProgressDailyPlanState();
        dailyPlan.openTodayTab();
        dailyPlan.openFirstDailyPractice();
        if (dailyPlan.isLockedModulePopupDisplayed()) {
            dailyPlan.closeLockedModulePopup();
            Assert.fail("Current existing-progress Daily Plan state shows a locked-module popup instead of opening the practice player.");
        }
        dailyPlan.assertDailyPracticeScreenIsDisplayed();
        dailyPlan.returnFromDailyPracticeToDailyPlan();
    }

    @Test
    @Features(value = {
            @Feature(value = "Daily Plan"),
            @Feature(value = "Daily Plan customization")
    })
    @DisplayName("COA-8506 COA-8513 COA-8514 Daily Plan item remove action can be cancelled")
    @Description("Long-presses the configured unfinished removable Daily Practice (or the legacy first-practice fixture), verifies customization actions, cancels removal, and verifies the same card remains. Mandatory Kegel and lessons are covered separately.")
    @Step("Start test test05DailyPlanRemoveActionCanBeCancelled")
    @Severity(value = SeverityLevel.CRITICAL)
    public void test05DailyPlanRemoveActionCanBeCancelled() throws Exception {
        org.junit.Assume.assumeTrue("Android has no postpone/remove/recover actions (confirmed by product owner)", Platform.getInstance().isIOS());

        DailyPlanPageObject dailyPlan = DailyPlanPageObjectFactory.get(driver);
        Assert.assertNotNull("Daily Plan page object is not available for current platform", dailyPlan);

        String title = System.getProperty("coach.dailyPlan.removablePracticeTitle");
        if (title != null && !title.trim().isEmpty()) {
            CoachFlowPageObject coach = CoachFlowPageObjectFactory.get(driver);
            TestData.TestAccount account = TestData.testModelAccount("COA8506");
            coach.ensureExistingProgressUserIsLoggedIn(account.getEmail(), account.getOtp());
            dailyPlan.openTodayTab();
            iOSDailyPlanPageObject ios = (iOSDailyPlanPageObject) dailyPlan;
            iOSProgramSelectorPageObject selector = new iOSProgramSelectorPageObject(driver);
            String originalProgram = dailyPlan.getActiveProgramName();
            String originalDay = dailyPlan.getCurrentDayLabel();
            RestoringTestAction.run(() -> {
                selector.ensureWorkoutProgramSelected(System.getProperty("coach.dailyPlan.removablePracticeProgram"));
                ios.selectObservedDay(System.getProperty("coach.dailyPlan.removablePracticeDay"));
                ios.holdIncompletePracticeCard(title);
                dailyPlan.assertCustomizationActionsSheetIsDisplayed();
                dailyPlan.tapRemoveFromDailyPlanAction();
                dailyPlan.assertRemoveFromDailyPlanConfirmationIsDisplayed();
                dailyPlan.cancelRemoveFromDailyPlan();
                ios.assertIncompletePracticeStillDisplayed(title);
            }, () -> {
                ios.dismissCustomizationIfPresent();
                selector.ensureWorkoutProgramSelected(originalProgram);
                ios.selectObservedDay(originalDay);
            });
            return;
        }

        ensureExistingProgressDailyPlanState();
        dailyPlan.openTodayTab();
        Assert.assertTrue(
                "Current existing-progress Daily Plan state does not expose customization actions; COA-8506/8513/8514 need a fixture with a removable Daily Plan card.",
                dailyPlan.tryOpenCustomizationActionsForFirstDailyPractice()
        );
        dailyPlan.tapRemoveFromDailyPlanAction();
        dailyPlan.assertRemoveFromDailyPlanConfirmationIsDisplayed();
        dailyPlan.cancelRemoveFromDailyPlan();
        dailyPlan.assertFirstDailyPracticeStillDisplayed();
    }

    @Test
    @Features({@Feature("Daily Plan customization"), @Feature("Mandatory Kegel")})
    @DisplayName("Mandatory Kegel practice cannot be postponed or removed")
    @Description("Holds an explicitly configured unfinished Kegel practice, verifies the core-exercise restriction, acknowledges it, and verifies that the card and selected day are unchanged.")
    @Severity(SeverityLevel.CRITICAL)
    public void test06MandatoryKegelCannotBeCustomized() throws Exception {
        org.junit.Assume.assumeTrue("Daily Plan customization controls are iOS-only", Platform.getInstance().isIOS());
        CoachFlowPageObject coach = CoachFlowPageObjectFactory.get(driver);
        TestData.TestAccount account = TestData.dedicatedKegelPlayerAccount();
        coach.ensureExistingProgressUserIsLoggedIn(account.getEmail(), account.getOtp());
        iOSDailyPlanPageObject daily = new iOSDailyPlanPageObject(driver);
        iOSProgramSelectorPageObject selector = new iOSProgramSelectorPageObject(driver);
        daily.openTodayTab();
        String originalProgram = daily.getActiveProgramName();
        String originalDay = daily.getCurrentDayLabel();
        RestoringTestAction.run(() -> {
            selector.ensureWorkoutProgramSelected(System.getProperty("coach.dailyPlan.corePracticeProgram"));
            daily.selectObservedDay(System.getProperty("coach.dailyPlan.corePracticeDay"));
            daily.assertCorePracticeCannotBeCustomized(System.getProperty("coach.dailyPlan.corePracticeTitle"));
        }, () -> {
            daily.dismissCustomizationIfPresent();
            selector.ensureWorkoutProgramSelected(originalProgram);
            daily.selectObservedDay(originalDay);
        });
    }

    @Test
    @Features({@Feature("Daily Plan customization"), @Feature("Daily Lessons")})
    @DisplayName("Daily Lessons cannot be postponed or removed")
    @Description("Holds the first Daily Lesson in DAILY LESSONS and verifies that no customization controls appear and that the card and selected day remain unchanged.")
    @Severity(SeverityLevel.NORMAL)
    public void test07DailyLessonCannotBeCustomized() throws Exception {
        org.junit.Assume.assumeTrue("Daily Plan customization controls are iOS-only", Platform.getInstance().isIOS());
        ensureExistingProgressDailyPlanState();
        iOSDailyPlanPageObject daily = new iOSDailyPlanPageObject(driver);
        daily.openTodayTab();
        onLessonFixture(() -> RestoringTestAction.run(daily::assertDailyLessonCannotBeCustomized, daily::dismissCustomizationIfPresent));
    }

    private void onLessonFixture(RestoringTestAction.CheckedAction check) throws Exception {
        if (System.getProperty("coach.dailyPlan.lessonProgram") != null) {
            Assert.assertNotNull("Configure the lesson fixture day", System.getProperty("coach.dailyPlan.lessonDay"));
        }
        onProgramFixture("coach.dailyPlan.lessonProgram", "coach.dailyPlan.lessonDay", check);
    }

    private void onProgramFixture(String programProperty, String dayProperty,
                                  RestoringTestAction.CheckedAction check) throws Exception {
        String program = System.getProperty(programProperty);
        if (program == null) {
            check.run();
            return;
        }
        iOSProgramSelectorPageObject selector = new iOSProgramSelectorPageObject(driver);
        ExploreStateRestorer original = ExploreStateRestorer.capture(driver);
        RestoringTestAction.run(() -> {
            try {
                selector.ensureProgramSelected(program);
                String day = System.getProperty(dayProperty);
                if (day != null) selector.selectObservedDay(day);
                check.run();
            } catch (Exception | AssertionError failure) {
                captureFailureArtifacts(failure, org.junit.runner.Description.createTestDescription(
                        getClass(), "beforeProgramFixtureRestore"));
                throw failure;
            }
        }, original::restore);
    }

    private void ensureExistingProgressDailyPlanState() {
        TestData.deterministicFixture();
        CoachFlowPageObject coachFlow = CoachFlowPageObjectFactory.get(driver);
        Assert.assertNotNull("Coach page object is not available for current platform", coachFlow);
        TestData.TestAccount account = TestData.existingProgressAccount();
        coachFlow.ensureExistingProgressUserIsLoggedIn(account.getEmail(), account.getOtp());
    }

}
