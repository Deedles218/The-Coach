package lib.ui.ios;

import lib.ui.MainPageObject;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.support.ui.Quotes;
import java.util.ArrayList;
import java.util.List;

/** Observe real onboarding controls without altering feature flags or server-side program state. */
public final class IOSPurchasedOnboardingPageObject extends MainPageObject {
    public IOSPurchasedOnboardingPageObject(RemoteWebDriver driver) { super(driver); }
    public void waitForEntry() {
        new iOSOnboardingPageObject(driver).closePaywallsWithoutConsumingSlides(new String[]{
                "SHOW MY JOURNEY", "SOUNDS GOOD", "Choose your main journey", "Your plan is ready"});
        createWait(45).withMessage("New-user program onboarding did not appear").until(d ->
                isElementVisible("id:SHOW MY JOURNEY") || isElementVisible("id:SOUNDS GOOD"));
    }
    public void openRecommendation() {
        if (isElementVisible("id:SHOW MY JOURNEY"))
            waitForElementAndClick("id:SHOW MY JOURNEY", "Cannot open the onboarding recommendation", 10);
        waitForElementVisible("id:SOUNDS GOOD", "Recommendation did not load", 30);
        waitForElementVisible("id:CHOOSE A DIFFERENT JOURNEY", "Recommendation has no alternative action", 10);
    }
    public boolean isMainProgramVisible(String title) {
        String card = "xpath:" + IOSProgramSelectionPageObject.card(title);
        return isElementVisible(card + "//XCUIElementTypeStaticText[@name=" + Quotes.escape(title) + "]");
    }
    public List<String> visibleLabels() {
        List<String> result = new ArrayList<>();
        for (WebElement e : driver.findElements(By.xpath("//XCUIElementTypeStaticText[@visible='true']"))) {
            String name = e.getAttribute("name");
            if (name != null && !name.trim().isEmpty()) result.add(name);
        }
        return result;
    }
    public void openMainCatalog() {
        new IOSProgramSelectionPageObject(driver).openMainPicker();
        waitForElementVisible("xpath://XCUIElementTypeButton[@name='LEARN MORE' and @visible='true']",
                "Main catalog did not load program cards", 25);
    }
    public List<String> mainCatalogTitles() {
        return new IOSProgramSelectionPageObject(driver).cardTitles();
    }
    public String mainCatalogViewport() {
        StringBuilder viewport = new StringBuilder();
        for (WebElement e : driver.findElements(By.xpath("//XCUIElementTypeStaticText[@visible='true']")))
            viewport.append(e.getAttribute("name")).append(e.getRect()).append("\n");
        return viewport.toString();
    }
    public void scrollMainCatalog() { swipeUpQuick(); }
}
