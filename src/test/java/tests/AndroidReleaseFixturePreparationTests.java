package tests;

import io.qameta.allure.Allure;
import lib.*;
import lib.ui.android.*;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.Description;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;

/** Explicit, separately reported setup. Returning-user tests retain strict login. */
public class AndroidReleaseFixturePreparationTests extends CoreTestCase {
    @Override protected org.openqa.selenium.remote.RemoteWebDriver createDriver() throws Exception {
        // Fixture goals and account verification use the reviewed English data contract.
        return Platform.getInstance().getDriver("en", "US");
    }
    @Before @Override public void setUp() throws Exception {
        Platform.getInstance().validateAndroidPostAuthFixturePreparation();
        TestData.existingProgressAccount();
        super.setUp();
    }

    @Override protected void cleanupSessionForNextTest() { /* The verified fixture is left on Today for its caller. */ }

    @Test public void prepareAndVerifyReturningIdentity() throws Exception {
        String pkg = Platform.getInstance().getAndroidAppPackage();
        AndroidCoachFlowPageObject coach = new AndroidCoachFlowPageObject(driver);
        AndroidOnboardingPageObject onboarding = new AndroidOnboardingPageObject(driver);
        TestData.TestAccount account = TestData.existingProgressAccount();
        String configuredSecondary = System.getProperty("coach.fixture.secondary", "").trim();
        List<String> secondary = configuredSecondary.isEmpty() ? Collections.emptyList()
                : Arrays.asList(configuredSecondary.split(","));
        new AndroidPermissionPageObject(driver).dismissSystemNotificationPromptIfPresent();
        coach.waitForStartScreen();
        coach.authenticateForFixtureSetup(account.getEmail(), account.getOtp());
        boolean preservePrograms = Boolean.getBoolean("coach.fixture.preservePrograms");
        if (preservePrograms) {
            Assert.assertTrue("Preserved fixture requires an existing Today; do not replace its saved programs through onboarding",
                    onboarding.isElementVisible("id:" + pkg + ":id/nav_graph_daily"));
            Assert.assertTrue("Preserved fixture cannot add secondary programs", secondary.isEmpty());
        }
        for (int attempt = 0; attempt < 2; attempt++) {
            if (onboarding.isElementVisible("id:" + pkg + ":id/nav_graph_daily")) break;
            if (onboarding.isElementPresent("id:" + pkg + ":id/tvAnswerNum")) {
                onboarding.selectGoal(Platform.getInstance().getPostAuthQuestionnaireGoal());
            }
            onboarding.completeQuestionnaire();
            boolean offer = onboarding.isElementVisible("id:" + pkg + ":id/clPaywallContainer")
                    || onboarding.isElementVisible("id:" + pkg + ":id/tvEworkbook");
            if (attempt == 0 && offer && Platform.getInstance().getAndroidAppPath() == null
                    && System.getProperty("android.udid", "").startsWith("emulator-")
                    && (Boolean.getBoolean("coach.fixture.billingUnavailable")
                    || AndroidDevice.adb("shell", "cmd", "package", "query-services", "--brief", "-a",
                    "com.android.vending.billing.InAppBillingService.BIND").contains("No services found"))) {
                // The offer failure is kept as evidence. Only fixture setup may use one ordinary cold launch.
                captureFailureArtifacts(new ExternalServiceException("Fixture offer has unavailable Play Billing; one setup cold launch follows"),
                        Description.createTestDescription(getClass(), "fixtureOfferBeforeColdLaunch"));
                closeAndReopenCoachApplication();
                new AndroidPermissionPageObject(driver).dismissSystemNotificationPromptIfPresent();
                onboarding.waitForFirstElementPresent(new String[]{"id:" + pkg + ":id/nav_graph_daily",
                        "id:" + pkg + ":id/tvAnswerNum", "xpath://*[@text="
                        + org.openqa.selenium.support.ui.Quotes.escape(AndroidProgramSelectionPageObject.FIRST_INTERSTITIAL) + "]"},
                        "Fixture cold launch did not restore its onboarding destination", 30);
                continue;
            }
            onboarding.finishLinkedFixtureJourneyToToday(secondary);
            break;
        }
        coach.dismissMainTabOverlaysIfPresent();
        coach.openToday();
        if (!secondary.isEmpty()) {
            AndroidMyProgramsPageObject programs = new AndroidMyProgramsPageObject(driver);
            programs.openProgramSelector();
            List<String> saved = new AndroidProgramSelectorPageObject(driver).getProgramNamesFromSelector();
            List<String> missing = new ArrayList<>(secondary);
            missing.removeAll(saved);
            if (!missing.isEmpty()) {
                programs.openAllPrograms();
                AndroidProgramSelectionPageObject picker = new AndroidProgramSelectionPageObject(driver);
                for (String title : missing) picker.toggle(title);
                picker.addSelectedPrograms(missing.size());
            }
            programs.closeProgramSelector();
        }
        String activeProgram = System.getProperty("coach.fixture.activeProgram", "").trim();
        if (!activeProgram.isEmpty()) {
            AndroidProgramSelectorPageObject selector = new AndroidProgramSelectorPageObject(driver);
            if (!activeProgram.equals(selector.getActiveProgramName())) {
                selector.openProgramSelector();
                selector.selectExactProgram(activeProgram);
            }
        }
        coach.openProfile();
        coach.assertAuthenticatedProfileForEmail(account.getEmail());
        coach.returnToMainScreenFromProfile();
        coach.dismissMainTabOverlaysIfPresent();
        AndroidDailyPlanPageObject daily = new AndroidDailyPlanPageObject(driver);
        String expectedProgram = System.getProperty("coach.fixture.expectedProgram", "").trim();
        if (!expectedProgram.isEmpty()) {
            Assert.assertEquals("Fixture opened the wrong active program", expectedProgram, settledProgramName(coach, daily));
        }
        if (Boolean.getBoolean("coach.fixture.resetProgress")) {
            Assert.assertFalse("Preserved fixtures cannot reset progress", preservePrograms);
            Assert.assertFalse("Reset requires an explicit expected program", expectedProgram.isEmpty());
            Assert.assertNotEquals("A zero-percent profile needs a separate uncompleted-item fixture; Reset cannot prepare it",
                    "0%", daily.getProgramProgressValue().replace(" ", "").replace("\u00a0", ""));
            AndroidProgramSelectionPageObject programs = new AndroidProgramSelectionPageObject(driver);
            programs.openResetProgress(expectedProgram);
            programs.decideResetProgress(true);
            programs.closeExploreProgram();
            coach.openToday();
            Assert.assertEquals("Reset did not prepare zero progress", "0%",
                    daily.getProgramProgressValue().replace(" ", "").replace("\u00a0", ""));
            Allure.addAttachment("Explicit QA fixture progress reset", expectedProgram + ": reset through the app UI to 0%; no Remote Config or tutorial flags edited");
        }
        String completeLessons = System.getProperty("coach.fixture.completeLessons", "").trim();
        if (!completeLessons.isEmpty()) {
            Assert.assertFalse("Preserved fixtures cannot change lesson progress", preservePrograms);
            Assert.assertFalse("Completing fixture lessons requires an explicit expected program", expectedProgram.isEmpty());
            lib.ui.ProgramSwitchFeaturePageObject content = new lib.ui.ProgramSwitchFeaturePageObject(driver);
            for (String title : completeLessons.split(",")) {
                content.completeDailyPlanItem(title.trim());
                coach.dismissMainTabOverlaysIfPresent();
            }
            Allure.addAttachment("Explicit fixture lesson preparation", completeLessons);
        }
        String completeVideos = System.getProperty("coach.fixture.completeVideos", "").trim();
        String completeKegel = System.getProperty("coach.fixture.completeKegel", "").trim();
        if (!completeVideos.isEmpty() || !completeKegel.isEmpty()) {
            Assert.assertFalse("Preserved fixtures cannot change practice progress", preservePrograms);
            Assert.assertFalse("Practice preparation requires an explicit expected program", expectedProgram.isEmpty());
        }
        if (!completeVideos.isEmpty()) {
            lib.ui.VideoLessonPlayerPageObject video = new lib.ui.VideoLessonPlayerPageObject(driver);
            for (String title : completeVideos.split(",")) {
                video.openVideoFromToday(title.trim());
                int duration = video.durationSeconds();
                video.openSpeedMenu();
                video.selectSpeed("x2");
                video.createWait(duration + 30).withMessage("Fixture video did not finish naturally: " + title)
                        .until(d -> {
                            String source = driver.getPageSource();
                            if (source.contains(pkg + ":id/rvFeedBackDetails") || source.contains(pkg + ":id/nav_graph_daily")) return true;
                            int[] clocks = lib.ui.VideoLessonPlayerPageObject.androidClockSnapshot(source, pkg + ":id/");
                            return clocks != null && clocks[0] >= duration;
                        });
                if (video.isElementVisible("id:" + pkg + ":id/viewPlayer")) video.closePlayer();
                if (video.isElementVisible("id:" + pkg + ":id/rvFeedBackDetails")) {
                    video.waitForElementAndClick("id:" + pkg + ":id/btnClose", "Cannot close fixture video feedback", 10);
                }
                video.waitForElementVisible("id:" + pkg + ":id/nav_graph_daily", "Fixture video did not return to Today", 20);
            }
            Allure.addAttachment("Explicit fixture video preparation", completeVideos);
        }
        if (!completeKegel.isEmpty()) {
            String title = "xpath://*[@resource-id='" + pkg + ":id/tvLessonName' and @text="
                    + org.openqa.selenium.support.ui.Quotes.escape(completeKegel) + "]";
            for (int swipe = 0; swipe < 8 && !daily.isElementVisible(title); swipe++) daily.mobileSwipeUp();
            daily.waitForElementAndClick(title, "Configured fixture Kegel is absent", 10);
            AndroidKegelPageObject kegel = new AndroidKegelPageObject(driver);
            kegel.assertKegelStartScreenIsDisplayed();
            kegel.startKegelExercise();
            kegel.closeKegelPlayerInstructionsIfPresent();
            kegel.createWait(600).withMessage("Fixture Kegel did not finish naturally").until(d ->
                    kegel.isKegelCompletionIntensityFeedbackDisplayed()
                            || kegel.isKegelCompletionQuestionnaireDisplayed()
                            || kegel.isElementVisible("id:" + pkg + ":id/nav_graph_daily"));
            if (kegel.isKegelCompletionIntensityFeedbackDisplayed()) kegel.selectTooHardKegelCompletionIntensityFeedback();
            // Introductory workouts have a different optional questionnaire from generated workouts.
            // Fixture readiness is proved by the requested next day, not by submitting feedback.
            kegel.closePracticeCompletionFeedbackIfPresent();
            kegel.waitForElementVisible("id:" + pkg + ":id/nav_graph_daily", "Fixture Kegel did not return to Today", 20);
            Allure.addAttachment("Explicit fixture Kegel preparation", completeKegel);
        }
        String nextDay = System.getProperty("coach.fixture.nextDay", "").trim();
        if (!nextDay.isEmpty()) {
            Assert.assertFalse("Preserved fixtures cannot advance progress", preservePrograms);
            Assert.assertFalse("Advancing a fixture requires an explicit expected program", expectedProgram.isEmpty());
            daily.openNextDayAndAssert(nextDay);
            coach.dismissMainTabOverlaysIfPresent();
        }
        String requestedDay = System.getProperty("coach.fixture.day", "").trim();
        if (!requestedDay.isEmpty()) {
            new AndroidProgramSelectorPageObject(driver).selectObservedDay(Integer.parseInt(requestedDay));
            coach.dismissMainTabOverlaysIfPresent();
        }
        String seenBookmark = System.getProperty("coach.fixture.seenBookmarkTitle", "").trim();
        if (!seenBookmark.isEmpty()) {
            lib.ui.BookmarksPageObject bookmarks = lib.ui.factories.BookmarksPageObjectFactory.get(driver);
            bookmarks.openFromTodayWithTooltipDismissed(seenBookmark, "Remove from bookmarks");
            bookmarks.assertCard(seenBookmark);
            bookmarks.backFromBookmarksToToday();
            Allure.addAttachment("Bookmarks fixture history", "First nonempty entry tooltip was consumed during explicit setup.");
        }
        String baseline = "program=" + settledProgramName(coach, daily) + "\nday=" + daily.getCurrentDayLabel()
                + "\nprogress=" + daily.getProgramProgressValue();
        Allure.addAttachment("Verified production fixture UI baseline", baseline);
        Files.write(Paths.get("target/android-release-fixture.txt"), baseline.getBytes(StandardCharsets.UTF_8));
    }

    private String settledProgramName(AndroidCoachFlowPageObject coach, AndroidDailyPlanPageObject daily) {
        return daily.createWait(30).ignoring(org.openqa.selenium.TimeoutException.class)
                .withMessage("Fixture Today remained covered by a late tutorial or My programs sheet")
                .until(d -> {
                    coach.dismissMainTabOverlaysIfPresent();
                    return daily.getActiveProgramName();
                });
    }
}
