package tests;

import io.appium.java_client.InteractsWithApps;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Issue;
import lib.CoreTestCase;
import lib.Platform;
import lib.ui.OnboardingGoal;
import lib.ui.ProgramSwitchFeaturePageObject;
import lib.ui.SubscriptionPageObject;
import lib.ui.android.AndroidOnboardingPageObject;
import lib.ui.android.AndroidSubscriptionPageObject;
import lib.ui.factories.OnboardingPageObjectFactory;
import lib.ui.ios.IOSEmailReleasePageObject;
import lib.ui.ios.IOSMyProgramsPageObject;
import lib.ui.ios.IOSProgramSelectionPageObject;
import lib.ui.ios.iOSCoachFlowPageObject;
import lib.ui.ios.iOSOnboardingPageObject;
import lib.ui.ios.iOSProgramSelectorPageObject;
import org.junit.Assert;
import org.junit.Test;
import org.openqa.selenium.remote.RemoteWebDriver;
import io.qameta.allure.Allure;
import lib.AndroidDiagnosticSource;
import lib.DriverLogCollector;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.json.Json;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.io.ByteArrayInputStream;
import java.util.*;

@Epic("Daily Plan")
@Feature("COA-9549 program switch tooltip")
public class ProgramSwitchFeatureTests extends CoreTestCase {
    @org.junit.Rule public final IOSNewUserEmail email = new IOSNewUserEmail();
    private boolean physicalFreshPrepared;
    private String firstProfile;
    @Override
    protected RemoteWebDriver createDriver() throws Exception {
        Platform platform = Platform.getInstance();
        Assert.assertTrue("COA-9549 needs a clean Android install with -Dandroid.app, "
                        + "-Dandroid.noReset=false and -Dandroid.fullReset=true; for iOS use a local app "
                        + "with fullReset, manually prepare a fresh TestFlight installation with "
                        + "-Dcoach.program.freshStartPrepared=true, or a new 0-progress Today profile with "
                        + "-Dcoach.program.preparedToday=true",
                platform.isAndroid() ? platform.isFreshAndroidInstallConfigured()
                        : (platform.isCleanInstallConfigured() && platform.getIOSAppPath() != null)
                            || Boolean.getBoolean("coach.program.freshStartPrepared")
                            || Boolean.getBoolean("coach.program.preparedToday")
                            || (lib.TestFlightHandoff.enabled() && platform.isTestFlightAttachConfigured()));
        return super.createDriver();
    }

    private ProgramSwitchFeaturePageObject completeFirstItem() {
        return completeFirstItem(false);
    }

    private ProgramSwitchFeaturePageObject completeFirstItem(boolean requireAnonymous) {
        ProgramSwitchFeaturePageObject flow = prepareFirstDaily(requireAnonymous);
        flow.assertFirstTooltipAbsent();
        String item = System.getProperty("coach.program.itemTitle");
        if (IOSNewUserEmail.supported()) {
            if (requireAnonymous) {
                String uid = email.currentProfile();
                Assert.assertFalse("Reinstall restored the first profile instead of a fresh user", uid.equals(firstProfile));
                firstProfile = uid;
            }
            Assert.assertEquals("First tooltip requires a fresh program", "0%",
                    new iOSProgramSelectorPageObject(driver).getProgramProgressValue().replaceAll("\\s+", ""));
            // Starting Point may require this answer before FINISH. Close only the
            // optional notification prompt on return, leaving the tooltip for assertions.
            flow.completeDailyPlanItemWithAnswers(item, Collections.singletonMap(
                    "Are you currently taking anything for premature ejaculation?", "No"));
        } else {
            flow.completeDailyPlanItem(item);
        }
        flow.waitForFirstTooltip();
        return flow;
    }

