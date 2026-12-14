package tests;

import io.appium.java_client.InteractsWithApps;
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
import lib.ModuleStage;
import lib.Platform;
import lib.TestData;
import lib.UpdateEvidence;
import lib.ui.CoachFlowPageObject;
import lib.ui.DailyPlanPageObject;
import lib.ui.ExplorePageObject;
import lib.ui.ios.iOSModulesPageObject;
import lib.ui.factories.CoachFlowPageObjectFactory;
import lib.ui.factories.DailyPlanPageObjectFactory;
import lib.ui.factories.ExplorePageObjectFactory;
import org.junit.Assert;
import org.junit.Test;

@Epic(value = "The Coach Release Smoke")
public class ReleaseSmokeTests extends CoreTestCase {
    @Test
    @Features(value = {@Feature(value = "Navigation"), @Feature(value = "Main tabs")})
    @Issue("COA-9757")
    @DisplayName("Release smoke: Today, Explore and Shop are the only main tabs")
    @Description("Verifies the authorized app exposes the current three-tab navigation and that Today, Explore and Shop open successfully. Feed is not part of the release smoke contract.")
    @Step("Start test testMainThreeTabNavigation")
    @Severity(value = SeverityLevel.CRITICAL)
    public void testMainThreeTabNavigation() {
        requireIOSPlatform();

        CoachFlowPageObject coachFlow = authorizedCoachFlow(TestData.existingProgressAccount());
        coachFlow.assertMainTabsAreDisplayed();
        coachFlow.openToday();
        coachFlow.openExplore();
        coachFlow.openShop();
    }

    @Test
    @Features(value = {@Feature(value = "Explore"), @Feature(value = "Current UI")})
    @Issue("COA-8178")
    @DisplayName("Release smoke: current Explore sections are displayed")
    @Description("Treats the current Explore layout as canonical: Recommended for you, Sexual Health, Courses, Body Practices and Mind Practices.")
    @Step("Start test testCurrentExploreSectionsAreDisplayed")
    @Severity(value = SeverityLevel.CRITICAL)
    public void testCurrentExploreSectionsAreDisplayed() {
        requireIOSPlatform();

        ExplorePageObject explore = ExplorePageObjectFactory.get(driver);
        Assert.assertNotNull("Explore page object is not available for current platform", explore);
        authorizedCoachFlow(TestData.existingProgressAccount());
        explore.openExploreTab();
        explore.assertCurrentSectionsAreDisplayed();
    }

    @Test
    @Features(value = {@Feature(value = "Explore"), @Feature(value = "Recommended"), @Feature(value = "Retired Explore sections")})
    @Issue("COA-8174")
    @DisplayName("Release smoke: current program catalog and retired sections")
    @Description("Verifies the program catalog and absence of Courses and Body/Mind Practices on the full Explore page.")
    @Step("Start test testExploreProgramCatalogAndRetiredSections")
    @Severity(value = SeverityLevel.CRITICAL)
    public void testExploreProgramCatalogAndRetiredSections() {
        requireIOSPlatform();

        CoachFlowPageObject coachFlow = authorizedCoachFlow(TestData.existingProgressAccount());
        ExplorePageObject explore = ExplorePageObjectFactory.get(driver);
        Assert.assertNotNull("Explore page object is not available for current platform", explore);
        explore.openExploreTab();
        explore.assertCurrentSectionsAreDisplayed();
        coachFlow.openToday();
    }

    @Test
    @Features(value = {@Feature(value = "Explore"), @Feature(value = "Recommended"), @Feature(value = "Custom Kegel")})
    @Issue("COA-8174")
    @DisplayName("Release smoke: current Explore Recommended and Custom Kegel")
    @Description("Verifies the current Explore layout, a Recommended card collection, and the Custom Kegel entry point. The current Explore UI is the canonical expected result.")
    @Step("Start test testExploreRecommendedAndCustomKegel")
    @Severity(value = SeverityLevel.CRITICAL)
    public void testExploreRecommendedAndCustomKegel() {
        requireIOSPlatform();

        CoachFlowPageObject coachFlow = authorizedCoachFlow(TestData.existingProgressAccount());
        ExplorePageObject explore = ExplorePageObjectFactory.get(driver);
        Assert.assertNotNull("Explore page object is not available for current platform", explore);
        explore.openExploreTab();
        explore.assertCurrentSectionsAreDisplayed();
        explore.assertMainProgramsRecommendedSection();
        explore.assertBodyPracticesSection();
        explore.openCustomKegelAndVerifyStartScreen();
        explore.closeCustomKegel();
        coachFlow.openToday();
    }

