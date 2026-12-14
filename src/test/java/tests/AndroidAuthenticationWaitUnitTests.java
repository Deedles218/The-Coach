package tests;

import lib.ui.android.AndroidCoachFlowPageObject;
import org.junit.Assert;
import org.junit.Test;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.remote.RemoteWebDriver;

public class AndroidAuthenticationWaitUnitTests {
    private static class Screen extends AndroidCoachFlowPageObject {
        int polls, closes;
        boolean direct;
        Screen() { super(new RemoteWebDriver() { }); }
        void await() { waitForAuthenticationDestination(); }
        @Override public boolean isElementPresent(String locator) {
            if (locator.endsWith("/nav_graph_daily")) { polls++; return direct || closes > 0; }
            return locator.endsWith("/tvConfirmText") && polls >= 2;
        }
        @Override public WebElement waitForElementAndClick(String locator, String error, long seconds) {
            Assert.assertTrue(locator.endsWith("/btnClose")); closes++; return null;
        }
    }
    @Test public void aConfirmationThatAppearsAfterLoadingIsClosedWithinTheSameWait() {
        Screen screen = new Screen(); screen.await();
        Assert.assertEquals(1, screen.closes);
        Assert.assertTrue(screen.polls >= 3);
    }
    @Test public void directDashboardDoesNotTapAnUnrelatedClose() {
        Screen screen = new Screen(); screen.direct = true; screen.await();
        Assert.assertEquals(0, screen.closes);
    }
    @Test public void workbookAfterOtpWaitsForCloseControlAndLeavesTheOfferForSetup() {
        Screen screen = new Screen() {
            @Override public boolean isElementPresent(String locator) {
                if (locator.endsWith("/nav_graph_daily")) polls++;
                return locator.endsWith("/tvEworkbook") || (locator.endsWith("/btnClose") && polls >= 2);
            }
        };
        screen.await();
        Assert.assertEquals(0, screen.closes);
        Assert.assertEquals(2, screen.polls);
    }
    @Test public void gotItAloneDoesNotFinishOtpAndSetupKeepsTheProgramIntroduction() {
        Screen screen = new Screen() {
            @Override public boolean isElementPresent(String locator) {
                if (locator.endsWith("/nav_graph_daily")) polls++;
                return locator.endsWith("/btnGotIt") || (polls >= 2 && locator.contains("viewPager")
                        && locator.contains("tvHeader") && locator.contains("Introducing your main program:"));
            }
        };
        screen.await();
        Assert.assertEquals(2, screen.polls);
        Assert.assertEquals(0, screen.closes);
    }
    @Test public void iosInitializationCannotReplaceTheNativeAndroidAuthContract() {
        Screen screen = new Screen();
        new lib.ui.ios.iOSCoachFlowPageObject(new RemoteWebDriver() { });
        screen.await();
        Assert.assertEquals(1, screen.closes);
        Assert.assertTrue(screen.polls >= 3);
    }
}
