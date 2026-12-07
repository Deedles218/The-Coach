package tests;

import lib.ui.ios.iOSExplorePageObject;
import org.junit.Assert;
import org.junit.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.Rectangle;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.remote.RemoteWebElement;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Absence is an asserted catalog contract, never a successful skipped navigation. */
public class IOSQuickTipsConfigurationUnitTests {
    private static class CatalogDriver extends RemoteWebDriver {
        final List<String> swipes = new ArrayList<>();
        int viewport = 1;
        @Override public List<WebElement> findElements(By by) {
            final int observed = viewport;
            return Collections.singletonList(new RemoteWebElement() {
                @Override public String getText() { return "Catalog viewport " + observed; }
                @Override public Rectangle getRect() { return new Rectangle(16, 200, 30, 200); }
            });
        }
        @Override public Object executeScript(String script, Object... args) {
            Assert.assertEquals("mobile: swipe", script);
            String direction = (String) ((Map<?, ?>) args[0]).get("direction");
            swipes.add(direction);
            viewport = "down".equals(direction) ? Math.max(0, viewport - 1) : Math.min(2, viewport + 1);
            return null;
        }
    }

    private static class NavigationReached extends RuntimeException { }

    private static class Catalog extends iOSExplorePageObject {
        final CatalogDriver catalogDriver;
        boolean sectionsVerified;
        boolean missingConfiguredSection;
        boolean unexpectedQuickTips;
        String clicked;
        Catalog(CatalogDriver driver) { super(driver); catalogDriver = driver; }
        @Override public void assertConfiguredSectionsAreDisplayed() {
            Assert.assertFalse("Configured catalog is incomplete", missingConfiguredSection);
            sectionsVerified = true;
        }
        @Override public boolean isElementVisible(String locator) {
            if (locator.contains("='QUICK TIPS'")) return unexpectedQuickTips && catalogDriver.viewport == 2;
            return true;
        }
        @Override public WebElement waitForElementVisible(String locator, String message, long timeout) {
            Assert.assertTrue(message, isElementVisible(locator));
            return null;
        }
        @Override public void swipeUpToFindFirstVisibleElement(String[] locators, String message, int max) { }
        @Override public WebElement waitForElementAndClick(String locator, String message, long timeout) {
            clicked = locator;
            throw new NavigationReached();
        }
    }

    private void configuration(String bundle, String config, java.util.function.Consumer<Catalog> checks) {
        String originalBundle = System.getProperty("ios.bundleId");
        String originalCatalog = System.getProperty("coach.explore.catalog");
        try {
            System.setProperty("ios.bundleId", bundle);
            if (config == null) System.clearProperty("coach.explore.catalog");
            else System.setProperty("coach.explore.catalog", config);
            checks.accept(new Catalog(new CatalogDriver()));
        } finally {
            if (originalBundle == null) System.clearProperty("ios.bundleId");
            else System.setProperty("ios.bundleId", originalBundle);
            if (originalCatalog == null) System.clearProperty("coach.explore.catalog");
            else System.setProperty("coach.explore.catalog", originalCatalog);
            new iOSExplorePageObject(null);
        }
    }

    @Test public void reviewedForHerCatalogChecksSectionsAndBothScrollEnds() {
        configuration("com.vamapps.The-Coach-for-her", "for-her-v7", page -> {
            page.openQuickTipVideoAndVerifyPlayer();
            Assert.assertTrue(page.sectionsVerified);
            Assert.assertTrue(page.catalogDriver.swipes.contains("up"));
            Assert.assertTrue(page.catalogDriver.swipes.contains("down"));
            Assert.assertNull(page.clicked);
        });
    }

    @Test(expected = AssertionError.class) public void unexpectedQuickTipsSectionFailsReviewedAbsence() {
        configuration("com.vamapps.The-Coach-for-her", "for-her-v7", page -> {
            page.unexpectedQuickTips = true;
            page.openQuickTipVideoAndVerifyPlayer();
        });
    }

    @Test(expected = AssertionError.class) public void missingConfiguredContentCannotPassAbsenceCheck() {
        configuration("com.vamapps.The-Coach-for-her", "for-her-v7", page -> {
            page.missingConfiguredSection = true;
            page.openQuickTipVideoAndVerifyPlayer();
        });
    }

    private void assertExistingNavigation(Catalog page, boolean male) {
        try { page.openQuickTipVideoAndVerifyPlayer(); Assert.fail("Expected navigation"); }
        catch (NavigationReached expected) {
            Assert.assertEquals(male, page.clicked.contains("Finish Too Soon"));
            Assert.assertFalse(page.sectionsVerified);
        }
    }

    @Test public void legacyForHerStillOpensItsQuickTip() {
        configuration("com.vamapps.The-Coach-for-her", null, page -> assertExistingNavigation(page, false));
    }

    @Test public void maleCatalogStillOpensItsConfiguredArticleEvenWithFemaleCatalogProperty() {
        configuration("com.vamapps.The-Coach", "for-her-v7", page -> assertExistingNavigation(page, true));
    }
}
