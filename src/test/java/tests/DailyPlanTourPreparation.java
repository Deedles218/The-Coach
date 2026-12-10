package tests;

import lib.*;
import lib.ui.*;
import lib.ui.android.*;
import lib.ui.ios.*;
import lib.ui.factories.*;
import org.junit.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Explicit new-account setup, excluded from normal *Tests discovery. Never opens lesson/Kegel content. */
public class DailyPlanTourPreparation extends DailyPlanTourTestCase {
    private DailyPlanTourEvidence registeredBefore;
    @Before @Override public void setUp() throws Exception {
        Assert.assertEquals("Reserve the test installation before provisioning", "1", System.getenv("COACH_TOUR_LEASED"));
        Assert.assertEquals("New account preparation must be explicit", "1", System.getenv("COACH_TOUR_CREATE_ACCOUNT"));
        PreparedMobileProfile.assertPreservationAllowed();
        if ("1".equals(System.getenv("COACH_TOUR_RELOGIN"))) registeredBefore = DailyPlanTourEvidence.read();
        super.setUp();
        if (Platform.getInstance().isIOS()) {
            String bundle = Platform.getInstance().getIOSBundleId();
            ((io.appium.java_client.InteractsWithApps)driver).terminateApp(bundle);
            Map<String,Object> launch = new HashMap<>();
            launch.put("bundleId", bundle); launch.put("arguments", Collections.emptyList());
            // Account setup must not inherit a preceding tour's first-visit launch argument.
            driver.executeScript("mobile: launchApp", launch);
        } else ((io.appium.java_client.InteractsWithApps)driver).activateApp(Platform.getInstance().getAndroidAppPackage());
    }

    @Test public void refreshRegisteredProfileWithoutOpeningContent() throws Exception {
        Assert.assertEquals("Registered-profile refresh must be explicit", "1", System.getenv("COACH_TOUR_RELOGIN"));
        Assert.assertNotNull("Read registered-profile evidence before activating its SDK", registeredBefore);
        Assert.assertTrue("Keep the fresh profile eligible before refreshing its native login", registeredBefore.eligible);
        CoachFlowPageObject coach = CoachFlowPageObjectFactory.get(driver);
        coach.ensureLoggedOutOnStartScreen();
        coach.ensureExistingProgressUserIsLoggedIn(System.getenv("COACH_TOUR_NEW_EMAIL"), System.getenv("COACH_TOUR_NEW_OTP"));
        lib.ui.factories.DailyPlanPageObjectFactory.get(driver).assertTodayTabIsSelected();
        // The caller verifies the canonical SDK identity and exact registered email after login.
    }

