package tests;

import lib.RestoringTestAction;
import lib.ui.ios.iOSTestAccountPageObject;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.remote.RemoteWebElement;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class IOSMarketingProfileEmailUnitTests {
    private static final String EXPECTED = "same@one.example";
    private String oldPlatform;

    @Before public void useIOS() {
        oldPlatform = System.getProperty("platform");
        System.setProperty("platform", "ios");
    }
    @After public void restorePlatform() {
        if (oldPlatform == null) System.clearProperty("platform");
        else System.setProperty("platform", oldPlatform);
    }

    @Test public void pendingMarketingProfileReadsTheFullAddressWithoutRequestingACode() throws Exception {
        Driver driver = new Driver();
        accountPage(driver).assertMarketingProfileEmail(EXPECTED);
        Assert.assertEquals(Arrays.asList("CONFIRM", "CloseRoundBlack"), driver.actions);
        Assert.assertFalse(driver.modal);
    }

    @Test public void legacyFullAddressInProfileNeedsNoNavigation() throws Exception {
        Driver driver = new Driver(); driver.legacy = true;
        accountPage(driver).assertMarketingProfileEmail(EXPECTED);
        Assert.assertTrue(driver.actions.isEmpty());
    }

    @Test public void matchingNicknameCannotHideAWrongEmailDomain() throws Exception {
        Driver driver = new Driver(); driver.actualEmail = "same@two.example";
        failure(() -> accountPage(driver).assertMarketingProfileEmail(EXPECTED));
        Assert.assertEquals(Arrays.asList("CONFIRM", "CloseRoundBlack"), driver.actions);
        Assert.assertFalse(driver.modal);
    }

    @Test public void hiddenEmailDoesNotProveTheLinkedIdentity() throws Exception {
        Driver driver = new Driver(); driver.emailHidden = true;
        failure(() -> accountPage(driver).assertMarketingProfileEmail(EXPECTED));
        Assert.assertFalse(driver.modal);
        Assert.assertEquals(Arrays.asList("CONFIRM", "CloseRoundBlack"), driver.actions);
    }

    @Test public void anUnlinkedProfileCannotPassFromUnrelatedEmailText() throws Exception {
        Driver driver = new Driver(); driver.connect = true; driver.legacy = true;
        failure(() -> accountPage(driver).assertMarketingProfileEmail(EXPECTED));
        Assert.assertTrue(driver.actions.isEmpty());
    }

    @Test public void aConfirmedNicknameWithoutAnObservableFullEmailDoesNotPass() throws Exception {
        Driver driver = new Driver(); driver.pending = false;
        failure(() -> accountPage(driver).assertMarketingProfileEmail(EXPECTED));
        Assert.assertTrue(driver.actions.isEmpty());
    }

    @Test public void closeFailureDoesNotReplaceTheWrongAccountFailure() throws Exception {
        Driver driver = new Driver(); driver.actualEmail = "same@two.example"; driver.closeFails = true;
        AssertionError original = failure(() -> accountPage(driver).assertMarketingProfileEmail(EXPECTED));
        Assert.assertEquals(1, original.getSuppressed().length);
        Assert.assertTrue(original.getSuppressed()[0] instanceof IllegalStateException);
    }

    @Test public void theIOSOnlyAdapterCannotChangeAndroidVerification() throws Exception {
        System.setProperty("platform", "android");
        Driver driver = new Driver(); driver.legacy = true;
        failure(() -> accountPage(driver).assertMarketingProfileEmail(EXPECTED));
        Assert.assertTrue(driver.actions.isEmpty());
    }

    private static AssertionError failure(RestoringTestAction.CheckedAction action) throws Exception {
        AssertionError caught = null;
        try { action.run(); } catch (AssertionError error) { caught = error; }
        Assert.assertNotNull("Invalid marketing profile was accepted", caught);
        return caught;
    }

    private static iOSTestAccountPageObject accountPage(Driver fixture) {
        return new iOSTestAccountPageObject(fixture) {
            @Override public org.openqa.selenium.support.ui.WebDriverWait createWait(long seconds) {
                return FixtureClock.waitFor(fixture, seconds);
            }
        };
    }

    private static final class Driver extends RemoteWebDriver {
        final List<String> actions = new ArrayList<>();
        boolean modal, legacy, connect, emailHidden, closeFails;
        boolean pending = true;
        String actualEmail = EXPECTED;

        private WebElement element(String name, boolean visible, boolean control) {
            return new RemoteWebElement() {
                @Override public boolean isDisplayed() { return visible; }
                @Override public boolean isEnabled() { return true; }
                @Override public String getText() { return name; }
                @Override public String getAttribute(String key) {
                    if ("enabled".equals(key)) return "true";
                    return "name".equals(key) || "label".equals(key) ? name : "";
                }
                @Override public void click() {
                    Assert.assertTrue("Email verification must use a known control", control);
                    actions.add(name);
                    if ("CONFIRM".equals(name)) modal = true;
                    else {
                        Assert.assertEquals("No OTP or email submission is allowed", "CloseRoundBlack", name);
                        if (closeFails) throw new IllegalStateException("Fixture close failure");
                        modal = false;
                    }
                }
            };
        }

        @Override public List<WebElement> findElements(By by) {
            String locator = by.toString();
            if (locator.equals("By.className: XCUIElementTypeStaticText")) {
                List<WebElement> text = new ArrayList<>();
                text.add(element("same", !modal, false));
                if (legacy || modal) text.add(element(actualEmail, !emailHidden, false));
                return text;
            }
            if (locator.contains("UserProfileView")) return Collections.singletonList(element("Profile", !modal, false));
            if (locator.equals("By.id: CONNECT") && connect && !modal) return Collections.singletonList(element("CONNECT", true, true));
            if (locator.equals("By.id: CONFIRM") && pending && !connect && !modal) return Collections.singletonList(element("CONFIRM", true, true));
            if (locator.equals("By.id: CONFIRM YOUR EMAIL") && modal) return Collections.singletonList(element("CONFIRM YOUR EMAIL", true, false));
            if (locator.equals("By.id: CloseRoundBlack") && modal) return Collections.singletonList(element("CloseRoundBlack", true, true));
            return Collections.emptyList();
        }
        @Override public WebElement findElement(By by) {
            List<WebElement> result = findElements(by);
            if (result.isEmpty()) throw new NoSuchElementException("Fixture element absent");
            return result.get(0);
        }
    }
}
