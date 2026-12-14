package lib.ui.ios;

import io.qameta.allure.Step;
import lib.ui.MainPageObject;
import org.junit.Assert;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.support.ui.Quotes;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

/** iOS exposes the Store as native accessibility elements, sometimes without a WebView parent. */
public final class IOSCartPageObject extends MainPageObject {
    private static final String TAB = "//XCUIElementTypeTabBar//XCUIElementTypeButton[@visible='true'";
    private static final String WEB = "//XCUIElementTypeWebView//XCUIElementTypeOther[starts-with(@name,'The Coach | ')]";
    // The shopping bag has no accessible name on 3671. It shares the header with the Store logo.
    static final String CART = "xpath:" + WEB + "/XCUIElementTypeOther[XCUIElementTypeLink[XCUIElementTypeImage]]"
            + "/XCUIElementTypeOther/XCUIElementTypeButton[@visible='true' and not(string(@name))]";
    private static final String DRAWER = WEB + "//XCUIElementTypeOther[XCUIElementTypeButton[@name='Close']"
            + " and XCUIElementTypeOther[@name='Your cart is empty' or starts-with(@name,'Your cart · ')]]";
    static final String CLOSE = "xpath:" + DRAWER + "/XCUIElementTypeButton[@name='Close' and @visible='true']";
    static final String EMPTY = "xpath:" + DRAWER
            + "//XCUIElementTypeStaticText[@name='Your cart is empty' and @visible='true']";
    static final String ADD = "xpath:" + WEB
            + "//XCUIElementTypeButton[starts-with(@name,'Add to cart $') and @visible='true']";
    private static final String PACK = "xpath:" + WEB + "//XCUIElementTypeButton[@name='1 month pack' and @visible='true']";
    static final String BANNER = "xpath://XCUIElementTypeButton[@visible='true' and "
            + "(@name='AbandonedCartCloseButtonIcon' or @name='Go to checkout →')]"
            + " | //XCUIElementTypeStaticText[@visible='true' and @name='Continue checkout']";

    private boolean added;

    public IOSCartPageObject(RemoteWebDriver driver) {
        super(driver);
    }

    static String badge(String activeTab, boolean present) {
        Assert.assertTrue("Read the badge from Today or Explore", "Today".equals(activeTab) || "Explore".equals(activeTab));
        // A selected Shop tab has value 1, which is not a cart count.
        return "xpath:" + TAB + " and @name=" + Quotes.escape(activeTab) + " and @value='1']"
                + "/ancestor::XCUIElementTypeTabBar[1]//XCUIElementTypeButton[@visible='true' and @name='Shop' and "
                + (present ? "@value='1 item'" : "not(string(@value))") + "]";
    }

    @Step("Check the native Shop indicator on {activeTab}")
    public void assertBadge(String activeTab, boolean present) {
        waitForElementVisible(badge(activeTab, present), "Unexpected Shop badge on " + activeTab, 25);
    }

    @Step("Observe the loaded tab for a delayed abandoned-cart banner or badge")
    public void assertNoCartIndicators(String activeTab) {
        String emptyBadge = badge(activeTab, false);
        assertBadge(activeTab, false);
        long deadline = System.nanoTime() + Duration.ofSeconds(4).toNanos();
        createWait(8).until(ignored -> {
            Assert.assertTrue("Tab changed or Shop badge appeared", isElementVisible(emptyBadge));
            Assert.assertFalse("Abandoned-cart banner on " + activeTab, isElementVisible(BANNER));
            return System.nanoTime() >= deadline;
        });
    }

    @Step("Verify that the Store drawer is empty without modifying its contents")
    public void assertEmptyCart() {
        openDrawer();
        waitForElementVisible(EMPTY, "Expected a dedicated profile with an empty cart", 15);
        closeDrawer();
    }

