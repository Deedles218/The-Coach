package tests;

import lib.IOSPreprodTestCase;
import lib.Platform;
import lib.TestData;
import lib.ui.ios.iOSCoachFlowPageObject;
import lib.ui.ios.IOSMyProgramsPageObject;
import lib.ui.ios.IOSProgramSelectionPageObject;
import lib.ui.ios.IOSPurchasedOnboardingPageObject;
import io.appium.java_client.ios.IOSDriver;
import org.junit.Assert;
import org.junit.Test;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.json.Json;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;

/** Observe the first purchased-user entry; normal login helpers stop before automatic dashboard setup. */
public class PurchasedOnboardingScreenshotsTests extends IOSPreprodTestCase {
    private Path outputDirectory;

    @Override @org.junit.Before public void setUp() throws Exception {
        String program = System.getProperty("coach.purchaseOnboarding.program");
        Assert.assertTrue("Supply the purchased program ID", program != null && program.matches("[a-z0-9_]{1,80}"));
        String email = System.getenv("COACH_EXISTING_PROGRESS_EMAIL");
        Assert.assertTrue("Supply the confirmed QA email", email != null && !email.trim().isEmpty());
        Path root = Paths.get(System.getProperty("coach.purchaseOnboarding.output", "target/purchased-onboarding"));
        Files.createDirectories(root);
        outputDirectory = Files.createTempDirectory(root, program + "-");
        super.setUp();
    }

    @Override protected void cleanupSessionForNextTest() { }

    @Test public void requestCodeForPurchasedAccount() throws Exception {
        String email = System.getenv("COACH_EXISTING_PROGRESS_EMAIL");
        Assert.assertNotNull("Supply the user-provided account email", email);
        iOSCoachFlowPageObject login = new iOSCoachFlowPageObject(driver);
        login.activateAppIfPossible();
        if (login.isElementVisible("id:My programs")) new IOSMyProgramsPageObject(driver).closeProgramSelector();
        prepareLogout(login);
        login.openLoginFlow();
        login.typeLoginEmail(email);
        login.submitLoginEmail();
        login.assertOtpScreenIsDisplayedForEmail(email);
        Map<String,Object> state = new LinkedHashMap<>();
        state.put("stage", "OTP_REQUESTED");
        state.put("bundle", Platform.getInstance().getIOSBundleId());
        Path out = output();
        Files.createDirectories(out);
        Files.write(out.resolve("login-stage.json"), new Json().toJson(state).getBytes(StandardCharsets.UTF_8));
    }

    @Test public void captureFirstScreenAfterCode() throws Exception {
        String email = System.getenv("COACH_EXISTING_PROGRESS_EMAIL");
        String code = System.getenv("COACH_EXISTING_PROGRESS_OTP");
        Assert.assertNotNull("Supply the current account's security code", code);
        iOSCoachFlowPageObject login = new iOSCoachFlowPageObject(driver);
        login.activateAppIfPossible();
        login.assertOtpScreenIsDisplayedForEmail(email);
        login.typeSecurityCode(code);
        login.waitForElementNotVisible("id:ENTER SECURITY CODE", "OTP did not authorize the purchased account", 30);
        login.waitForElementNotVisible("id:auth_loading", "Authorization is still loading", 30);
        savePurchasedProfile();
        Files.createDirectories(output());
        Files.write(output().resolve("01-after-login.png"), ((TakesScreenshot)driver).getScreenshotAs(OutputType.BYTES));
        Files.write(output().resolve("01-after-login.xml"), TestData.sanitizeSensitiveData(driver.getPageSource()).getBytes(StandardCharsets.UTF_8));
    }

    private Path output() {
        return outputDirectory;
    }

    @Test public void loginFreshPurchasedAccountAndCapture() throws Exception {
        Assert.assertNotNull("Supply the current QA login code", System.getenv("COACH_EXISTING_PROGRESS_OTP"));
        String bundle = Platform.getInstance().getIOSBundleId();
        ((IOSDriver)driver).terminateApp(bundle);
        Map<String,Object> cleanupLaunch = new LinkedHashMap<>();
        cleanupLaunch.put("bundleId", bundle);
        cleanupLaunch.put("arguments", Arrays.asList("-programOnboardingV1ShownKey", "YES"));
        driver.executeScript("mobile: launchApp", cleanupLaunch);
        iOSCoachFlowPageObject login = new iOSCoachFlowPageObject(driver);
        login.activateAppIfPossible();
        if (login.isElementVisible("id:My programs")) new IOSMyProgramsPageObject(driver).closeProgramSelector();
        prepareLogout(login);
        ((IOSDriver)driver).terminateApp(bundle);
        Map<String,Object> launch = new LinkedHashMap<>();
        launch.put("bundleId", bundle);
        launch.put("arguments", Arrays.asList("-programOnboardingV1ShownKey", "NO"));
        driver.executeScript("mobile: launchApp", launch);
        login.openLoginFlow();
        login.typeLoginEmail(System.getenv("COACH_EXISTING_PROGRESS_EMAIL"));
        login.submitLoginEmail();
        login.assertOtpScreenIsDisplayedForEmail(System.getenv("COACH_EXISTING_PROGRESS_EMAIL"));
        login.typeSecurityCode(System.getenv("COACH_EXISTING_PROGRESS_OTP"));
        login.waitForElementNotPresent("id:ENTER SECURITY CODE", "Authorization did not leave the code entry", 45);
        captureOnboarding();
    }