    private ProgramSwitchFeaturePageObject prepareFirstDaily(boolean requireAnonymous) {
        if (lib.TestFlightHandoff.enabled() && !physicalFreshPrepared) {
            lib.TestFlightHandoff.perform(driver, "prepare-clean-rc");
            lib.ui.factories.CoachFlowPageObjectFactory.get(driver).activateAppIfPossible();
            physicalFreshPrepared = true;
        }
        OnboardingGoal goal = OnboardingGoal.fromConfiguredValue(Platform.getInstance().getOnboardingGoal());
        if (Platform.getInstance().isIOS() && Boolean.getBoolean("coach.program.preparedToday")) {
            // A TestFlight installation can be prepared as a new 0-progress
            // account without a local IPA for Appium to reinstall. Dismiss
            // promotional screens that can recur when a new session starts.
            OnboardingPageObjectFactory.get(driver).closePaywallsAndPopups();
            OnboardingPageObjectFactory.get(driver).waitForToday();
            saveAccountUserData(System.getenv("COACH_SNAPSHOT_EMAIL"), System.getenv("COACH_EXPECTED_ACCOUNT_UID"));
        } else if (Platform.getInstance().isAndroid() && Boolean.getBoolean("coach.program.returningZeroProgressFixture")) {
            Assert.assertTrue("Returning fixture is only a supplemental switch check", continuationEnabled() && !requireAnonymous);
            lib.TestData.TestAccount account = lib.TestData.existingProgressAccount();
            new lib.ui.android.AndroidPermissionPageObject(driver).dismissSystemNotificationPromptIfPresent();
            lib.ui.android.AndroidCoachFlowPageObject coach = new lib.ui.android.AndroidCoachFlowPageObject(driver);
            coach.waitForStartScreen();
            coach.loginForFixturePreparation(account.getEmail(), account.getOtp());
            Assert.assertTrue("Returning fixture must already have Today; no replacement onboarding is allowed",
                    new AndroidOnboardingPageObject(driver).isElementVisible("id:" + Platform.getInstance().getAndroidAppPackage() + ":id/nav_graph_daily"));
        } else if (Platform.getInstance().isAndroid()) {
            AndroidOnboardingPageObject onboarding = new AndroidOnboardingPageObject(driver);
            onboarding.completeNewUserJourneyToPaywall(goal);
            saveFreshAndroidAccountUserData();
            Runnable finishJourney = () -> finishAndroidJourney(onboarding, requireAnonymous);
            if (Boolean.getBoolean("coach.program.purchaseFixture")) {
                Assert.assertTrue("Test purchase requires -Dgoogleplay.licenseTester=true",
                        Platform.getInstance().isGooglePlayLicenseTesterEnabled());
                Assert.assertTrue("Test purchase requires -Dpurchase.allow=true",
                        Platform.getInstance().isTestPurchaseAllowed());
                AndroidSubscriptionPageObject paywall = new AndroidSubscriptionPageObject(driver);
                if (paywall.isPaywallDisplayed()) {
                    paywall.assertPaywallIsDisplayed();
                    paywall.selectPlan(SubscriptionPageObject.PlanPosition.TOP);
                    paywall.startPurchaseAndWaitForStore();
                    paywall.confirmTestPurchase();
                    paywall.assertPurchaseCompleted(finishJourney);
                } else finishJourney.run(); // Play can restore access after a genuine reinstall.
            } else finishJourney.run();
        } else if (IOSNewUserEmail.supported()) {
            iOSOnboardingPageObject onboarding = (iOSOnboardingPageObject) OnboardingPageObjectFactory.get(driver);
            onboarding.completeNewUserJourneyToPaywall(goal);
            saveNewOnboardingAccountUserData();
            IOSEmailReleasePageObject screen = new IOSEmailReleasePageObject(driver, "en", onboarding);
            String target = System.getProperty("coach.program.target");
            if (requireAnonymous || target == null) screen.finishNewUserOnboarding();
            else screen.finishNewUserOnboarding(Collections.singletonList(target));
            email.continueToToday(screen);
        } else {
            OnboardingPageObjectFactory.get(driver).completeNewUserJourney(goal, this::saveNewOnboardingAccountUserData);
        }
        ProgramSwitchFeaturePageObject flow = new ProgramSwitchFeaturePageObject(driver);
        flow.openToday();
        return flow;
    }

    private void finishAndroidJourney(AndroidOnboardingPageObject onboarding, boolean requireAnonymous) {
        String target = System.getProperty("coach.program.target");
        List<String> secondary = target == null ? Collections.emptyList() : Collections.singletonList(target);
        if (requireAnonymous) {
            onboarding.finishAnonymousNewUserJourneyToToday(secondary, true);
        } else onboarding.finishNewUserJourneyToToday(secondary, true);
    }

