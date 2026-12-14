package tests;

import lib.ui.MainPageObject;
import org.junit.Assert;
import org.junit.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.ElementClickInterceptedException;
import org.openqa.selenium.ElementNotInteractableException;
import org.openqa.selenium.NoSuchSessionException;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebDriverException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.remote.RemoteWebElement;

import java.util.Collections;
import java.util.List;

public class DisabledControlUnitTests {
    private static final String[] BUTTONS = {"id:Continue"};
    private static final String[] FORM = {"id:Login"};
    private static final String[] OTP = {"id:OTP"};

    private static class Screen extends RemoteWebDriver {
        final MainPageObject page = new MainPageObject(this);
        WebDriverException failure;
        int clicks;
        boolean otp;
        boolean enabled;

        @Override public WebElement findElement(By by) {
            return new RemoteWebElement() {
                @Override public boolean isDisplayed() { return true; }
                @Override public String getAttribute(String name) { return String.valueOf(enabled); }
                @Override public boolean isEnabled() { return enabled; }
                @Override public void click() {
                    clicks++;
                    if (failure != null) throw failure;
                }
            };
        }

        @Override public List<WebElement> findElements(By by) {
            return otp && by.equals(By.id("OTP")) ? Collections.singletonList(findElement(by)) : Collections.emptyList();
        }

        void check(int overload) {
            if (overload == 0) page.tapDisabledAndAssertNoTransition(BUTTONS[0], FORM[0], OTP[0], "Continue", 0);
            else if (overload == 1) page.tapDisabledAndAssertNoTransition(BUTTONS, FORM[0], OTP[0], "Continue", 0);
            else page.tapDisabledAndAssertNoTransition(BUTTONS, FORM, OTP, "Continue", 0);
        }
    }

    @Test public void aDriverErrorMustNotProveThatTheControlIgnoredATap() {
        for (WebDriverException error : new WebDriverException[] {
                new NoSuchSessionException("session lost"), new StaleElementReferenceException("screen changed"),
                new ElementClickInterceptedException("overlay"), new WebDriverException("proxy unavailable")}) {
            for (int overload = 0; overload < 3; overload++) {
                Screen screen = new Screen();
                screen.failure = error;
                try {
                    screen.check(overload);
                    Assert.fail("Accepted a failed click as a no-op: " + error.getClass().getSimpleName());
                } catch (WebDriverException actual) {
                    Assert.assertSame(error, actual);
                }
                Assert.assertEquals(1, screen.clicks);
            }
        }
    }

    @Test public void aSuccessfulNoOpOrNativeDisabledRejectionIsCheckedExactlyOnce() {
        for (int overload = 0; overload < 3; overload++) {
            for (boolean rejected : new boolean[]{false, true}) {
                Screen screen = new Screen();
                if (rejected) screen.failure = new ElementNotInteractableException("disabled");
                screen.check(overload);
                Assert.assertEquals(1, screen.clicks);
            }
        }
    }

    @Test public void evenANativeRejectionCannotHideAnOtpTransition() {
        Screen screen = new Screen();
        screen.failure = new ElementNotInteractableException("disabled");
        screen.otp = true;
        try {
            screen.check(2);
            Assert.fail("OTP was ignored");
        } catch (AssertionError failure) {
            Assert.assertTrue(failure.getMessage().contains("unexpected transition"));
        }
    }

    @Test public void anEnabledControlIsNeverTapped() {
        Screen screen = new Screen();
        screen.enabled = true;
        try {
            screen.check(2);
            Assert.fail("Enabled control was accepted");
        } catch (AssertionError failure) {
            Assert.assertTrue(failure.getMessage().contains("must be disabled"));
        }
        Assert.assertEquals(0, screen.clicks);
    }
}
