package tests;

import io.qameta.allure.*;
import io.qameta.allure.junit4.DisplayName;
import lib.CoreTestCase;
import lib.TestData;
import lib.ui.CoachFlowPageObject;
import lib.ui.factories.CoachFlowPageObjectFactory;
import lib.ui.OnboardingPageObject;
import lib.ui.OnboardingSlidesPageObject;
import lib.ui.ios.IOSEmailReleasePageObject;
import lib.ui.ios.iOSOnboardingPageObject;
import lib.ui.factories.OnboardingPageObjectFactory;
import lib.ui.factories.OnboardingSlidesPageObjectFactory;
import org.junit.Assert;
import org.junit.Test;
import org.openqa.selenium.Rectangle;
import org.openqa.selenium.TimeoutException;

import java.util.ArrayList;
import java.util.List;

@Epic("Product onboarding")
@Feature("COA-9145 / COA-9604")
public class OnboardingSlidesTests extends CoreTestCase {
    @org.junit.Rule public final IOSNewUserEmail email = new IOSNewUserEmail();

    @Test
    @Issues({@Issue("COA-9428"), @Issue("COA-9427"), @Issue("COA-9429"),
            @Issue("COA-9430"), @Issue("COA-9432"), @Issue("COA-9604")})
    @DisplayName("Product slides: configured content, swipe navigation, media, CTA and one-time completion")
    @Description("Uses the active goal-filtered configuration. Requirements COA-9145 supersede conflicting Skip/cyclic expectations in TMS, as confirmed by the owner. A prepared run requires the first uncompleted slide; a normal run starts from a fresh install.")
    public void testNewUserSlidesNavigationMediaAndCompletion() throws Exception {
        requireMobilePlatform();
        try (OnboardingSlidesPageObject slides = OnboardingSlidesPageObjectFactory.get(driver)) {
            OnboardingPageObject onboarding = OnboardingPageObjectFactory.get(driver);
            if (!Boolean.getBoolean("onboarding.slides.prepared")) {
                if (lib.TestFlightHandoff.enabled()) {
                    lib.TestFlightHandoff.perform(driver, "prepare-clean-rc");
                    CoachFlowPageObjectFactory.get(driver).activateAppIfPossible();
                }
                onboarding.completeNewUserJourneyToPaywall(slides.goal());
                saveNewOnboardingAccountUserData();
            } else {
                saveAccountUserData(System.getenv("COACH_SNAPSHOT_EMAIL"), System.getenv("COACH_EXPECTED_ACCOUNT_UID"));
            }
            slides.startMediaRecording();
            onboarding.closePaywallsBeforeSlides(slides.header(1));
            Rectangle firstButton = slides.assertSlide(1);
            List<Throwable> mediaFailures = new ArrayList<>();
            for (int page = 1; page <= slides.count(); page++) {
                Assert.assertEquals("CTA position changed on slide " + page, firstButton, slides.assertSlide(page));
                try {
                    slides.assertMedia(page);
                } catch (AssertionError | TimeoutException failure) {
                    mediaFailures.add(failure);
                    slides.captureMediaFailure(page);
                    Allure.addAttachment("Media failure on slide " + page, failure.toString());
                }
                if (page < slides.count()) slides.swipe("left", page + 1);
            }
            slides.finishMediaRecording();
            for (int page = slides.count() - 1; page >= 1; page--) slides.swipe("right", page);
            // Exercise the CTA separately from swipes; only the final CTA may close the carousel.
            for (int page = 1; page <= slides.count(); page++) {
                slides.assertSlide(page);
                slides.tapButton(page);
                if (page < slides.count()) slides.assertSlide(page + 1);
            }
            if (IOSNewUserEmail.supported()) {
                email.continueToToday(new IOSEmailReleasePageObject(driver, "en", (iOSOnboardingPageObject) onboarding));
            }
            onboarding.waitForToday();
            slides.assertAbsent();
            closeAndReopenCoachApplication();
            onboarding.closePaywallsWithoutConsumingSlides(slides.headers());
            slides.assertAbsent();
            onboarding.waitForToday();
            slides.assertAbsent();
            if (!mediaFailures.isEmpty()) {
                AssertionError failure = new AssertionError(mediaFailures.size() + " media checks failed; "
                        + "navigation and completion continued. First failure: " + mediaFailures.get(0).getMessage());
                for (Throwable mediaFailure : mediaFailures) failure.addSuppressed(mediaFailure);
                throw failure;
            }
        }
    }

    @Test
    @Issue("COA-9431")
    @DisplayName("Existing user with Daily Plan history sees Today without product onboarding")
    public void testExistingProgressUserDoesNotSeeSlides() throws Exception {
        requireMobilePlatform();
        OnboardingSlidesPageObject slides = OnboardingSlidesPageObjectFactory.get(driver);
        TestData.TestAccount account = TestData.existingProgressAccount();
        OnboardingPageObjectFactory.get(driver).closePaywallsWithoutConsumingSlides(slides.headers());
        CoachFlowPageObject coach = CoachFlowPageObjectFactory.get(driver);
        coach.ensureExistingProgressUserIsLoggedIn(account.getEmail(), account.getOtp());
        coach.openToday();
        OnboardingPageObjectFactory.get(driver).waitForToday();
        slides.assertAbsent();
    }

    @Override
    protected void cleanupSessionForNextTest() {
        lib.TestFlightHandoff.ensureRCIfEnabled(driver);
        // Preserve the newly completed anonymous identity so restart persistence can be inspected.
        // The existing-user method performs its normal project cleanup.
        if (driver != null && !Boolean.getBoolean("onboarding.slides.preserveSession")) {
            super.cleanupSessionForNextTest();
        }
    }
}