    @Test public void captureCurrentOnboardingAndFinish() throws Exception {
        String uid = System.getenv("COACH_PROGRAM_SELECTION_UID");
        Assert.assertTrue("Resuming requires the prepared purchased profile",
                uid != null && uid.equals(lib.SimulatorTestIdentity.currentUid()));
        new iOSCoachFlowPageObject(driver).activateAppIfPossible();
        captureOnboarding();
    }

    @SuppressWarnings("unchecked")
    private void captureOnboarding() throws Exception {
        Files.createDirectories(output());
        Map<String,Object> result = new LinkedHashMap<>();
        result.put("expected_program", System.getProperty("coach.purchaseOnboarding.program"));
        result.put("status", "BLOCKED");
        try {
            IOSPurchasedOnboardingPageObject screen = new IOSPurchasedOnboardingPageObject(driver);
            screen.waitForEntry();
            savePurchasedProfile();
            shot("10-onboarding-entry");
            screen.openRecommendation();
            String title = System.getProperty("coach.purchaseOnboarding.title");
            boolean checkApi = System.getenv("COACH_IOS_QA_ID_TOKEN") != null;
            Assert.assertTrue("Supply the purchased title from the QA fixture or enable API verification",
                    checkApi || (title != null && !title.trim().isEmpty()));
            Map<String, Object> api = null;
            if (checkApi) {
                api = readCatalog();
                result.put("api", api);
                if (title == null) title = (String) api.get("expected_title");
            }
            result.put("recommendation_visible_labels", screen.visibleLabels());
            shot("11-recommendation");
            screen.openMainCatalog();
            java.util.Set<String> observed = new java.util.LinkedHashSet<>();
            boolean end = false;
            boolean visible = false;
            for (int page = 0; page < 12; page++) {
                observed.addAll(screen.mainCatalogTitles());
                shot(String.format("12-onboarding-program-%02d", page + 1));
                if (title != null && screen.isMainProgramVisible(title)) {
                    visible = true;
                    break;
                }
                String before = screen.mainCatalogViewport();
                screen.scrollMainCatalog();
                if (before.equals(screen.mainCatalogViewport())) {
                    end = true;
                    break;
                }
            }
            result.put("onboarding_catalog_titles", observed);
            result.put("catalog_end_verified", end);
            result.put("visible_in_main_picker", visible);
            result.put("expected_title", title);
            Assert.assertTrue("Could not finish inspecting the onboarding catalog", visible || end);
            if (api != null) {
                Assert.assertNotNull("Purchased program is absent from the API catalog", api.get("expected_title"));
                Assert.assertEquals("Purchased fixture title differs from the API catalog", title, api.get("expected_title"));
            }
            Assert.assertTrue("Purchased program is absent from the onboarding picker: " + title, visible);
            new IOSProgramSelectionPageObject(driver).openCardDetails(title);
            screen.waitForElementVisible("id:" + title, "Wrong Learn More program page", 20);
            shot("13-program-preview");
            result.put("status", "PASSED");
        } catch (Throwable failure) {
            result.put("status", "FAILED");
            result.put("error", TestData.sanitizeSensitiveData(failure.getMessage()));
            shot("failure");
            throw failure;
        } finally {
            Files.write(output().resolve("result.json"), new Json().toJson(result).getBytes(StandardCharsets.UTF_8));
        }
    }

    private void savePurchasedProfile() {
        saveAccountUserData(System.getenv("COACH_EXISTING_PROGRESS_EMAIL"),
                System.getenv("COACH_PROGRAM_SELECTION_UID"));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> readCatalog() throws Exception {
        Process reader = new ProcessBuilder("python3", "scripts/read_purchased_onboarding.py", "--device",
                System.getProperty("ios.udid", System.getenv("IOS_UDID")), "--bundle", Platform.getInstance().getIOSBundleId(),
                "--expected-program", System.getProperty("coach.purchaseOnboarding.program"),
                "--output", output().resolve("api-onboarding.json").toString())
                .redirectErrorStream(true).redirectOutput(output().resolve("api.log").toFile()).start();
        try {
            Assert.assertTrue("Account evidence reader timed out", reader.waitFor(90, TimeUnit.SECONDS));
            Assert.assertEquals("Account evidence reader failed; see api.log", 0, reader.exitValue());
            return new Json().toType(new String(Files.readAllBytes(output().resolve("api-onboarding.json")),
                    StandardCharsets.UTF_8), Map.class);
        } finally {
            if (reader.isAlive()) reader.destroyForcibly();
        }
    }

    private void shot(String name) throws Exception {
        Files.write(output().resolve(name + ".png"), ((TakesScreenshot)driver).getScreenshotAs(OutputType.BYTES));
        Files.write(output().resolve(name + "-labels.json"), new Json().toJson(
                new IOSPurchasedOnboardingPageObject(driver).visibleLabels()).getBytes(StandardCharsets.UTF_8));
    }

    private void prepareLogout(iOSCoachFlowPageObject login) {
        try {
            login.ensureLoggedOutOnStartScreen();
        } catch (TimeoutException lateSelector) {
            // The prior user's first-visit selector can arrive after the initial screen check.
            if (!login.isElementVisible("id:My programs")) throw lateSelector;
            new IOSMyProgramsPageObject(driver).swipeSelectorDown();
            login.openProfile();
            login.logOut();
        }
    }
}
