package tests;

import lib.ui.android.AndroidOnboardingPageObject;
import org.junit.Assert;
import org.junit.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;

public class AndroidOnboardingTransitionUnitTests {
    private static class Screen extends AndroidOnboardingPageObject {
        final List<String> actions = new ArrayList<>();
        String screen = "transition";
        boolean stuck;
        Screen() { super(null); }
        @Override public boolean isElementVisible(String locator) {
            return screen.equals("slides") && locator.contains("viewPager")
                    || screen.equals("welcome") && locator.endsWith("/btnSignInAnonymous");
        }
        @Override public boolean isElementPresent(String locator) {
            return (screen.equals("today") && locator.endsWith("/nav_graph_daily"))
                    || (screen.equals("intro") && locator.endsWith("/tvHeader"));
        }
        @Override protected WebElement firstDisplayedEnabled(By locator) {
            return screen.equals("intro") && locator.toString().endsWith("/btnGotIt")
                    ? new org.openqa.selenium.remote.RemoteWebElement() : null;
        }
        @Override protected void clickAndWaitForStateChange(WebElement element, long timeout) {
            Assert.assertEquals("intro", screen); actions.add("intro"); screen = "today";
        }
        @Override protected void waitForNextOnboardingActionOrDestination(BooleanSupplier destinationVisible) {
            actions.add("wait");
            if (stuck) throw new TimeoutException("No next onboarding action");
            screen = "intro";
        }
        @Override public WebElement waitForElementVisible(String locator, String message, long timeout) {
            Assert.assertTrue(isElementVisible(locator)); return null;
        }
    }
    @Test public void delayedIntroductionIsHandledInsteadOfReturningBeforeItsButtonAppears() {
        Screen screen = new Screen();
        Assert.assertEquals(0, screen.closePaywallsAndPopups());
        Assert.assertEquals(Arrays.asList("wait", "intro"), screen.actions);
        Assert.assertEquals("today", screen.screen);
    }
    @Test public void readyTodayDoesNotWaitOrTapAnything() {
        Screen screen = new Screen(); screen.screen = "today";
        Assert.assertEquals(0, screen.closePaywallsAndPopups());
        Assert.assertTrue(screen.actions.isEmpty());
    }
    @Test public void optionalOverlayCleanupLeavesAReadyWelcomeUntouched() {
        Screen screen = new Screen(); screen.screen = "welcome";
        Assert.assertEquals(0, screen.closePaywallsAndPopups());
        Assert.assertTrue(screen.actions.isEmpty());
    }
    @Test public void requiredOnboardingDestinationCannotBeSatisfiedByWelcome() {
        Screen screen = new Screen(); screen.screen = "welcome"; screen.stuck = true;
        try { screen.closePaywallsAndPopupsUntil(() -> false); Assert.fail("Required destination was ignored"); }
        catch (TimeoutException expected) { Assert.assertTrue(expected.getMessage().contains("No next")); }
    }
    @Test public void anUnresolvedTransitionFailsRatherThanPretendingItWasHandled() {
        Screen screen = new Screen(); screen.stuck = true;
        try { screen.closePaywallsAndPopups(); Assert.fail("Stuck transition was accepted"); }
        catch (TimeoutException expected) { Assert.assertTrue(expected.getMessage().contains("No next")); }
        Assert.assertEquals(Arrays.asList("wait"), screen.actions);
    }
    @Test public void productSlidesRemainADestinationAndAreNotConsumed() {
        Screen screen = new Screen(); screen.screen = "slides";
        Assert.assertEquals(0, screen.closePaywallsBeforeSlides("Expected header"));
        Assert.assertTrue(screen.actions.isEmpty());
    }

    private static class NewUserScreen extends AndroidOnboardingPageObject {
        boolean mandatoryEmail;
        boolean registered;
        boolean waitedForToday;
        NewUserScreen(boolean mandatoryEmail) { super(null); this.mandatoryEmail = mandatoryEmail; }
        @Override public int closePaywallsAndPopupsUntil(BooleanSupplier destination) { return 1; }
        @Override public boolean isJourneySelectionVisible() { return false; }
        @Override public boolean isRequiredEmailVisible() { return mandatoryEmail; }
        @Override protected void confirmNewUserEmail() { registered = true; mandatoryEmail = false; }
        @Override public void waitForToday() { waitedForToday = true; }
    }

    @Test public void anonymousFixtureRejectsMandatoryEmailBeforeRegistration() {
        NewUserScreen screen = new NewUserScreen(true);
        try {
            screen.finishAnonymousNewUserJourneyToToday(java.util.Collections.emptyList(), true);
            Assert.fail("Anonymous fixture was converted into a linked account");
        } catch (AssertionError expected) {
            Assert.assertTrue(expected.getMessage().contains("Anonymous fixture reached mandatory email"));
        }
        Assert.assertFalse(screen.registered);
        Assert.assertFalse(screen.waitedForToday);
    }

    @Test public void ordinaryNewUserSetupStillConfirmsItsMailbox() {
        NewUserScreen screen = new NewUserScreen(true);
        Assert.assertEquals(1, screen.finishNewUserJourneyToToday(java.util.Collections.emptyList(), true));
        Assert.assertTrue(screen.registered);
        Assert.assertTrue(screen.waitedForToday);
    }

    @Test public void eligibleAnonymousFixtureReachesTodayWithoutRegistration() {
        NewUserScreen screen = new NewUserScreen(false);
        Assert.assertEquals(1, screen.finishAnonymousNewUserJourneyToToday(java.util.Collections.emptyList(), true));
        Assert.assertFalse(screen.registered);
        Assert.assertTrue(screen.waitedForToday);
    }
}