    private void openAndChooseProgram(ProgramSwitchFeaturePageObject flow, String title) {
        flow.openSelector();
        if (IOSNewUserEmail.supported()) {
            IOSMyProgramsPageObject programs = new IOSMyProgramsPageObject(driver);
            if (programs.isOpen()) {
                programs.tapSavedProgram(title);
                return;
            }
        }
        flow.selectProgramForFirstTime(title);
    }

    @Test @Issue("COA-9549")
    public void testFirstTooltipCancelConfirmAndNoRepeat() {
        if (continuationEnabled()) { continueSwitchChecks(); return; }
        ProgramSwitchFeaturePageObject flow = completeFirstItem();
        String target = System.getProperty("coach.program.target");
        Assert.assertNotNull("Configure -Dcoach.program.target to a different available program", target);
        // On Him iOS the tooltip makes the underlying program header inaccessible.
        iOSProgramSelectorPageObject selector = IOSNewUserEmail.supported()
                ? new iOSProgramSelectorPageObject(driver) : null;
        if (selector != null) {
            flow.dismissFirstTooltip();
            selector.returnToTodayAfterProgramOverlay();
        }
        String original = flow.activeProgram();
        Assert.assertNotEquals("Destination must differ from active program", original, target);
        if (selector == null) flow.dismissFirstTooltip();

        openAndChooseProgram(flow, target);
        flow.waitForConfirmation();
        flow.cancelConfirmation();
        if (selector != null) selector.returnToTodayAfterProgramOverlay();
        Assert.assertEquals("Cancel changed the active program", original, flow.activeProgram());

        openAndChooseProgram(flow, target);
        flow.waitForConfirmation();
        flow.confirmSwitch();
        if (selector == null) flow.waitForProgram(target);
        flow.waitForSecondTooltip();
        flow.dismissSecondTooltip();
        if (selector != null) {
            selector.returnToTodayAfterProgramOverlay();
            flow.waitForProgram(target);
        }

        openAndChooseProgram(flow, original);
        flow.assertConfirmationAbsent();
        flow.waitForProgram(original);
        flow.assertTooltipsAbsent();
        closeAndReopenCoachApplication();
        if (selector != null) {
            // A subscription offer can precede Today. Preserve either tooltip as a failure.
            new IOSProgramSelectionPageObject(driver).closeOptionalStartupPrompts();
            flow.assertTooltipsAbsent();
        }
        flow.openToday();
        flow.assertTooltipsAbsent();
    }

    @Test @Issue("COA-9549")
    public void testFirstTooltipForFreshAnonymousAccountAfterReinstall() throws Exception {
        if (continuationEnabled()) {
            if (sameAccountReinstallConfigured()) continueSameAccountReinstall();
            else continueReinstallChecks();
            return;
        }
        Platform platform = Platform.getInstance();
        if (!lib.TestFlightHandoff.enabled()) {
            Assert.assertNotNull("Automated reinstall requires -Dios.app or -Dandroid.app", platform.isAndroid()
                    ? platform.getAndroidAppPath() : platform.getIOSAppPath());
        }
        ProgramSwitchFeaturePageObject flow = completeFirstItem(true);
        flow.dismissFirstTooltip();
        restoreAccountUserData();
        // TestFlight restores the signed-in profile across reinstall. Only sign out
        // a profile linked by this test. A dismissible form keeps the anonymous path.
        if (email.linkedDuringTest(firstProfile)) {
            Assert.assertTrue("QA profile changed before sign-out", firstProfile.equals(email.currentProfile()));
            new iOSProgramSelectorPageObject(driver).returnToTodayAfterProgramOverlay();
            new iOSCoachFlowPageObject(driver).logOutNewUserBeforeReinstall();
        }
        Assert.assertTrue("Reinstall requires an Appium mobile driver", driver instanceof InteractsWithApps);
        String appId = platform.isAndroid() ? platform.getAndroidAppPackage() : platform.getIOSBundleId();
        String appPath = platform.isAndroid() ? platform.getAndroidAppPath() : platform.getIOSAppPath();
        InteractsWithApps apps = (InteractsWithApps) driver;
        if (lib.TestFlightHandoff.enabled()) {
            lib.TestFlightHandoff.perform(driver, "reinstall-rc");
        } else {
            Assert.assertTrue("Could not uninstall feature build", apps.removeApp(appId));
            apps.installApp(appPath);
        }
        apps.activateApp(appId);
        completeFirstItem(true);
    }

