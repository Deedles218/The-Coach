package lib.ui;

import io.qameta.allure.Step;
import lib.ModuleStage;
import org.junit.Assert;
import org.openqa.selenium.*;
import org.openqa.selenium.remote.RemoteWebDriver;
import java.util.Arrays;
import java.util.List;

/** Shared module behavior; platform subclasses supply observed UI locators. */
public abstract class ModulesPageObject extends DailyPlanPageObject {
    protected final String BLOCK, MODULE, POSITION, UNEXPECTED_LABEL;
    private final boolean dayLabel;

    protected ModulesPageObject(RemoteWebDriver driver, String block, String module, String stage, String oldDay) {
        this(driver, block, module, stage, oldDay, false);
    }

    protected ModulesPageObject(RemoteWebDriver driver, String block, String module,
                                String stage, String day, boolean dayLabel) {
        super(driver);
        BLOCK = block;
        MODULE = module;
        this.dayLabel = dayLabel;
        POSITION = dayLabel ? day : stage;
        UNEXPECTED_LABEL = dayLabel ? stage : day;
    }

    private ModuleStage parsePosition(WebElement title, WebElement label) {
        String name = getElementAccessibleName(title);
        String value = getElementAccessibleName(label);
        return dayLabel ? ModuleStage.parseDay(name, value) : ModuleStage.parse(name, value);
    }

    public ModuleStage position() {
        WebElement title = waitForElementVisible(MODULE, "Module title is absent", 10);
        WebElement stage = waitForElementVisible(POSITION, dayLabel ? "Day is absent" : "Stage is absent", 10);
        Assert.assertFalse("Day and Stage must not appear together", isElementVisible(UNEXPECTED_LABEL));
        return parsePosition(title, stage);
    }

    @Step("Wait for exact module and position")
    public void waitForPosition(ModuleStage expected) {
        createWait(15).ignoring(StaleElementReferenceException.class)
                .ignoring(NoSuchElementException.class)
                .withMessage("Today did not reach " + expected).until(ignored -> {
                    // During a request Today temporarily removes the header.
                    // Poll within this single deadline; position() has its own
                    // nested timeout and could abort the outer wait prematurely.
                    WebElement title = driver.findElement(getLocatorByString(MODULE));
                    WebElement stage = driver.findElement(getLocatorByString(POSITION));
                    return title.isDisplayed() && stage.isDisplayed()
                            && expected.equals(parsePosition(title, stage));
                });
        Assert.assertFalse("Day and Stage must not appear together", isElementVisible(UNEXPECTED_LABEL));
        Assert.assertFalse("Unexpected blocking popup after navigation", isElementVisible(LOCKED_MODULE_POPUP_BUTTON));
    }

    public long next() { return tap(RIGHT_SWITCHER_ARROW); }
    public long previous() { return tap(LEFT_SWITCHER_ARROW); }
    private long tap(String locator) {
        WebElement arrow = waitForElementEnabled(locator, "Navigation arrow unavailable", 10);
        long boundary = System.currentTimeMillis();
        arrow.click();
        return boundary;
    }

    @Step("Blocking popup is visible and current position is retained")
    public void assertBlocked(ModuleStage before) {
        // A visible GOT IT control plus the observed module popup identifies
        // this dialog; no exact content, GIF or Remote Config comparison.
        waitForElementVisible(LOCKED_MODULE_POPUP_TITLE, "Module blocking popup is absent", 10);
        waitForElementEnabled(LOCKED_MODULE_POPUP_BUTTON, "GOT IT is unavailable", 10);
        // The underlying header may be inaccessible while the modal is open.
        closeLockedModulePopup();
        Assert.assertEquals("Blocked transition changed module or position", before, position());
    }

    @Step("Restore the original viewed position without completing activities")
    public void restore(ModuleStage original) {
        if (isElementVisible(LOCKED_MODULE_POPUP_BUTTON)) closeLockedModulePopup();
        ModuleStage current = position();
        Assert.assertEquals("Restoration cannot cross an unexpected module", original.module, current.module);
        Assert.assertEquals("Module boundary changed", original.total, current.total);
        int budget = original.total;
        while (!original.equals(current) && budget-- > 0) {
            int target = current.stage + (current.stage < original.stage ? 1 : -1);
            if (target > current.stage) next(); else previous();
            waitForPosition(current.at(target));
            current = position();
        }
        Assert.assertEquals("Original viewed position was not restored", original, current);
    }

    /** Geometric subset only: accessibility bounds cannot prove glyph clipping,
     * safe-area insets or occlusion by arbitrary views. See coverage document. */
    @Step("Module header elements fit their container and do not overlap")
    public void assertHeaderBounds() {
        Rectangle block = waitForElementVisible(BLOCK, "Module block is absent", 10).getRect();
        Dimension screen = driver.manage().window().getSize();
        assertContained(new Rectangle(0, 0, screen.height, screen.width), block);
        List<String> locators = Arrays.asList(MODULE, POSITION, LEFT_SWITCHER_ARROW, RIGHT_SWITCHER_ARROW);
        Rectangle[] bounds = new Rectangle[locators.size()];
        for (int i = 0; i < bounds.length; i++) {
            bounds[i] = waitForElementVisible(locators.get(i), "Header element missing", 10).getRect();
            assertContained(block, bounds[i]);
        }
        for (int i = 0; i < bounds.length; i++) for (int j = i + 1; j < bounds.length; j++) {
            Assert.assertFalse("Module title, position or arrows overlap", overlaps(bounds[i], bounds[j]));
        }
    }

    public static void assertContained(Rectangle outer, Rectangle inner) {
        Assert.assertTrue("Header element has empty bounds or extends outside its container",
                inner.width > 0 && inner.height > 0 && inner.x >= outer.x && inner.y >= outer.y
                && inner.x + inner.width <= outer.x + outer.width
                && inner.y + inner.height <= outer.y + outer.height);
    }
    public static boolean overlaps(Rectangle a, Rectangle b) {
        return Math.max(a.x, b.x) < Math.min(a.x + a.width, b.x + b.width)
                && Math.max(a.y, b.y) < Math.min(a.y + a.height, b.y + b.height);
    }
}
