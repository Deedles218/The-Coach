package tests;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Issue;
import io.qameta.allure.junit4.DisplayName;
import lib.CoreTestCase;
import lib.Platform;
import lib.PreparedMobileProfile;
import lib.RestoringTestAction;
import lib.SimulatorTestIdentity;
import lib.TestData;
import lib.ui.CoachFlowPageObject;
import lib.ui.factories.CoachFlowPageObjectFactory;
import lib.ui.factories.DailyPlanPageObjectFactory;
import lib.ui.factories.ExplorePageObjectFactory;
import lib.ui.ios.IOSCartPageObject;
import lib.ui.ios.iOSCoachFlowPageObject;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

@Epic("The Coach for Him")
@Feature("Store cart")
public class IOSCartTests extends CoreTestCase {
    private CoachFlowPageObject coach;
    private IOSCartPageObject cart;
    private String expectedUid;

    @Override protected boolean isPlatformSupported() {
        return Platform.getInstance().isIOS();
    }

    @Before @Override public void setUp() throws Exception {
        if (isPlatformSupported()) {
            String bundle = Platform.getInstance().getIOSBundleId();
            Assert.assertTrue("Use The Coach for Him", "com.vamapps.The-Coach".equals(bundle)
                    || "com.vamapps.preprod.The-Coach".equals(bundle));
            PreparedMobileProfile.assertPreservationAllowed();
            expectedUid = System.getenv("COACH_EXPECTED_ACCOUNT_UID");
            Assert.assertTrue("Configure a verified QA account UID", expectedUid != null && !expectedUid.trim().isEmpty());
        }
        super.setUp();
        coach = CoachFlowPageObjectFactory.get(driver);
        if (Boolean.getBoolean("coach.cart.prepared")) {
            ((iOSCoachFlowPageObject) coach).dismissPreparedSessionStartupPrompts();
            verifyAccount();
            coach.openToday();
        } else {
            TestData.TestAccount account = TestData.existingProgressAccount();
            coach.ensureExistingProgressUserIsLoggedIn(account.getEmail(), account.getOtp());
        }
        verifyAccount();
        cart = new IOSCartPageObject(driver);
    }

    @Test @Issue("COA-9351")
    @DisplayName("COA-9351 Empty cart has no Shop badge or abandoned-cart banner on Today and Explore")
    public void testCoa9351EmptyCartHasNoIndicatorOrBanner() throws Exception {
        cart.assertEmptyCart();
        restart();
        DailyPlanPageObjectFactory.get(driver).assertDailyLessonsAreDisplayed();
        cart.assertNoCartIndicators("Today");
        // The ordinary Explore flow can dismiss the very banner we need to detect.
        coach.openExplore();
        ExplorePageObjectFactory.get(driver).assertMainProgramsRecommendedSection();
        cart.assertNoCartIndicators("Explore");
    }

    @Test @Issue("COA-9347")
    @DisplayName("COA-9347 Removing the last item clears the Shop indicator and it stays cleared on restart")
    public void testCoa9347RemovalClearsShopIndicator() throws Exception {
        withFixtureItem(product -> {
            verifyAccount();
            cart.removeAddedItem(product);
            coach.openToday();
            cart.assertBadge("Today", false);
            restart();
            cart.assertNoCartIndicators("Today");
        });
    }

    @Test @Issue("COA-9368")
    @DisplayName("COA-9368 The nonempty cart indicator survives a cold restart")
    public void testCoa9368CartIndicatorSurvivesRestart() throws Exception {
        withFixtureItem(product -> {
            restart();
            cart.assertBadge("Today", true);
        });
    }

    private void withFixtureItem(CartAction scenario) throws Exception {
        Assert.assertTrue("Use a dedicated QA cart account", Boolean.getBoolean("coach.cart.dedicatedAccount"));
        String product = System.getProperty("coach.cart.product", "").trim();
        Assert.assertFalse("Select a reviewed Store product", product.isEmpty());
        cart.assertEmptyCart();
        verifyAccount();
        RestoringTestAction.run(() -> {
            cart.addItem(product);
            coach.openToday();
            cart.assertBadge("Today", true);
            scenario.run(product);
        }, () -> {
            if (cart.hasPendingCleanup()) {
                verifyAccount();
                cart.removeAddedItem(product);
                coach.openToday();
                cart.assertBadge("Today", false);
            }
        });
    }

    @Override protected void cleanupSessionForNextTest() {
        if (Boolean.getBoolean("coach.cart.prepared")) {
            if (cart != null && !cart.hasPendingCleanup()) coach.openToday();
        } else {
            super.cleanupSessionForNextTest();
        }
    }

    private void restart() throws Exception {
        closeAndReopenCoachApplication();
        ((iOSCoachFlowPageObject) coach).dismissPreparedSessionStartupPrompts();
        verifyAccount();
        coach.openToday();
    }

    private void verifyAccount() throws Exception {
        Assert.assertTrue("The active account does not match the QA fixture",
                expectedUid.equals(SimulatorTestIdentity.currentUid()));
    }

    @FunctionalInterface private interface CartAction {
        void run(String product) throws Exception;
    }
}
