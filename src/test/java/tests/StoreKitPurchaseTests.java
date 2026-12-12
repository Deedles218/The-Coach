package tests;

import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Features;
import io.qameta.allure.Issue;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Step;
import io.qameta.allure.junit4.DisplayName;
import lib.CoreTestCase;
import lib.Platform;
import lib.SimulatorTestIdentity;
import lib.ui.CoachFlowPageObject;
import lib.ui.SubscriptionPageObject;
import lib.ui.factories.CoachFlowPageObjectFactory;
import lib.ui.factories.SubscriptionPageObjectFactory;
import org.junit.Assert;
import org.junit.Test;

@Epic(value = "The Coach StoreKit subscriptions")
public class StoreKitPurchaseTests extends CoreTestCase {
    @Test
    @Features(value = {@Feature(value = "Paywall"), @Feature(value = "StoreKit Sandbox")})
    @Issue("COA-755")
    @DisplayName("COA-755 Start free trial activates the selected subscription period")
    @Description("Runs the onboarding-to-paywall flow in an explicitly enabled StoreKit sandbox, confirms the purchase, and verifies premium access from Profile.")
    @Step("Start test testStartFreeTrialInStoreKitSandbox")
    @Severity(value = SeverityLevel.BLOCKER)
    public void testStartFreeTrialInStoreKitSandbox() throws Exception {
        requireIOSPlatform();

        requireStoreKitSandboxAndPurchaseApproval();
        SubscriptionPageObject subscription = openConfiguredPaywall();
        subscription.openSelectedSubscriptionPeriod();
        subscription.startStoreKitPurchase();
        ((lib.ui.ios.iOSSubscriptionPageObject) subscription).assertFreeTrialIsOffered();
        subscription.confirmStoreKitPurchase();
        subscription.assertPurchaseCompleted();

        CoachFlowPageObject coachFlow = CoachFlowPageObjectFactory.get(driver);
        coachFlow.openProfile();
        subscription.assertPremiumAccessIsDisplayed();
    }

    @Test
    @Features(value = {@Feature(value = "Paywall"), @Feature(value = "Restore Purchases")})
    @Issue("COA-872")
    @DisplayName("COA-872 Restore of an active StoreKit subscription opens the paid lesson")
    @Step("Start test testRestorePurchasesInStoreKitSandbox")
    @Severity(value = SeverityLevel.BLOCKER)
    public void testRestorePurchasesInStoreKitSandbox() throws Exception {
        requireIOSPlatform();
        requireStoreKitSandboxAndPurchaseApproval();
        RestorePurchasesScenario.verify(driver, this::openConfiguredPaywall, RestorePurchasesScenario.History.ACTIVE);
    }

    @Test
    @Features({@Feature("Paywall"), @Feature("Restore Purchases")})
    @Issue("COA-872")
    @DisplayName("COA-872 Expired StoreKit subscription shows the expiry message and blocks the paid lesson")
    public void testExpiredRestoreBlocksPaidLesson() throws Exception {
        requireIOSPlatform();
        requireStoreKitSandboxAndPurchaseApproval();
        RestorePurchasesScenario.verify(driver, this::openConfiguredPaywall, RestorePurchasesScenario.History.EXPIRED);
    }

    private SubscriptionPageObject openConfiguredPaywall() throws Exception {
        CoachFlowPageObject coachFlow = CoachFlowPageObjectFactory.get(driver);
        Assert.assertNotNull("Coach page object is not available for current platform", coachFlow);

        coachFlow.ensureLoggedOutOnStartScreen();
        if (Platform.getInstance().getIOSOnboardingStepLocators().length == 0) {
            lib.ui.factories.OnboardingPageObjectFactory.get(driver).completeNewUserJourneyToPaywall(
                    lib.ui.OnboardingGoal.fromConfiguredValue(Platform.getInstance().getOnboardingGoal()));
        } else {
            coachFlow.openStartFlow();
            coachFlow.runConfiguredOnboardingSteps(Platform.getInstance().getIOSOnboardingStepLocators());
        }

        SubscriptionPageObject subscription = SubscriptionPageObjectFactory.get(driver);
        Assert.assertNotNull("Subscription page object is not available for current platform", subscription);
        subscription.assertPaywallIsDisplayed();
        if (accountUserDataEnabled()) saveAccountUserData(null, SimulatorTestIdentity.currentUid());
        return subscription;
    }

    private void requireStoreKitSandboxAndPurchaseApproval() {
        Assert.assertTrue(
                "StoreKit suite requires -Dstorekit.sandbox=true or STOREKIT_SANDBOX=true",
                Platform.getInstance().isStoreKitSandboxEnabled()
        );
        Assert.assertTrue(
                "Purchase/restore actions are disabled by default. Explicitly enable them with -Dstorekit.allowPurchases=true or STOREKIT_ALLOW_PURCHASES=true",
                Platform.getInstance().isStoreKitPurchaseAllowed()
        );
    }
}
