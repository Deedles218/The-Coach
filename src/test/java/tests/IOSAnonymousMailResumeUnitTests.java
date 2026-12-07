package tests;

import lib.ui.ios.iOSTestAccountPageObject;
import org.junit.Assert;
import org.junit.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.Rectangle;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.remote.RemoteWebElement;

import java.util.Collections;
import java.util.List;

public class IOSAnonymousMailResumeUnitTests {
    private static class SessionDriver extends RemoteWebDriver {
        boolean today;
        boolean profile;
        boolean connect = true;
        int taps;
        int swipes;

        @Override public List<WebElement> findElements(By by) {
            String locator = by.toString();
            boolean present = (profile && locator.contains("UserProfileView"))
                    || (profile && !connect && locator.equals("By.id: PREMIUM SUBSCRIBER"))
                    || (profile && connect && locator.equals("By.id: CONNECT"))
                    || (today && locator.equals("By.id: Today"))
                    || (today && locator.equals("By.id: WomanProfileImage"));
            if (!present) return Collections.emptyList();
            return Collections.singletonList(new RemoteWebElement() {
                @Override public boolean isDisplayed() { return true; }
                @Override public boolean isEnabled() { return true; }
                @Override public String getAttribute(String attribute) {
                    return "hittable".equals(attribute) || "enabled".equals(attribute) ? "true" : "";
                }
                @Override public Rectangle getRect() { return new Rectangle(350, 60, 32, 32); }
            });
        }

        @Override public WebElement findElement(By by) {
            List<WebElement> elements = findElements(by);
            if (elements.isEmpty()) throw new org.openqa.selenium.NoSuchElementException(by.toString());
            return elements.get(0);
        }

        @Override public Object executeScript(String script, Object... args) {
            if ("mobile: tap".equals(script)) { taps++; profile = true; today = false; }
            else if ("mobile: swipe".equals(script)) swipes++;
            else throw new AssertionError("Unexpected operation: " + script);
            return null;
        }
    }

    private void ios(java.util.function.Consumer<SessionDriver> check) {
        String oldPlatform = System.getProperty("platform");
        String oldBundle = System.getProperty("ios.bundleId");
        try {
            System.setProperty("platform", "ios");
            System.setProperty("ios.bundleId", "com.vamapps.The-Coach-for-her");
            check.accept(new SessionDriver());
        } finally {
            if (oldPlatform == null) System.clearProperty("platform"); else System.setProperty("platform", oldPlatform);
            if (oldBundle == null) System.clearProperty("ios.bundleId"); else System.setProperty("ios.bundleId", oldBundle);
        }
    }

    @Test public void restoredTodayOpensTheAnonymousProfileWithoutStartingAnotherQuiz() {
        ios(driver -> {
            driver.today = true;
            Assert.assertTrue(new iOSTestAccountPageObject(driver).resumeAnonymousMailProfile());
            Assert.assertEquals(1, driver.taps);
            Assert.assertEquals(0, driver.swipes);
        });
    }

    @Test public void alreadyOpenAnonymousProfileDoesNotTapAgain() {
        ios(driver -> {
            driver.profile = true;
            Assert.assertTrue(new iOSTestAccountPageObject(driver).resumeAnonymousMailProfile());
            Assert.assertEquals(0, driver.taps);
        });
    }

    @Test public void registeredProfileCannotMasqueradeAsAnonymous() {
        ios(driver -> {
            driver.today = true;
            driver.connect = false;
            Assert.assertFalse(new iOSTestAccountPageObject(driver).resumeAnonymousMailProfile());
            Assert.assertTrue(driver.profile);
        });
    }

    @Test public void unknownOrOnboardingScreenIsNotTouched() {
        ios(driver -> {
            Assert.assertFalse(new iOSTestAccountPageObject(driver).resumeAnonymousMailProfile());
            Assert.assertEquals(0, driver.taps);
            Assert.assertEquals(0, driver.swipes);
        });
    }
}
