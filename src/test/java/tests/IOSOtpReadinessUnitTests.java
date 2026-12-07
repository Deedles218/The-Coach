package tests;

import lib.ui.ios.iOSCoachFlowPageObject;
import org.junit.Assert;
import org.junit.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.Point;
import org.openqa.selenium.Rectangle;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.remote.RemoteWebElement;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Duration;
import java.util.Collections;
import java.util.List;

/** Observed iPhone 7 layout: the number pad covers the auxiliary Resend control. */
public class IOSOtpReadinessUnitTests {
    private static final String EMAIL = "fixture@example.invalid";

    private static class Element extends RemoteWebElement {
        boolean visible = true;
        boolean enabled = true;
        Rectangle bounds = new Rectangle(new Point(73, 473), new Dimension(103, 29));
        @Override public boolean isDisplayed() { return visible; }
        @Override public boolean isEnabled() { return enabled; }
        @Override public String getAttribute(String name) {
            if ("enabled".equals(name)) return String.valueOf(enabled);
            return null;
        }
        @Override public Rectangle getRect() { return bounds; }
    }

    private static class Driver extends RemoteWebDriver {
        final Element resend = new Element();
        final Element keyboard = new Element();
        boolean title = true;
        boolean requestedEmail = true;
        boolean resendPresent = true;
        Driver() {
            keyboard.bounds = new Rectangle(new Point(0, 451), new Dimension(375, 216));
        }
        @Override public List<WebElement> findElements(By by) {
            String locator = by.toString();
            if (locator.contains("ENTER SECURITY CODE") && title) return one(new Element());
            if (locator.contains(EMAIL) && requestedEmail) return one(new Element());
            if (locator.equals("By.id: RESEND CODE") && resendPresent) return one(resend);
            if (locator.equals("By.className: XCUIElementTypeKeyboard")) return one(keyboard);
            return Collections.emptyList();
        }
        @Override public WebElement findElement(By by) {
            List<WebElement> found = findElements(by);
            if (found.isEmpty()) throw new NoSuchElementException("No matching OTP control");
            return found.get(0);
        }
        private List<WebElement> one(WebElement element) { return Collections.singletonList(element); }
    }

    private static class Screen extends iOSCoachFlowPageObject {
        Screen(Driver driver) { super(driver); }
        @Override public WebDriverWait createWait(long timeout) {
            return new WebDriverWait(driver, Duration.ZERO);
        }
    }

    @Test public void visibleResendStillProvesTheOrdinaryForm() {
        Driver driver = new Driver();
        driver.keyboard.visible = false;
        new Screen(driver).assertOtpScreenIsDisplayedForEmail(EMAIL);
    }

    @Test public void observedNumberPadOcclusionDoesNotBlockTypingOtp() {
        Driver driver = new Driver();
        driver.resend.visible = false;
        new Screen(driver).assertOtpScreenIsDisplayedForEmail(EMAIL);
    }

    @Test public void hiddenResendWithoutVisibleKeyboardDoesNotPass() {
        Driver driver = new Driver();
        driver.resend.visible = false;
        driver.keyboard.visible = false;
        rejects(driver);
    }

    @Test public void keyboardElsewhereDoesNotExcuseAnUnrelatedHiddenControl() {
        Driver driver = new Driver();
        driver.resend.visible = false;
        driver.keyboard.bounds = new Rectangle(new Point(0, 520), new Dimension(375, 147));
        rejects(driver);
    }

    @Test public void disabledCoveredResendDoesNotPass() {
        Driver driver = new Driver();
        driver.resend.visible = false;
        driver.resend.enabled = false;
        rejects(driver);
    }

    @Test public void missingResendDoesNotPass() {
        Driver driver = new Driver();
        driver.resendPresent = false;
        rejects(driver);
    }

    @Test public void wrongAccountCannotPassBecauseAKeyboardIsOpen() {
        Driver driver = new Driver();
        driver.resend.visible = false;
        driver.requestedEmail = false;
        rejects(driver);
    }

    @Test public void missingOtpFormCannotPassBecauseAKeyboardIsOpen() {
        Driver driver = new Driver();
        driver.resend.visible = false;
        driver.title = false;
        rejects(driver);
    }

    @Test public void coveredResendStillCannotBeClickedByTheResendScenario() {
        Driver driver = new Driver();
        driver.resend.visible = false;
        Screen screen = new Screen(driver);
        screen.assertOtpScreenIsDisplayedForEmail(EMAIL);
        try {
            screen.resendSecurityCode();
            Assert.fail("A covered control must not satisfy the visible Resend action");
        } catch (TimeoutException expected) {
            Assert.assertTrue(expected.getMessage().contains("Cannot tap Resend code"));
        }
    }

    private void rejects(Driver driver) {
        try {
            new Screen(driver).assertOtpScreenIsDisplayedForEmail(EMAIL);
            Assert.fail("An incomplete or unrelated form must not satisfy OTP readiness");
        } catch (TimeoutException expected) { }
    }
}
