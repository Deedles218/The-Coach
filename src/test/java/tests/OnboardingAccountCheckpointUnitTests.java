package tests;

import lib.ui.OnboardingGoal;
import lib.ui.OnboardingPageObject;
import lib.ui.android.AndroidOnboardingPageObject;
import lib.ui.ios.iOSOnboardingPageObject;
import org.junit.Assert;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class OnboardingAccountCheckpointUnitTests {
    private static final OnboardingGoal GOAL = OnboardingGoal.BOOST_OVERALL_HEALTH;

    @Test public void iosSavesBeforeClosingPaywallsAndOpeningToday() {
        List<String> steps = new ArrayList<>();
        OnboardingPageObject onboarding = new iOSOnboardingPageObject(null) {
            @Override public void completeNewUserJourneyToPaywall(OnboardingGoal goal) { steps.add("questionnaire"); }
            @Override public int closePaywallsAndPopups() { steps.add("paywall"); return 1; }
            @Override public void waitForToday() { steps.add("today"); }
        };

        Assert.assertEquals(1, onboarding.completeNewUserJourney(GOAL, () -> steps.add("save")));
        Assert.assertEquals(Arrays.asList("questionnaire", "save", "paywall", "today"), steps);
    }

    @Test public void androidSavesBeforeItsProgramSelectionContinuation() {
        List<String> steps = new ArrayList<>();
        OnboardingPageObject onboarding = androidOnboarding(steps);

        Assert.assertEquals(2, onboarding.completeNewUserJourney(GOAL, () -> steps.add("save")));
        Assert.assertEquals(Arrays.asList("questionnaire", "save", "select programs"), steps);
    }

    @Test public void androidDoesNotContinueAfterASaveFailure() {
        List<String> steps = new ArrayList<>();
        OnboardingPageObject onboarding = androidOnboarding(steps);
        IllegalStateException saveFailure = new IllegalStateException("Snapshot rejected");
        try {
            onboarding.completeNewUserJourney(GOAL, () -> { throw saveFailure; });
            Assert.fail("Snapshot failure was swallowed");
        } catch (IllegalStateException failure) {
            Assert.assertSame(saveFailure, failure);
        }
        Assert.assertEquals(Collections.singletonList("questionnaire"), steps);
    }

    private static OnboardingPageObject androidOnboarding(List<String> steps) {
        return new AndroidOnboardingPageObject(null) {
            @Override public void completeNewUserJourneyToPaywall(OnboardingGoal goal) { steps.add("questionnaire"); }
            @Override public int finishNewUserJourneyToToday() { steps.add("select programs"); return 2; }
        };
    }
}
