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
import lib.PreparedMobileProfile;
import lib.TestData;
import lib.ui.CoachFlowPageObject;
import lib.ui.factories.CoachFlowPageObjectFactory;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

@Epic(value = "The Coach Profile")
public class CoachProfileTests extends CoreTestCase {
    private final boolean preparedProfile = Boolean.getBoolean("coach.profile.preparedProfile");
    private boolean preservePreparedProfile;

    @Before @Override public void setUp() throws Exception {
        if (preparedProfile) PreparedMobileProfile.assertPreservationAllowed();
        super.setUp();
    }

    @Override protected void cleanupSessionForNextTest() {
        if (!preservePreparedProfile) super.cleanupSessionForNextTest();
    }

    @Test
    @Features(value = {@Feature(value = "Profile"), @Feature(value = "Authorization")})
    @DisplayName("COA-7205 Profile screen shows progress and settings blocks")
    @Description("Starts from the existing-progress account, opens Profile from Today, and verifies the main profile metrics and action blocks.")
    @Step("Start test test01ProfileScreenShowsProgressAndSettings")
    @Severity(value = SeverityLevel.BLOCKER)
    public void test01ProfileScreenShowsProgressAndSettings() {
        requireMobilePlatform();

        CoachFlowPageObject coachFlow = CoachFlowPageObjectFactory.get(driver);
        Assert.assertNotNull("Coach page object is not available for current platform", coachFlow);

        TestData.TestAccount account = TestData.existingProgressAccount();
        coachFlow.ensureExistingProgressUserIsLoggedIn(account.getEmail(), account.getOtp());
        coachFlow.openProfile();
        coachFlow.assertProfileScreenIsDisplayed();
    }

    @Test
    @io.qameta.allure.Issue("COA-7204")
    @Features(value = {@Feature(value = "Profile"), @Feature(value = "Navigation")})
    @DisplayName("COA-8503 Profile can be opened from main tabs")
    @Description("Verifies Profile access from Today and Explore for an authorized existing-progress user.")
    @Step("Start test test02ProfileCanBeOpenedFromMainTabs")
    @Severity(value = SeverityLevel.CRITICAL)
    public void test02ProfileCanBeOpenedFromMainTabs() {
        requireMobilePlatform();

        CoachFlowPageObject coachFlow = CoachFlowPageObjectFactory.get(driver);
        Assert.assertNotNull("Coach page object is not available for current platform", coachFlow);

        if (preparedProfile) {
            preservePreparedProfile = true;
            PreparedMobileProfile.verifyFromToday(coachFlow);
        } else {
            TestData.TestAccount account = TestData.existingProgressAccount();
            coachFlow.ensureExistingProgressUserIsLoggedIn(account.getEmail(), account.getOtp());
        }
        coachFlow.assertProfileCanBeOpenedFromMainTabs();
    }

    @Test
    @Features(value = {@Feature(value = "Profile"), @Feature(value = "Account safety")})
    @DisplayName("COA-8502 Delete account confirmation can be cancelled")
    @Description("Opens the destructive delete-account confirmation and cancels it; the test never confirms account deletion.")
    @Step("Start test test03DeleteAccountConfirmationCanBeCancelled")
    @Severity(value = SeverityLevel.CRITICAL)
    public void test03DeleteAccountConfirmationCanBeCancelled() {
        org.junit.Assume.assumeTrue("Android has no account deletion feature (confirmed by the user); not applicable", Platform.getInstance().isIOS());

        CoachFlowPageObject coachFlow = CoachFlowPageObjectFactory.get(driver);
        Assert.assertNotNull("Coach page object is not available for current platform", coachFlow);

        TestData.TestAccount account = TestData.existingProgressAccount();
        coachFlow.ensureExistingProgressUserIsLoggedIn(account.getEmail(), account.getOtp());
        coachFlow.openProfile();
        coachFlow.verifyDeleteAccountDialogAndCancel();
    }

    @Test
    @Features(value = {@Feature(value = "Profile"), @Feature(value = "Authorization")})
    @DisplayName("COA-8500 Authorized user can log out")
    @Description("Logs out from Profile and verifies the start screen is displayed.")
    @Step("Start test test04AuthorizedUserCanLogOut")
    @Severity(value = SeverityLevel.BLOCKER)
    public void test04AuthorizedUserCanLogOut() {
        requireMobilePlatform();

        CoachFlowPageObject coachFlow = CoachFlowPageObjectFactory.get(driver);
        Assert.assertNotNull("Coach page object is not available for current platform", coachFlow);

        TestData.TestAccount account = TestData.existingProgressAccount();
        coachFlow.ensureExistingProgressUserIsLoggedIn(account.getEmail(), account.getOtp());
        coachFlow.openProfile();
        restoreAccountUserData();
        coachFlow.logOut();
        coachFlow.waitForStartScreen();
    }