    @Test
    @Features(value = {@Feature(value = "My Workbook"), @Feature(value = "PDF paywall")})
    @Issue("COA-8870")
    @DisplayName("Release smoke: My Workbook shows PDF paywall for a non-entitled user")
    @Description("Uses a dedicated account without PDF entitlement, opens My Workbook, verifies the paywall, and closes it without purchasing.")
    @Step("Start test testMyWorkbookPdfPaywallCanBeClosed")
    @Severity(value = SeverityLevel.CRITICAL)
    public void testMyWorkbookPdfPaywallCanBeClosed() {
        requireIOSPlatform();

        TestData.noPdfEntitlementFixtureId();
        CoachFlowPageObject coachFlow = authorizedCoachFlow(TestData.noPdfEntitlementAccount());
        coachFlow.openProfile();
        coachFlow.openMyWorkbookFromProfile();
        coachFlow.assertPdfGuideUpsellIsDisplayed();
        coachFlow.closePdfGuideUpsell();
    }

    @Test
    @Features(value = {@Feature(value = "Update"), @Feature(value = "Authorization"), @Feature(value = "Progress")})
    @Issue("COA-7915")
    @DisplayName("COA-7915 iOS update preserves account, progress and subscription")
    @Description("Compares UID, active subscription, program, day and progress before and after an in-place update and verifies the installed CFBundleVersion changed to the requested build.")
    @Step("Start test testUpdatePreservesAuthorizationAndProgress")
    @Severity(value = SeverityLevel.BLOCKER)
    public void testUpdatePreservesAuthorizationAndProgress() throws Exception {
        requireIOSPlatform();
        if (lib.TestFlightHandoff.enabled()) {
            updateThroughTestFlight();
            return;
        }

        requireUpdateConfiguration();
        java.util.Map<String,Object> oldBuild = UpdateEvidence.iosBuild(Platform.getInstance().getIOSAppPath());
        java.util.Map<String,Object> newBuild = UpdateEvidence.iosBuild(Platform.getInstance().getIOSUpdateAppPath());
        Assert.assertNotEquals("iOS update needs different CFBundleVersion values", oldBuild.get("CFBundleVersion"), newBuild.get("CFBundleVersion"));
        Assert.assertEquals("The old build is not installed before baseline", oldBuild.get("CFBundleVersion"),
                UpdateEvidence.installedIOSBuild().get("CFBundleVersion"));
        Assert.assertTrue("The current driver must support app installation", driver instanceof InteractsWithApps);

        InteractsWithApps apps = (InteractsWithApps) driver;
        CoachFlowPageObject coachFlow = authorizedCoachFlow(TestData.existingProgressAccount());
        DailyPlanPageObject dailyPlan = DailyPlanPageObjectFactory.get(driver);
        Assert.assertNotNull("Daily Plan page object is not available for current platform", dailyPlan);
        dailyPlan.openTodayTab();
        String program = dailyPlan.getActiveProgramName();
        String day = dailyPlan.getCurrentDayLabel();
        ModuleStage legacyStage = iOSModulesPageObject.legacyStageBeforeUpdate(driver, day);
        String progress = dailyPlan.getProgramProgressValue();
        java.util.Map<String,Object> beforeAccount = UpdateEvidence.account();
        UpdateEvidence.attachBuild("ios before update", (String)oldBuild.get("CFBundleShortVersionString"), (String)oldBuild.get("CFBundleVersion"));
        apps.terminateApp(Platform.getInstance().getIOSBundleId());
        apps.installApp(Platform.getInstance().getIOSUpdateAppPath());
        coachFlow.activateAppIfPossible();
        coachFlow.assertAuthorizedDashboardIsDisplayed();
        coachFlow.openToday();
        coachFlow.assertMainTabsAreDisplayed();
        dailyPlan.openTodayTab();
        dailyPlan.assertDailyPlanDaySwitcherIsDisplayed();
        Assert.assertEquals("Update changed selected program", program, dailyPlan.getActiveProgramName());
        assertUpdatedPosition(dailyPlan, day, legacyStage);
        Assert.assertEquals("Update changed progress", progress, dailyPlan.getProgramProgressValue());
        dailyPlan.assertDailyPracticeIsDisplayed();
        UpdateEvidence.assertAccountPreserved(beforeAccount, UpdateEvidence.account());
        Assert.assertEquals("New CFBundleVersion was not installed", newBuild.get("CFBundleVersion"),
                UpdateEvidence.installedIOSBuild().get("CFBundleVersion"));
        UpdateEvidence.attachBuild("ios after update", (String)newBuild.get("CFBundleShortVersionString"), (String)newBuild.get("CFBundleVersion"));
    }