    boolean continuationEnabled() {
        boolean enabled = Boolean.getBoolean("coach.program.continueAfterKnownEarlyTooltip");
        if (enabled) Assert.assertTrue("Known-tooltip continuation requires Android", Platform.getInstance().isAndroid());
        return enabled;
    }

    static boolean sameAccountReinstallConfigured() {
        String contract = System.getProperty("coach.program.reinstallContract", "fresh-anonymous");
        if ("same-account".equals(contract)) return true;
        if ("fresh-anonymous".equals(contract)) return false;
        throw new IllegalArgumentException("Unknown program reinstall contract: " + contract);
    }

    /** COA-9597 logs back into the same account; anonymous reinstall remains a separate contract. */
    private void continueSameAccountReinstall() throws Exception {
        Assert.assertTrue("Same-account continuation requires Android and explicit known-bug continuation", continuationEnabled());
        continuationCase = "same-account-reinstall";
        continuation = new ContinuationState("tooltip-seen-before-reinstall", "identity-before-reinstall",
                "item-incomplete-before-reinstall", "apk-reinstalled", "fresh-start-after-reinstall",
                "identity-after-reinstall", "same-program-after-reinstall", "item-incomplete-after-reinstall",
                "tooltip-reset-after-reinstall", "after-reinstall-first-item");
        lib.TestData.TestAccount account = lib.TestData.existingProgressAccount();
        String item = System.getProperty("coach.program.itemTitle");
        Assert.assertNotNull("Same-account reinstall needs an explicit uncompleted text lesson", item);
        try {
            ProgramSwitchFeaturePageObject flow = loginSameAccount(account);
            if (!flow.isFirstTooltipVisible()) {
                String preparationItem = System.getProperty("coach.program.preReinstallItemTitle");
                Assert.assertNotNull("Fixture must show the first tooltip or configure a different pre-reinstall item", preparationItem);
                Assert.assertNotEquals("Keep the tested post-reinstall item incomplete", item, preparationItem);
                flow.completeDailyPlanItem(preparationItem);
            }
            flow.waitForFirstTooltip();
            checkpoint("tooltip-seen-before-reinstall", "PASS", "The configured account saw Tooltip 1 before APK removal");
            if (System.getProperty("coach.program.preReinstallItemTitle") == null)
                checkpoint("before-reinstall-early-tooltip", "KNOWN_BUG", "APP-07: tooltip shown before the prepared uncompleted item");
            flow.dismissFirstTooltip(); flow.returnToDailyAfterTooltip();
            verifySameAccount(account, "identity-before-reinstall");
            String program = flow.activeProgram();
            lib.ui.BookmarksPageObject completion = lib.ui.factories.BookmarksPageObjectFactory.get(driver);
            completion.assertDailyPlanItemNotCompleted(item);
            checkpoint("item-incomplete-before-reinstall", "PASS", "Prepared available item remains incomplete: " + item);
            Allure.addAttachment("Same-account logcat before reinstall", "text/plain", DriverLogCollector.collect(driver), "log");
            Platform platform = Platform.getInstance();
            InteractsWithApps apps = (InteractsWithApps) driver;
            Assert.assertTrue("Could not remove requested APK", apps.removeApp(platform.getAndroidAppPackage()));
            apps.installApp(platform.getAndroidAppPath()); apps.activateApp(platform.getAndroidAppPackage());
            lib.UpdateEvidence.attachInstalledBuild(driver);
            checkpoint("apk-reinstalled", "PASS", "Removed and installed the exact requested APK");
            new AndroidOnboardingPageObject(driver).assertFreshStartIsDisplayed();
            checkpoint("fresh-start-after-reinstall", "PASS", "A real reinstall returned to Welcome");
            flow = loginSameAccount(account);
            boolean resetShown = flow.isFirstTooltipVisible();
            if (resetShown) {
                checkpoint("after-reinstall-early-tooltip", "KNOWN_BUG", "APP-07: Tooltip 1 reset after reinstall but appeared before completing the item");
                flow.dismissFirstTooltip(); flow.returnToDailyAfterTooltip();
            }
            resetShown |= verifySameAccount(account, "identity-after-reinstall");
            Assert.assertEquals("Reinstall/login changed the saved active program", program, flow.activeProgram());
            checkpoint("same-program-after-reinstall", "PASS", program);
            completion.assertDailyPlanItemNotCompleted(item);
            checkpoint("item-incomplete-after-reinstall", "PASS", "Same account retains the prepared incomplete item");
            flow.completeDailyPlanItem(item);
            if (!resetShown) { flow.waitForFirstTooltip(); resetShown = true; }
            if (flow.isFirstTooltipVisible()) {
                checkpoint("after-reinstall-tooltip-after-finish", "PASS", "Tooltip 1 observed after FINISH");
                flow.dismissFirstTooltip(); flow.returnToDailyAfterTooltip();
            }
            Assert.assertTrue("Tooltip 1 never reset for the same account", resetShown);
            checkpoint("tooltip-reset-after-reinstall", "PASS", "Tooltip 1 shown again for the same account; early timing is reported separately");
            completion.assertDailyPlanItemCompleted(item);
            checkpoint("after-reinstall-first-item", "PASS", "Uncompleted item changed to Completed through FINISH: " + item);
        } catch (AssertionError | RuntimeException failure) {
            continuation.add("aborted", "FAIL", failure.getMessage()); throw failure;
        } finally { finishContinuation(); }
        Assert.assertTrue("Same-account reinstall has failed or missing checkpoints", continuation.passed());
    }

