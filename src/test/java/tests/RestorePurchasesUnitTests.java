package tests;

import lib.ui.BookmarksPageObject;
import lib.ui.android.AndroidSubscriptionPageObject;
import lib.ui.ios.iOSSubscriptionPageObject;
import org.junit.Assert;
import org.junit.Test;
import org.openqa.selenium.WebElement;
import org.xml.sax.InputSource;

import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import java.io.StringReader;

public class RestorePurchasesUnitTests {
    private static final String TITLE = "Paid lesson";
    private static final String BODY = "Text unique to the paid lesson's first slide.";
    private static final String EXPIRED = "Your subscription has expired.";

    private static class Paywall extends AndroidSubscriptionPageObject {
        boolean loaded;
        Paywall() { super(null); }
        @Override public void assertRestoreButtonIsAvailable() { Assert.assertTrue("Restore absent", loaded); }
        @Override public void assertPaywallIsDisplayed() { Assert.assertTrue("Paywall missing", loaded); }
    }

    private static class Reader extends BookmarksPageObject {
        private final Paywall paywall;
        private final boolean gated;
        private final boolean bodyVisible;
        boolean tapped;
        Reader(Paywall paywall, boolean gated, boolean bodyVisible) {
            super(null);
            this.paywall = paywall;
            this.gated = gated;
            this.bodyVisible = bodyVisible;
        }
        @Override protected void dismissContentPaywallIfPresent() { }
        @Override public void tapDailyLessonCard(String title) {
            Assert.assertEquals(TITLE, title);
            tapped = true;
            paywall.loaded = gated;
        }
        @Override public void assertNoPaywall() { Assert.assertFalse("Paywall covers reader", paywall.loaded); }
        @Override public void assertOpenedContentTitle(String title) {
            Assert.assertTrue(tapped);
            Assert.assertEquals(TITLE, title);
        }
        @Override public void assertOpenedAtSlide(String title, String body) {
            Assert.assertTrue(tapped);
            Assert.assertEquals(TITLE, title);
            Assert.assertEquals(BODY, body);
            Assert.assertTrue("Body missing", bodyVisible);
        }
        @Override public boolean isElementVisible(String locator) {
            Assert.assertEquals(slideText(BODY), locator);
            return tapped && bodyVisible;
        }
    }

    private void verify(RestorePurchasesScenario.History history, boolean gated, boolean bodyVisible) {
        Paywall paywall = new Paywall();
        Reader reader = new Reader(paywall, gated, bodyVisible);
        RestorePurchasesScenario.verifyLessonAccess(history, TITLE, BODY, paywall, reader);
        Assert.assertTrue("Access must be checked through the lesson card", reader.tapped);
    }

    @Test public void activeNeedsTheSelectedLessonBody() {
        verify(RestorePurchasesScenario.History.ACTIVE, false, true);
        mustFail("Body missing", () -> verify(RestorePurchasesScenario.History.ACTIVE, false, false));
        mustFail("Paywall covers reader", () -> verify(RestorePurchasesScenario.History.ACTIVE, true, true));
    }

    @Test public void expiredNeedsBothTheGateAndHiddenBody() {
        verify(RestorePurchasesScenario.History.EXPIRED, true, false);
        mustFail("Restore absent", () -> verify(RestorePurchasesScenario.History.EXPIRED, false, false));
        mustFail("restricted lesson body", () -> verify(RestorePurchasesScenario.History.EXPIRED, true, true));
    }

    private static void mustFail(String reason, Runnable check) {
        try {
            check.run();
        } catch (AssertionError expected) {
            Assert.assertTrue("Unexpected failure: " + expected, expected.getMessage().contains(reason));
            return;
        }
        Assert.fail("Expected failure: " + reason);
    }

    @Test public void staleExpiryMessageCannotSatisfyANewRestore() {
        iOSSubscriptionPageObject paywall = new iOSSubscriptionPageObject(null) {
            @Override public void assertRestoreButtonIsAvailable() { }
            @Override public boolean isElementVisible(String locator) {
                return restoreMessageLocator(EXPIRED).equals(locator);
            }
            @Override protected void tapRestore() { Assert.fail("Tapped Restore with a stale message"); }
        };
        mustFail("already visible before Restore", () -> paywall.restoreExpiredSubscription(EXPIRED));
    }

    @Test public void expiryResultIsReadImmediatelyAfterTheTap() {
        AndroidSubscriptionPageObject paywall = new AndroidSubscriptionPageObject(null) {
            boolean tapped;
            boolean observed;
            @Override public void assertRestoreButtonIsAvailable() { }
            @Override public boolean isElementVisible(String locator) { return false; }
            @Override protected void tapRestore() { tapped = true; }
            @Override public WebElement waitForElementVisible(String locator, String message, long timeout) {
                Assert.assertTrue(tapped);
                Assert.assertEquals(restoreMessageLocator(EXPIRED), locator);
                observed = true;
                return null;
            }
            @Override protected void dismissRestoreMessageIfPresent(String text) {
                Assert.assertTrue(observed);
                Assert.assertEquals(EXPIRED, text);
            }
        };
        paywall.restoreExpiredSubscription(EXPIRED);
    }

    private static int matches(String locator, String xml) throws Exception {
        InputSource source = new InputSource(new StringReader(xml));
        return ((Number) XPathFactory.newInstance().newXPath().evaluate(
                "count(" + locator.substring("xpath:".length()) + ")", source, XPathConstants.NUMBER)).intValue();
    }

    @Test public void androidRequiresTheExactExpiryMessageIncludingTransientToasts() throws Exception {
        String locator = new AndroidSubscriptionPageObject(null) {
            String message() { return restoreMessageLocator(EXPIRED); }
        }.message();
        Assert.assertEquals(0, matches(locator, "<app><android.app.Dialog/><android.widget.TextView text='Today'/>"
                + "<android.widget.Toast text='Restore failed'/></app>"));
        for (String type : new String[]{"android.widget.Toast", "android.widget.TextView"}) {
            Assert.assertEquals(1, matches(locator, "<app><" + type + " text='" + EXPIRED + "'/></app>"));
        }
    }

    @Test public void iosRequiresVisibleExpiryCopyInsideTheResult() throws Exception {
        String locator = new iOSSubscriptionPageObject(null) {
            String message() { return restoreMessageLocator(EXPIRED); }
        }.message();
        Assert.assertEquals(0, matches(locator, "<app><XCUIElementTypeAlert visible='true'>"
                + "<XCUIElementTypeStaticText visible='true' name='Network error'/>"
                + "<XCUIElementTypeStaticText visible='false' name='" + EXPIRED + "'/></XCUIElementTypeAlert></app>"));
        Assert.assertEquals(1, matches(locator, "<app><XCUIElementTypeStaticText visible='true' label='"
                + EXPIRED + "'/></app>"));
    }
}