    @Step("Add one reviewed product without opening checkout")
    public void addItem(String product) {
        String category = "xpath:" + WEB + "//XCUIElementTypeLink[@name='For Him' and @visible='true']";
        if (isElementVisible("xpath:" + WEB + "//XCUIElementTypeButton[@name='Go back' and @visible='true']")) {
            clickUnique("xpath:" + WEB + "/XCUIElementTypeOther/XCUIElementTypeLink[XCUIElementTypeImage"
                    + " and not(string(@name)) and @visible='true']");
        }
        waitForElementVisible(category, "For Him category is missing", 15);
        clickUnique(category);
        String card = "xpath:" + WEB + "[@name='The Coach | For Him']//XCUIElementTypeLink[@visible='true' and @name="
                + Quotes.escape(product) + "]";
        waitForElementVisible(card, "The reviewed product is absent from the For Him catalog", 15);
        clickUnique(card);
        String detail = "xpath:" + WEB + "[@name=" + Quotes.escape("The Coach | " + product)
                + "]//XCUIElementTypeStaticText[@name=" + Quotes.escape(product) + " and @visible='true']";
        waitForElementVisible(detail, "The selected product did not open", 15);
        reveal(PACK, "up");
        clickUnique(PACK);
        waitForElementVisible("xpath:" + WEB + "//XCUIElementTypeStaticText[starts-with(@name,'30-days supply')"
                + " and @visible='true']", "One-month supply was not selected", 10);
        reveal(ADD, "up");
        WebElement add = unique(ADD);
        Assert.assertTrue("Unexpected Store action", add.getAttribute("name").matches("Add to cart [$][0-9]+[.][0-9]{2}"));
        added = true;
        add.click();
        waitForElementVisible(CLOSE, "Adding the item did not open the cart", 15);
        verifySingleItem(product);
        closeDrawer();
    }

    static String removeButton(String product) {
        String title = Quotes.escape(product);
        // In the reviewed drawer the remove button immediately precedes the product image.
        // The quantity controls share a separate container with a visible count.
        return "xpath:" + DRAWER + "[XCUIElementTypeOther[@name='Your cart · 1' and @visible='true']"
                + " and XCUIElementTypeLink[@name=" + title + " and @visible='true']"
                + " and XCUIElementTypeOther[count(XCUIElementTypeButton)=2"
                + " and XCUIElementTypeStaticText[@name='1' and @visible='true']]]"
                + "/XCUIElementTypeImage[@name=" + title + "]/preceding-sibling::*[1]"
                + "[self::XCUIElementTypeOther and count(*)=1]/XCUIElementTypeButton[not(string(@name)) and @visible='true']";
    }

    private void verifySingleItem(String product) {
        waitForElementVisible(removeButton(product), "No unambiguous removal action for this product and quantity", 15);
    }

    public boolean hasPendingCleanup() {
        return added;
    }

    @Step("Remove only the single product added during this test")
    public void removeAddedItem(String product) {
        Assert.assertTrue("This test has not added an item", added);
        openDrawer();
        verifySingleItem(product);
        clickUnique(removeButton(product));
        waitForElementVisible(EMPTY, "Removing the last item did not empty the cart", 15);
        added = false;
        // Store updates the drawer before the native tab. Stay here until the count is cleared.
        waitForElementVisible("xpath:" + TAB + " and @name='Shop' and @value='1']",
                "Store is empty but the native Shop tab still reports items", 15);
        closeDrawer();
    }

    private void openDrawer() {
        // With a badge, even selected Shop reports "1 item" instead of "1".
        if (!isElementVisible("xpath:" + WEB)) clickUnique("xpath:" + TAB + " and @name='Shop']");
        createWait(20).withMessage("No Store cart action or open drawer")
                .until(ignored -> isElementVisible(CLOSE) || isElementVisible(CART)
                        || isElementVisible(PACK) || isElementVisible(ADD));
        // Returning from Today preserves the product page's vertical scroll position.
        if (!isElementVisible(CLOSE) && !isElementVisible(CART)) reveal(CART, "down");
        if (!isElementVisible(CLOSE)) clickUnique(CART);
        waitForElementVisible(CLOSE, "The Store cart drawer did not open", 15);
    }

    private void closeDrawer() {
        clickUnique(CLOSE);
        waitForElementNotVisible(CLOSE, "The Store cart drawer remained open", 10);
    }

    private void reveal(String locator, String direction) {
        Map<String, Object> gesture = new HashMap<>();
        gesture.put("direction", direction);
        gesture.put("velocity", "down".equals(direction) ? 1500 : 1200);
        for (int swipe = 0; swipe < 5 && !isElementVisible(locator); swipe++) {
            driver.executeScript("mobile: swipe", gesture);
        }
        waitForElementVisible(locator, "Store control is not visible", 5);
    }

    private WebElement unique(String locator) {
        List<WebElement> controls = driver.findElements(getLocatorByString(locator));
        Assert.assertEquals("Expected one visible Store control", 1, controls.size());
        WebElement control = controls.get(0);
        Assert.assertTrue("Store control is unavailable", control.isDisplayed() && isElementEnabled(control));
        return control;
    }

    private void clickUnique(String locator) {
        unique(locator).click();
    }
}