    private ProgramSwitchFeaturePageObject loginSameAccount(lib.TestData.TestAccount account) {
        new lib.ui.android.AndroidPermissionPageObject(driver).dismissSystemNotificationPromptIfPresent();
        lib.ui.android.AndroidCoachFlowPageObject coach = new lib.ui.android.AndroidCoachFlowPageObject(driver);
        coach.waitForStartScreen();
        coach.authenticateForFixtureSetup(account.getEmail(), account.getOtp());
        saveAccountUserData(account.getEmail());
        AndroidOnboardingPageObject onboarding = new AndroidOnboardingPageObject(driver);
        onboarding.completePostAuthQuestionnaire(true);
        onboarding.waitForToday();
        return new ProgramSwitchFeaturePageObject(driver);
    }

    private boolean verifySameAccount(lib.TestData.TestAccount account, String stage) {
        lib.ui.android.AndroidCoachFlowPageObject coach = new lib.ui.android.AndroidCoachFlowPageObject(driver);
        coach.openProfile(); coach.assertAuthenticatedProfileForEmail(account.getEmail());
        coach.returnToMainScreenFromProfile();
        ProgramSwitchFeaturePageObject flow = new ProgramSwitchFeaturePageObject(driver);
        boolean lateTooltip = flow.isFirstTooltipVisible();
        if (lateTooltip) checkpoint(stage + "-early-tooltip", "KNOWN_BUG", "APP-07: first tooltip repeated after returning from Profile");
        coach.dismissMainTabOverlaysIfPresent();
        Assert.assertFalse("Cannot inspect completion markers under a program tooltip", flow.isProgramTooltipVisible());
        checkpoint(stage, "PASS", "Profile email matches the same Keychain-backed QA identity; address omitted");
        return lateTooltip;
    }

    static final class ContinuationState {
        final List<Map<String, Object>> events = new ArrayList<>();
        final Set<String> required;
        ContinuationState(String... required) { this.required = new LinkedHashSet<>(Arrays.asList(required)); }
        void add(String stage, String status, String detail) {
            Assert.assertTrue("Unknown checkpoint status", Arrays.asList("PASS", "FAIL", "BLOCKED", "KNOWN_BUG").contains(status));
            Map<String, Object> event = new LinkedHashMap<>();
            event.put("stage", stage); event.put("status", status); event.put("detail", detail);
            events.add(event);
        }
        boolean passed() {
            Set<Object> completed = new HashSet<>();
            for (Map<String, Object> e : events) {
                if (Arrays.asList("FAIL", "BLOCKED").contains(e.get("status"))) return false;
                if ("PASS".equals(e.get("status"))) completed.add(e.get("stage"));
            }
            return !completed.isEmpty() && completed.containsAll(required);
        }
    }