    @Test public void createNewProfileKeepingTheNavigationTour() throws Exception {
        String email = System.getenv("COACH_TOUR_NEW_EMAIL"), otp = System.getenv("COACH_TOUR_NEW_OTP");
        Assert.assertTrue("Supply the new independent QA email and preprod OTP", email != null && otp != null);
        boolean resume = Boolean.getBoolean("coach.tour.resumePreparation");
        if (!resume) CoachFlowPageObjectFactory.get(driver).ensureLoggedOutOnStartScreen();
        OnboardingPageObject onboarding = OnboardingPageObjectFactory.get(driver);
        if (!resume) onboarding.completeNewUserJourneyToPaywall(Platform.getInstance().getOnboardingGoal());
        List<String> secondary = Boolean.getBoolean("coach.tour.prepareNoSecondary") ? Collections.emptyList() : Collections.singletonList("Sex Is a Skill");
        String main;
        if (Platform.getInstance().isAndroid()) {
            AndroidOnboardingPageObject flow = (AndroidOnboardingPageObject)onboarding;
            AndroidProgramSelectionPageObject selection = new AndroidProgramSelectionPageObject(driver);
            if (resume) flow.closePaywallsAndPopupsUntil(() -> flow.isRequiredEmailVisible()
                    || flow.isElementVisible("id:" + Platform.getInstance().getAndroidAppPackage() + ":id/tvDaysNumber"));
            if (!resume) flow.closePaywallsAndPopupsUntil(() -> flow.isElementVisible("xpath://*[@text="
                    + org.openqa.selenium.support.ui.Quotes.escape(AndroidProgramSelectionPageObject.FIRST_INTERSTITIAL) + "]")
                    || flow.isRequiredEmailVisible() || flow.isElementVisible("id:" + Platform.getInstance().getAndroidAppPackage() + ":id/tvDaysNumber"));
            if (selection.isElementVisible("xpath://*[@text=" + org.openqa.selenium.support.ui.Quotes.escape(AndroidProgramSelectionPageObject.FIRST_INTERSTITIAL) + "]")) {
                main = selection.showMyJourney(); selection.acceptRecommendation(main); selection.selectOnly(secondary); selection.openSummary(); selection.beginDailyPlan();
            } else main = Platform.getInstance().getAndroidAppPackage().endsWith(".forher") ? "Path to Desire" : "Last Longer";
            if (!flow.isRequiredEmailVisible()) {
                CoachFlowPageObjectFactory.get(driver).openProfile();
                flow.waitForElementAndClick("id:" + Platform.getInstance().getAndroidAppPackage() + ":id/btnConnect", "New profile has no Connect action", 10);
            }
            {
                AndroidEmailEnforcementPageObject form = AndroidEmailEnforcementPageObject.forRelease(driver, "en");
                form.enterEmail(email); form.submit(); form.assertSingleOtp(email); form.typeSecurityCode(otp);
                form.waitForElementVisible("id:" + Platform.getInstance().getAndroidAppPackage() + ":id/ivConfirmOk", "QA email confirmation is absent", 30);
                form.closeOtpConfirmationIfPresent();
            }
            if (flow.isElementVisible("id:" + Platform.getInstance().getAndroidAppPackage() + ":id/rvSettings"))
                CoachFlowPageObjectFactory.get(driver).returnToMainScreenFromProfile();
            selection.closeStartupPrompts();
        } else {
            iOSOnboardingPageObject flow = (iOSOnboardingPageObject)onboarding;
            IOSProgramSelectionPageObject selection = new IOSProgramSelectionPageObject(driver);
            if (!resume) flow.closePaywallsWithoutConsumingSlides(new String[]{"SHOW MY JOURNEY", "SOUNDS GOOD", "Today",
                    "ENTER YOUR EMAIL TO SYNC YOUR PROGRESS", "ENTER YOUR EMAIL TO SYNC YOUR PROGRESS AND SETTINGS",
                    "Enter your email to sync your progress"});
            if (selection.isElementVisible("id:SHOW MY JOURNEY") || selection.isElementVisible("id:SOUNDS GOOD")) {
                main = selection.showMyJourney(); selection.acceptRecommendation(main); selection.selectOnly(secondary); selection.openSummary(); selection.start(main);
            } else main = Platform.getInstance().getIOSBundleId().endsWith("-for-her") ? "Path to Desire" : "Last Longer";
            iOSCoachFlowPageObject accountFlow = new iOSCoachFlowPageObject(driver);
            accountFlow.dismissAccountWalkthroughIfPresent();
            flow.closePaywallsWithoutConsumingSlides(new String[]{"ENTER YOUR EMAIL TO SYNC YOUR PROGRESS",
                    "ENTER YOUR EMAIL TO SYNC YOUR PROGRESS AND SETTINGS", "Enter your email to sync your progress", "Today"});
            accountFlow.dismissAccountWalkthroughIfPresent();
            if (!flow.isElementVisible("id:ENTER YOUR EMAIL TO SYNC YOUR PROGRESS")
                    && !flow.isElementVisible("id:ENTER YOUR EMAIL TO SYNC YOUR PROGRESS AND SETTINGS")
                    && !flow.isElementVisible("id:Enter your email to sync your progress"))
                new iOSTestAccountPageObject(driver).openAnonymousEmailForm();
            iOSEmailEnforcementPageObject.bindNewAddress(driver, email, otp);
            if (flow.isElementVisible("xpath://XCUIElementTypeNavigationBar[contains(@name, 'UserProfileView')]"))
                CoachFlowPageObjectFactory.get(driver).returnToMainScreenFromProfile();
        }
        Map<String,Object> manifest = new LinkedHashMap<>(); manifest.put("main", main); manifest.put("secondary", secondary);
        manifest.put("content_opened", false); manifest.put("source_revision", System.getProperty("coach.tour.sourceRevision"));
        Path output = Paths.get(System.getenv("COACH_TOUR_OUTPUT"));
        Files.write(output.resolve("prepared.json"), new org.openqa.selenium.json.Json().toJson(manifest).getBytes(StandardCharsets.UTF_8));
    }
}
