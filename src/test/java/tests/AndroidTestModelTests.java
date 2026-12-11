package tests;

import lib.*;
import lib.ui.android.*;
import lib.ui.OnboardingGoal;
import org.junit.*;
import io.qameta.allure.*;

/** Android equivalents of applicable mail scenarios. Selector parity is in AndroidProgramSelectorTests.
 * Postpone/remove/recovery and Coach for Her tooltip are not Android male features. */
public class AndroidTestModelTests extends AndroidTestCase {
    @Test @Issue("COA-7947") public void testValidEmailEnablesContinue() {
        AndroidCoachFlowPageObject coach=new AndroidCoachFlowPageObject(driver);
        coach.ensureLoggedOutOnStartScreen();coach.openLoginFlow();
        coach.typeLoginEmail(TestData.validEmailWithoutProgress());
        coach.assertLoginContinueButtonIsEnabled();coach.returnFromLoginFlowToStartScreen();
    }
    private AndroidEmailEnforcementPageObject anonymousConnect() {
        Assert.assertTrue("Anonymous CONNECT scenarios require a fresh Android installation",Platform.getInstance().isFreshAndroidInstallConfigured());
        AndroidOnboardingPageObject onboarding=new AndroidOnboardingPageObject(driver);
        onboarding.completeNewUserJourneyToPaywall(OnboardingGoal.BEAT_PREMATURE_EJACULATION);
        onboarding.closePaywallsAndPopupsUntil(() -> onboarding.isJourneySelectionVisible()
                || onboarding.isRequiredEmailVisible() || onboarding.isElementVisible("id:"
                + Platform.getInstance().getAndroidAppPackage() + ":id/nav_graph_daily"));
        saveFreshAndroidAccountUserData();
        if (onboarding.isJourneySelectionVisible()) {
            AndroidProgramSelectionPageObject selection = new AndroidProgramSelectionPageObject(driver);
            String main = selection.showMyJourney();
            selection.acceptRecommendation(main);
            selection.selectOnly(java.util.Collections.emptyList());
            selection.openSummary();
            selection.beginDailyPlan();
        }
        AndroidEmailEnforcementPageObject coach=AndroidEmailEnforcementPageObject.forRelease(driver,"en");
        if (onboarding.isRequiredEmailVisible()) {
            coach.assertStage(EmailEnforcementFixture.Stage.N);
            coach.assertEmptyEmail();
            return coach;
        }
        onboarding.waitForToday();
        coach.openToday();coach.openProfile();
        coach.waitForElementVisible("id:" + Platform.getInstance().getAndroidAppPackage() + ":id/btnConnect",
                "Expected a new anonymous profile",15);
        coach.openLoginFlow();return coach;
    }
    @Test @Issue("COA-7949") public void testAnonymousConnectAuthorizesExistingAccount() throws Exception {
        AndroidEmailEnforcementPageObject coach=anonymousConnect();
        TestData.TestAccount account=TestData.existingProgressAccount();
        coach.typeLoginEmail(account.getEmail());coach.assertLoginContinueButtonIsEnabled();
        long boundary=AndroidModuleEvidence.authenticationBoundary(driver);coach.submit();
        coach.assertExistingAccount(account.getEmail());coach.submit();
        coach.assertSingleOtp(account.getEmail());coach.typeSecurityCode(account.getOtp());
        coach.closeOtpConfirmationIfPresent();coach.assertProfileEmail(account.getEmail());
        coach.assertAuthorizedDashboardIsDisplayed();
        String expectedUid = System.getenv("COACH_EXPECTED_ACCOUNT_UID");
        Assert.assertEquals("CONNECT authorized a different identity",expectedUid,
                AndroidModuleEvidence.currentUidAfterAuthentication(driver,boundary));
        saveAccountUserData(account.getEmail(), expectedUid);
    }
    @Test @Issue("COA-7950") public void testAnonymousConnectRejectsInvalidEmailWithoutNavigation() {
        AndroidEmailEnforcementPageObject coach=anonymousConnect();
        coach.typeLoginEmail(TestData.invalidEmail());coach.assertLoginContinueButtonIsDisabled();
        coach.assertDisabledLoginContinueIsNoOp();
        coach.waitForElementVisible("id:" + Platform.getInstance().getAndroidAppPackage() + ":id/edtEmail",
                "Invalid email left the CONNECT form",10);
    }
}