    private ContinuationState continuation;
    private String continuationCase;

    private void checkpoint(String stage, String status, String detail) {
        continuation.add(stage, status, detail);
        String label = continuationCase + "-" + continuation.events.size() + "-" + stage;
        try {
            String raw = driver.getPageSource();
            String sanitized = DriverLogCollector.sanitize(raw);
            String xml = AndroidDiagnosticSource.sanitizeSystemWindows(sanitized);
            Files.createDirectories(Paths.get("target", "page-source"));
            Files.write(Paths.get("target", "page-source", label + ".xml"), xml.getBytes(StandardCharsets.UTF_8));
            Allure.addAttachment(label, "application/xml", xml, "xml");
            if (raw.equals(sanitized) && !raw.contains("smsVerifyView") && !raw.contains("edtEmail")
                    && Platform.getInstance().getAndroidAppPackage().equals(
                        ((io.appium.java_client.android.AndroidDriver) driver).getCurrentPackage())) {
                byte[] png = driver.getScreenshotAs(OutputType.BYTES);
                Files.createDirectories(Paths.get("target", "screenshots"));
                Files.write(Paths.get("target", "screenshots", label + ".png"), png);
                Allure.addAttachment(label, "image/png", new ByteArrayInputStream(png), "png");
            }
        } catch (Exception failure) {
            throw new IllegalStateException("Cannot capture continuation checkpoint " + stage, failure);
        }
    }

    private boolean verify(String stage, Runnable check) {
        try { check.run(); checkpoint(stage, "PASS", "Verified in UI"); return true; }
        catch (AssertionError | TimeoutException failure) {
            checkpoint(stage, "FAIL", failure.getMessage()); return false;
        }
    }

    private ProgramSwitchFeaturePageObject continueThroughFirstItem(boolean anonymous, String phase) {
        ProgramSwitchFeaturePageObject flow = prepareFirstDaily(anonymous);
        Assert.assertEquals("New installation must start at zero progress", "0%", flow.androidProgress().replace(" ", "").replace("\u00a0", ""));
        boolean early = flow.isFirstTooltipVisible();
        checkpoint(phase + "-first-daily", early ? "KNOWN_BUG" : "PASS", early ? "APP-07 / COA-9298: tooltip before first completed item" : "No early tooltip");
        if (early) { flow.dismissFirstTooltip(); flow.returnToDailyAfterTooltip(); }
        if (Boolean.getBoolean("coach.program.returningZeroProgressFixture")) {
            String original = flow.activeProgram();
            flow.openSelector(); flow.ensureSavedDestination(System.getProperty("coach.program.target"));
            flow.returnToDailyAfterTooltip();
            Assert.assertEquals("Saving a Secondary program must not perform the tested switch", original, flow.activeProgram());
            if (flow.isFirstTooltipVisible()) {
                early = true;
                checkpoint(phase + "-after-secondary", "KNOWN_BUG", "APP-07: tooltip before first completed item after saving Secondary");
                flow.dismissFirstTooltip(); flow.returnToDailyAfterTooltip();
            }
        }
        String item = Boolean.getBoolean("coach.program.useFirstLesson") ? flow.firstDailyLessonTitle() : System.getProperty("coach.program.itemTitle");
        Assert.assertNotNull("Continuation needs an independently identified first item", item);
        lib.ui.BookmarksPageObject completion = lib.ui.factories.BookmarksPageObjectFactory.get(driver);
        completion.assertDailyPlanItemNotCompleted(item);
        flow.completeDailyPlanItem(item);
        // Linked fixture setup may consume this hint while restoring its journey.
        // Its trigger stays in the strict new-user scenario; this mode checks the switch controls.
        if (!early && !Boolean.getBoolean("coach.program.returningZeroProgressFixture"))
            verify(phase + "-first-tooltip-after-item", flow::waitForFirstTooltip);
        if (flow.isFirstTooltipVisible()) {
            checkpoint(phase + "-tooltip-after-finish", "PASS", "First tooltip observed after FINISH; dismiss before checking the rendered completion tick");
            flow.dismissFirstTooltip(); flow.returnToDailyAfterTooltip();
        }
        // The tooltip dims the tick's white pixels. Check the unobstructed card,
        // retaining both incomplete-before and completed-after assertions.
        completion.assertDailyPlanItemCompleted(item);
        checkpoint(phase + "-first-item", "PASS", "Daily item changed from incomplete to completed through FINISH: " + item);
        return flow;
    }