    private void assertUpdatedPosition(DailyPlanPageObject today, String day, ModuleStage legacyStage) {
        if (legacyStage == null) {
            Assert.assertEquals("Update changed viewed day", day, today.getCurrentDayLabel());
        } else {
            Assert.assertEquals("Update changed the module, day or number of days",
                    legacyStage, new iOSModulesPageObject(driver).position());
        }
    }

    private void updateThroughTestFlight() throws Exception {
        lib.RestoringTestAction.run(() -> {
            lib.TestFlightHandoff.perform(driver, "install-previous");
            TestData.TestAccount account = TestData.existingProgressAccount();
            CoachFlowPageObject coach = authorizedCoachFlow(account);
            lib.ui.ios.iOSCoachFlowPageObject identity = (lib.ui.ios.iOSCoachFlowPageObject) coach;
            lib.ui.ios.iOSSubscriptionPageObject subscription = new lib.ui.ios.iOSSubscriptionPageObject(driver);
            coach.openProfile();
            identity.assertAuthenticatedProfileForEmail(account.getEmail());
            subscription.assertPremiumAccessIsDisplayed();
            String beforeUid = lib.SimulatorTestIdentity.currentUid();
            coach.openToday();
            DailyPlanPageObject today = DailyPlanPageObjectFactory.get(driver);
            String program = today.getActiveProgramName();
            String day = today.getCurrentDayLabel();
            ModuleStage legacyStage = iOSModulesPageObject.legacyStageBeforeUpdate(driver, day);
            String progress = today.getProgramProgressValue();

            lib.TestFlightHandoff.perform(driver, "install-rc");
            coach.activateAppIfPossible();
            coach.closePdfGuideUpsellIfPresent();
            coach.closeNotificationPromptIfPresent();
            coach.closeConnectEmailPromptIfPresent();
            coach.waitForAuthorizedDashboard();
            coach.assertAuthorizedDashboardIsDisplayed();
            coach.openToday();
            coach.assertMainTabsAreDisplayed();
            today.assertDailyPlanDaySwitcherIsDisplayed();
            Assert.assertEquals("TestFlight update changed selected program", program, today.getActiveProgramName());
            assertUpdatedPosition(today, day, legacyStage);
            Assert.assertEquals("TestFlight update changed progress", progress, today.getProgramProgressValue());
            today.assertDailyPracticeIsDisplayed();
            coach.openProfile();
            identity.assertAuthenticatedProfileForEmail(account.getEmail());
            subscription.assertPremiumAccessIsDisplayed();
            Assert.assertTrue("TestFlight update changed the UI-verified account UID",
                    beforeUid.equals(lib.SimulatorTestIdentity.currentUid()));
            io.qameta.allure.Allure.addAttachment("Physical update account and progress verification",
                    "Verified account UID unchanged; Premium Subscriber visible before and after update."
                            + "\nProgram=" + program + "\nDay=" + day + "\nProgress=" + progress);
        }, () -> lib.TestFlightHandoff.perform(driver, "ensure-rc"));
    }

    private CoachFlowPageObject authorizedCoachFlow(TestData.TestAccount account) {
        CoachFlowPageObject coachFlow = CoachFlowPageObjectFactory.get(driver);
        Assert.assertNotNull("Coach page object is not available for current platform", coachFlow);
        coachFlow.ensureExistingProgressUserIsLoggedIn(account.getEmail(), account.getOtp());
        return coachFlow;
    }

    private void requireUpdateConfiguration() {
        Assert.assertTrue(
                "Update smoke requires -Dios.fullReset=false and -Dios.noReset=true",
                Platform.getInstance().isUpdateTestConfigured()
        );
        Assert.assertTrue(
                "Update smoke requires -Dios.app=/path/to/old/The-Coach.app or IOS_APP",
                Platform.getInstance().getIOSAppPath() != null && !Platform.getInstance().getIOSAppPath().trim().isEmpty()
        );
        Assert.assertTrue(
                "Update smoke requires -Dios.update.app=/path/to/new/The-Coach.app or IOS_UPDATE_APP",
                Platform.getInstance().getIOSUpdateAppPath() != null && !Platform.getInstance().getIOSUpdateAppPath().trim().isEmpty()
        );
    }
}
