package tests;

import lib.CoreTestCase;
import lib.DailyPlanTourTestCase;
import lib.IOSPreprodTestCase;
import lib.Platform;
import lib.PreparedMobileProfile;
import lib.ui.android.AndroidCoachFlowPageObject;
import lib.ui.ios.iOSCoachFlowPageObject;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.openqa.selenium.Capabilities;
import org.openqa.selenium.ImmutableCapabilities;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MobilePlatformCompatibilityUnitTests {
    private final Map<String, String> previous = new HashMap<>();

    @Before public void configureFixture() {
        for (String key : new String[]{"platform", "android.appPackage", "coach.existingProgress.email",
                "coach.existingProgress.otp", "coach.fixture.environment", "coach.qa.userdata.enabled", "ios.bundleId",
                "coach.ios.testFlightHandoff", "coach.bookmarks.testFlightHandoff"}) {
            previous.put(key, System.getProperty(key));
        }
        System.setProperty("coach.existingProgress.email", "prepared@example.invalid");
        System.setProperty("coach.existingProgress.otp", "fixture-code");
    }

    private static class AccountScenario extends CoreTestCase {
        boolean usesSnapshot() { return accountUserDataEnabled(); }

        void observeIosBundle(String bundle) {
            driver = new RemoteWebDriver() {
                @Override public Capabilities getCapabilities() {
                    return new ImmutableCapabilities("appium:bundleId", bundle);
                }
            };
        }
    }

    private static class PreparedPreprodIOS extends IOSPreprodTestCase {
        boolean usesSnapshot() { return accountUserDataEnabled(); }
    }

    private static class RunnerOwnedTour extends DailyPlanTourTestCase {
        boolean usesSnapshot() { return accountUserDataEnabled(); }
    }

    @Test public void androidProdAndPreprodFixturesEnableSnapshotWithoutAnExtraMavenFlag() {
        System.setProperty("platform", "android");
        System.clearProperty("coach.qa.userdata.enabled");
        AccountScenario test = new AccountScenario();
        System.setProperty("coach.fixture.environment", "prod");
        Assert.assertTrue(test.usesSnapshot());
        System.setProperty("coach.fixture.environment", "preprod");
        Assert.assertTrue(test.usesSnapshot());
        System.setProperty("coach.qa.userdata.enabled", "false");
        Assert.assertFalse(test.usesSnapshot());
    }

    @Test public void installedIosPreprodUsesSnapshotAndTourLeavesItToTheRunner() {
        System.setProperty("platform", "ios");
        System.clearProperty("coach.qa.userdata.enabled");
        System.setProperty("coach.fixture.environment", "preprod");
        Assert.assertTrue(new PreparedPreprodIOS().usesSnapshot());
        Assert.assertFalse(new RunnerOwnedTour().usesSnapshot());
    }

    @Test public void directIosRunEnablesSnapshotsForBothVariantsAndEnvironments() {
        System.setProperty("platform", "ios");
        System.clearProperty("coach.fixture.environment");
        System.clearProperty("coach.qa.userdata.enabled");
        for (String suffix : Arrays.asList("", "-for-her")) {
            AccountScenario test = new AccountScenario();
            String preprod = "com.vamapps.preprod.The-Coach" + suffix;
            String production = "com.vamapps.The-Coach" + suffix;
            System.setProperty("ios.bundleId", preprod);
            Assert.assertTrue(test.usesSnapshot());
            test.observeIosBundle(preprod);
            Assert.assertTrue(test.usesSnapshot());
            test.observeIosBundle(production);
            Assert.assertFalse(test.usesSnapshot());
            System.setProperty("ios.bundleId", production);
            Assert.assertTrue(test.usesSnapshot());
            test.observeIosBundle(preprod);
            Assert.assertFalse(test.usesSnapshot());
        }
    }

    @Test public void directSnapshotDefaultsRespectExplicitFlagsAndAndroidEnvironment() {
        System.setProperty("platform", "ios");
        System.setProperty("ios.bundleId", "com.vamapps.preprod.The-Coach");
        System.clearProperty("coach.fixture.environment");
        System.setProperty("coach.qa.userdata.enabled", "false");
        Assert.assertFalse(new AccountScenario().usesSnapshot());
        System.clearProperty("coach.qa.userdata.enabled");
        System.setProperty("coach.fixture.environment", "prod");
        try {
            new AccountScenario().usesSnapshot();
            Assert.fail("The fixture and installed bundle must agree");
        } catch (IllegalStateException expected) {
            Assert.assertTrue(expected.getMessage().contains("iOS bundle"));
        }
        System.setProperty("platform", "android");
        System.clearProperty("coach.fixture.environment");
        String reviewedApk = System.getenv("COACH_ANDROID_EVIDENCE_APK_SHA256");
        Assert.assertEquals(reviewedApk != null && !reviewedApk.isEmpty(),
                new AccountScenario().usesSnapshot());
    }

    @Test public void testFlightHandoffUsesTheExplicitCoachBundleForSnapshots() {
        System.setProperty("platform", "ios");
        System.clearProperty("coach.fixture.environment");
        System.clearProperty("coach.qa.userdata.enabled");
        System.clearProperty("coach.ios.testFlightHandoff");
        System.clearProperty("coach.bookmarks.testFlightHandoff");
        System.setProperty("ios.bundleId", "com.vamapps.preprod.The-Coach-for-her");
        AccountScenario test = new AccountScenario();
        test.observeIosBundle("com.apple.TestFlight");
        Assert.assertFalse(test.usesSnapshot());
        System.setProperty("coach.ios.testFlightHandoff", "target/testflight-fixture");
        Assert.assertTrue(test.usesSnapshot());
        test.observeIosBundle("com.vamapps.The-Coach-for-her");
        Assert.assertFalse(test.usesSnapshot());
        test.observeIosBundle("com.apple.TestFlight");
        System.setProperty("ios.bundleId", "com.vamapps.The-Coach-for-her");
        Assert.assertTrue(test.usesSnapshot());
        System.setProperty("ios.bundleId", "com.example.unknown");
        Assert.assertFalse(test.usesSnapshot());
    }

    @After public void restoreConfiguration() {
        for (Map.Entry<String, String> entry : previous.entrySet()) {
            if (entry.getValue() == null) System.clearProperty(entry.getKey());
            else System.setProperty(entry.getKey(), entry.getValue());
        }
    }

    private static class IOSScreen extends iOSCoachFlowPageObject {
        final List<String> actions = new ArrayList<>();
        boolean wrongIdentity;
        IOSScreen() { super(null); }
        String todayLocator() { return TAB_TODAY; }
        String profileLocator() { return PROFILE_BUTTON_LEGACY; }
        @Override public void ensureExistingProgressUserIsLoggedIn(String email, String otp) {
            Assert.fail("Prepared iOS verification must not log out or request another OTP");
        }
        @Override public void dismissPreparedSessionStartupPrompts() { actions.add("startup"); }
        @Override public void openToday() { actions.add("Today"); }
        @Override public void openProfile() { actions.add("Profile"); }
        @Override public void assertAuthenticatedProfileForEmail(String email) {
            actions.add("identity");
            Assert.assertEquals("prepared@example.invalid", email);
            Assert.assertFalse("Wrong prepared identity", wrongIdentity);
        }
    }

    private static class AndroidScreen extends AndroidCoachFlowPageObject {
        final List<String> actions = new ArrayList<>();
        AndroidScreen() { super(null); }
        String todayLocator() { return TAB_TODAY; }
        String profileLocator() { return PROFILE_BUTTON; }
        @Override public void ensureExistingProgressUserIsLoggedIn(String email, String otp) {
            Assert.assertEquals("prepared@example.invalid", email);
            Assert.assertEquals("fixture-code", otp);
            actions.add("authenticate");
        }
        @Override public void openToday() { actions.add("Today"); }
        @Override public void openProfile() { actions.add("Profile"); }
        @Override public void assertAuthenticatedProfileForEmail(String email) { actions.add("identity"); }
        @Override public void returnToMainScreenFromProfile() { actions.add("return"); }
    }

    private static class StartupScreen extends iOSCoachFlowPageObject {
        boolean offer = true, specialOffer, unknownBlockingScreen;
        final List<String> actions = new ArrayList<>();
        StartupScreen() { super(new RemoteWebDriver() { }); }
        @Override public WebDriverWait createWait(long timeout) {
            return new WebDriverWait(driver, Duration.ZERO);
        }
        @Override public boolean isElementVisible(String locator) {
            if (locator == null) return false;
            if (locator.contains("Take control of your intimate health") || "id:RESTORE".equals(locator)) return offer;
            if (locator.contains("WITH A SPECIAL OFFER")) return specialOffer;
            return TAB_TODAY.equals(locator) && !offer && !specialOffer && !unknownBlockingScreen;
        }
        @Override public WebElement waitForElementAndClick(String locator, String message, long timeout) {
            Assert.assertTrue("Only recognized offer close buttons may be tapped",
                    "id:ic_outline_close".equals(locator) || "id:SpecialOfferClose".equals(locator));
            actions.add(locator);
            if ("id:ic_outline_close".equals(locator)) { offer = false; specialOffer = true; }
            else specialOffer = false;
            return null;
        }
        @Override public void waitForElementNotVisible(String locator, String message, long timeout) {
            Assert.assertFalse(message, isElementVisible(locator));
        }
    }

    @Test public void androidConstructionCannotReplaceExistingIosNavigation() {
        IOSScreen ios = new IOSScreen();
        new AndroidScreen();
        Assert.assertEquals("id:Today", ios.todayLocator());
        Assert.assertEquals("id:UserProfileImage", ios.profileLocator());
        Assert.assertEquals("id:Today", new IOSScreen().todayLocator());
    }

    @Test public void iosConstructionCannotReplaceExistingAndroidNavigation() {
        AndroidScreen android = new AndroidScreen();
        new IOSScreen();
        String prefix = "id:" + Platform.getInstance().getAndroidAppPackage() + ":id/";
        Assert.assertEquals(prefix + "nav_graph_daily", android.todayLocator());
        Assert.assertEquals(prefix + "btnAction", android.profileLocator());
        Assert.assertEquals(prefix + "nav_graph_daily", new AndroidScreen().todayLocator());
    }

    @Test public void preparedIosIdentityIsCheckedWithoutReauthentication() {
        System.setProperty("platform", "ios");
        IOSScreen ios = new IOSScreen();
        PreparedMobileProfile.verifyFromToday(ios);
        Assert.assertEquals(Arrays.asList("startup", "Today", "Profile", "identity", "Today"), ios.actions);
    }

    @Test public void androidVariantsKeepTheirOwnNavigationBindings() {
        System.setProperty("android.appPackage", "com.vamapps.thecoach");
        AndroidScreen male = new AndroidScreen();
        System.setProperty("android.appPackage", "com.vamapps.thecoach.forher");
        AndroidScreen female = new AndroidScreen();
        Assert.assertEquals("id:com.vamapps.thecoach:id/nav_graph_daily", male.todayLocator());
        Assert.assertEquals("id:com.vamapps.thecoach.forher:id/nav_graph_daily", female.todayLocator());
    }

    @Test public void wrongPreparedIosIdentityFailsWithoutReplacingTheSession() {
        System.setProperty("platform", "ios");
        IOSScreen ios = new IOSScreen();
        ios.wrongIdentity = true;
        try {
            PreparedMobileProfile.verifyFromToday(ios);
            Assert.fail("Wrong prepared identity was accepted");
        } catch (AssertionError expected) {
            Assert.assertEquals("Wrong prepared identity", expected.getMessage());
        }
        Assert.assertEquals(Arrays.asList("startup", "Today", "Profile", "identity", "Today"), ios.actions);
    }

    @Test public void androidStillRestoresAndVerifiesItsConfiguredAccount() {
        System.setProperty("platform", "android");
        AndroidScreen android = new AndroidScreen();
        PreparedMobileProfile.verifyFromToday(android);
        Assert.assertEquals(Arrays.asList("authenticate", "Today", "Profile", "identity", "return"), android.actions);
    }

    @Test public void preparedStartupClosesBothRecognizedOffersWithoutBuying() {
        StartupScreen screen = new StartupScreen();
        screen.dismissPreparedSessionStartupPrompts();
        Assert.assertEquals(Arrays.asList("id:ic_outline_close", "id:SpecialOfferClose"), screen.actions);
    }

    @Test public void alreadyPreparedNavigationDoesNotTapAnyOfferControl() {
        StartupScreen screen = new StartupScreen();
        screen.offer = false;
        screen.dismissPreparedSessionStartupPrompts();
        Assert.assertTrue(screen.actions.isEmpty());
    }

    @Test public void unrecognizedStartupScreenIsNotDismissed() {
        StartupScreen screen = new StartupScreen();
        screen.offer = false;
        screen.unknownBlockingScreen = true;
        try {
            screen.dismissPreparedSessionStartupPrompts();
            Assert.fail("Unrecognized startup screen was accepted");
        } catch (TimeoutException expected) {
            Assert.assertTrue(screen.actions.isEmpty());
        }
    }
}