    private void finishContinuation() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("schema", "program-switch-continuation-v1");
        result.put("case", continuationCase); result.put("events", continuation.events);
        result.put("downstreamPassed", continuation.passed()); result.put("strictRegressionPass", false);
        result.put("fixtureType", "same-account-reinstall".equals(continuationCase) ? "same linked production QA before/after reinstall; COA-9597"
                : Boolean.getBoolean("coach.program.returningZeroProgressFixture")
                ? "linked-production-QA-zero-progress; first-tooltip trigger excluded after explicit fixture setup"
                : "new-user-onboarding");
        Allure.addAttachment("Program switch continuation result", "application/json", DriverLogCollector.sanitize(new Json().toJson(result)), "json");
        Allure.addAttachment("Continuation app logcat", "text/plain", DriverLogCollector.collect(driver), "log");
    }

    private void continueSwitchChecks() {
        continuation = new ContinuationState("first-confirmation", "cancel-keeps-original", "confirmation-after-cancel",
                "confirm-action", "selected-program", "second-tooltip", "no-repeated-confirmation",
                "no-repeated-tooltips", "cold-launch-no-repeat"); continuationCase = "switch";
        try {
            ProgramSwitchFeaturePageObject flow = continueThroughFirstItem(false, "initial");
            String original = flow.activeProgram(), target = System.getProperty("coach.program.target");
            Assert.assertNotNull("Configure the Secondary destination", target);
            Assert.assertNotEquals(original, target);
            flow.openSelector();
            flow.ensureSavedDestination(target);
            checkpoint("target-in-selector", "PASS", "Destination is saved without switching the active program");
            flow.selectProgramForFirstTime(target);
            boolean firstConfirmation = verify("first-confirmation", flow::waitForConfirmation);
            boolean switched = false, confirmed = false;
            if (firstConfirmation) {
                verify("before-cancel-original", () -> Assert.assertEquals(original, flow.activeProgram()));
                flow.cancelConfirmation();
                boolean cancelKeptOriginal = verify("cancel-keeps-original", () -> Assert.assertEquals(original, flow.activeProgram()));
                if (cancelKeptOriginal) {
                    flow.openSelector(); flow.selectProgramForFirstTime(target);
                    boolean repeated = verify("confirmation-after-cancel", flow::waitForConfirmation);
                    if (repeated) { flow.confirmSwitch(); confirmed = true; checkpoint("confirm-action", "PASS", "Confirmed first switch"); }
                    else checkpoint("confirm-action", "BLOCKED", "Confirmation absent after Cancel");
                    switched = verify("selected-program", () -> flow.waitForProgram(target));
                } else checkpoint("confirm-action", "BLOCKED", "Cancel changed the active program");
            } else {
                checkpoint("cancel-action", "BLOCKED", "No confirmation to cancel");
                checkpoint("confirm-action", "BLOCKED", "No confirmation to confirm");
                switched = verify("selected-program", () -> flow.waitForProgram(target));
            }
            if (switched) {
                boolean secondShown = verify("second-tooltip", flow::waitForSecondTooltip);
                if (secondShown) flow.dismissSecondTooltip();
                flow.openSelector(); flow.selectProgramForFirstTime(original);
                flow.waitForDecisionOrProgram(original);
                if (confirmed) verify("no-repeated-confirmation", flow::assertConfirmationAbsent);
                else checkpoint("no-repeated-confirmation", "BLOCKED", "A first confirmed switch was not available");
                if (flow.isConfirmationVisible()) flow.confirmSwitch();
                flow.waitForProgram(original);
                if (secondShown) verify("no-repeated-tooltips", flow::assertTooltipsAbsent);
                else checkpoint("no-repeated-tooltips", "BLOCKED", "Second tooltip was never observed");
                closeAndReopenCoachApplication();
                new AndroidOnboardingPageObject(driver).closePaywallsAndPopups(); flow.openToday();
                if (secondShown) verify("cold-launch-no-repeat", flow::assertTooltipsAbsent);
                else checkpoint("cold-launch-no-repeat", "BLOCKED", "Second tooltip was never observed");
            } else checkpoint("second-tooltip", "BLOCKED", "Target program did not become active");
        } catch (AssertionError | RuntimeException failure) {
            continuation.add("aborted", "FAIL", failure.getMessage()); throw failure;
        } finally { finishContinuation(); }
        Assert.assertTrue("Continuation has failed or blocked checkpoints; see structured result", continuation.passed());
    }

    private void continueReinstallChecks() {
        continuation = new ContinuationState("before-reinstall-first-item", "before-reinstall-no-repeat", "apk-reinstalled",
                "after-reinstall-first-item", "fresh-anonymous-after-reinstall"); continuationCase = "reinstall";
        try {
            ProgramSwitchFeaturePageObject before = anonymousReinstallPhase("before-reinstall");
            if (before != null) {
                closeAndReopenCoachApplication(); new AndroidOnboardingPageObject(driver).closePaywallsAndPopups(); before.openToday();
                verify("before-reinstall-no-repeat", before::assertTooltipsAbsent);
            } else checkpoint("before-reinstall-no-repeat", "BLOCKED", "The anonymous first-item precondition was unavailable");
            Allure.addAttachment("Logcat before reinstall", "text/plain", DriverLogCollector.collect(driver), "log");
            restoreAccountUserData();
            Platform platform = Platform.getInstance();
            InteractsWithApps apps = (InteractsWithApps) driver;
            Assert.assertTrue("Could not uninstall requested APK", apps.removeApp(platform.getAndroidAppPackage()));
            apps.installApp(platform.getAndroidAppPath()); apps.activateApp(platform.getAndroidAppPackage());
            lib.UpdateEvidence.attachInstalledBuild(driver);
            checkpoint("apk-reinstalled", "PASS", "Removed and installed the exact requested APK");
            new AndroidOnboardingPageObject(driver).assertFreshStartIsDisplayed();
            checkpoint("fresh-start-after-reinstall", "PASS", "A real reinstall returned to Welcome");
            anonymousReinstallPhase("after-reinstall");
            boolean freshDaily = continuation.events.stream().anyMatch(e -> "after-reinstall-first-daily".equals(e.get("stage")));
            checkpoint("fresh-anonymous-after-reinstall", freshDaily ? "PASS" : "BLOCKED", freshDaily
                    ? "Fresh Start, questionnaire and zero-progress Daily reached without email registration; item access is reported separately"
                    : "The new anonymous cohort required email before Daily; no account was silently registered");
        } catch (AssertionError | RuntimeException failure) {
            continuation.add("aborted", "FAIL", failure.getMessage()); throw failure;
        } catch (Exception failure) {
            continuation.add("aborted", "FAIL", failure.getMessage());
            throw new IllegalStateException("Reinstall continuation failed", failure);
        }
        finally { finishContinuation(); }
        Assert.assertTrue("Continuation has failed or blocked checkpoints; see structured result", continuation.passed());
    }

    private ProgramSwitchFeaturePageObject anonymousReinstallPhase(String phase) {
        try { return continueThroughFirstItem(true, phase); }
        catch (AssertionError | TimeoutException failure) {
            if (new AndroidOnboardingPageObject(driver).isRequiredEmailVisible()) {
                checkpoint(phase + "-anonymous-data", "BLOCKED", "Mandatory email makes this natural cohort ineligible for anonymous Daily");
            } else if (new AndroidSubscriptionPageObject(driver).isPaywallDisplayed()) {
                boolean dailyReached = continuation.events.stream().anyMatch(e -> (phase + "-first-daily").equals(e.get("stage")));
                checkpoint(phase + (dailyReached ? "-item-access" : "-setup-paywall"), "BLOCKED", dailyReached
                        ? "Daily item requires Premium; Play billing is unavailable for a fresh anonymous fixture"
                        : "An unpriced onboarding paywall blocks anonymous setup before Daily; Play Billing is unavailable");
            } else throw failure;
            return null;
        }
    }

    @Override protected void cleanupSessionForNextTest() {
        lib.TestFlightHandoff.ensureRCIfEnabled(driver);
        super.cleanupSessionForNextTest();
    }
}