    @Test
    @Features(value = {@Feature(value = "Profile"), @Feature(value = "Account Settings")})
    @DisplayName("COA-7205 Profile Account Settings opens and returns")
    @Description("Starts from the existing-progress account, opens Account Settings from Profile, verifies the email form, and returns to Profile.")
    @Step("Start test test05ProfileAccountSettingsOpensAndReturns")
    @Severity(value = SeverityLevel.CRITICAL)
    public void test05ProfileAccountSettingsOpensAndReturns() {
        requireMobilePlatform();

        CoachFlowPageObject coachFlow = CoachFlowPageObjectFactory.get(driver);
        Assert.assertNotNull("Coach page object is not available for current platform", coachFlow);

        TestData.TestAccount account = TestData.existingProgressAccount();
        coachFlow.ensureExistingProgressUserIsLoggedIn(account.getEmail(), account.getOtp());
        coachFlow.openProfile();
        coachFlow.openAccountSettingsFromProfile();
        coachFlow.returnToProfileFromSubscreen();
    }

    @Test
    @Features(value = {@Feature(value = "Profile"), @Feature(value = "Support")})
    @DisplayName("COA-7205 Profile Support opens and returns")
    @Description("Starts from the existing-progress account, opens Support from Profile, verifies Support content, and returns to Profile.")
    @Step("Start test test06ProfileSupportOpensAndReturns")
    @Severity(value = SeverityLevel.CRITICAL)
    public void test06ProfileSupportOpensAndReturns() {
        requireMobilePlatform();

        CoachFlowPageObject coachFlow = CoachFlowPageObjectFactory.get(driver);
        Assert.assertNotNull("Coach page object is not available for current platform", coachFlow);

        TestData.TestAccount account = TestData.existingProgressAccount();
        coachFlow.ensureExistingProgressUserIsLoggedIn(account.getEmail(), account.getOtp());
        coachFlow.openProfile();
        coachFlow.openSupportFromProfile();
        coachFlow.returnToProfileFromSubscreen();
    }

    @Test
    @Features(value = {@Feature(value = "Profile"), @Feature(value = "FAQ")})
    @DisplayName("COA-7205 Profile FAQ opens and closes")
    @Description("Starts from the existing-progress account, opens FAQ from Profile, verifies the browser content, and closes it back to Profile.")
    @Step("Start test test07ProfileFaqOpensAndCloses")
    @Severity(value = SeverityLevel.NORMAL)
    public void test07ProfileFaqOpensAndCloses() {
        requireMobilePlatform();

        CoachFlowPageObject coachFlow = CoachFlowPageObjectFactory.get(driver);
        Assert.assertNotNull("Coach page object is not available for current platform", coachFlow);

        TestData.TestAccount account = TestData.existingProgressAccount();
        coachFlow.ensureExistingProgressUserIsLoggedIn(account.getEmail(), account.getOtp());
        coachFlow.openProfile();
        coachFlow.openFaqFromProfile();
        coachFlow.closeProfileBrowser();
    }

    @Test
    @Features(value = {@Feature(value = "Profile"), @Feature(value = "Terms")})
    @DisplayName("COA-7205 Profile Terms and privacy policy opens and closes")
    @Description("Starts from the existing-progress account, opens Terms and privacy policy from Profile, verifies the browser content, and closes it back to Profile.")
    @Step("Start test test08ProfileTermsOpensAndCloses")
    @Severity(value = SeverityLevel.NORMAL)
    public void test08ProfileTermsOpensAndCloses() {
        requireMobilePlatform();

        CoachFlowPageObject coachFlow = CoachFlowPageObjectFactory.get(driver);
        Assert.assertNotNull("Coach page object is not available for current platform", coachFlow);

        TestData.TestAccount account = TestData.existingProgressAccount();
        coachFlow.ensureExistingProgressUserIsLoggedIn(account.getEmail(), account.getOtp());
        coachFlow.openProfile();
        coachFlow.openTermsFromProfile();
        coachFlow.closeProfileBrowser();
    }
}
