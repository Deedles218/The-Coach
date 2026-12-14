package tests;

import lib.ModuleStage;
import lib.ui.ModulesPageObject;
import org.junit.Assert;
import org.junit.Test;
import org.openqa.selenium.Rectangle;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.remote.RemoteWebElement;

/** Offline tests for repeated stage identities and geometry failure modes. */
public class ModuleStageUnitTests {
    @Test public void sameStageInAnotherModuleIsNotTheSamePosition() {
        Assert.assertNotEquals(ModuleStage.parse("Module 1: A", "Stage 1 of 2"),
                ModuleStage.parse("Module 2: B", "Stage 1 of 2"));
    }
    @Test public void moduleTitleContentIsNotAnOracle() {
        Assert.assertEquals(ModuleStage.parse("Module 1: A", "Stage 1 of 2"),
                ModuleStage.parse("Module 1: Different title", "Stage 1 of 2"));
    }
    @Test(expected = AssertionError.class) public void dayLabelCannotPassAsStage() {
        ModuleStage.parse("Module 1: A", "Day 1 of 2");
    }
    @Test(expected = AssertionError.class) public void emptyModuleNameFails() {
        ModuleStage.parse("Module 1: ", "Stage 1 of 2");
    }
    @Test(expected = IllegalArgumentException.class) public void outOfRangeStageFails() {
        new ModuleStage(1, 3, 2);
    }
    @Test public void moduleDaysRemainScopedToOneModule() {
        ModuleStage first = ModuleStage.parseDay("Module 1: A", "Day 1 of 3");
        Assert.assertEquals(first.at(2), ModuleStage.parseDay("Module 1: A", "Day 2 of 3"));
        Assert.assertNotEquals(first, ModuleStage.parseDay("Module 2: B", "Day 1 of 3"));
    }
    @Test(expected = AssertionError.class) public void oldStageCannotPassAsDay() {
        ModuleStage.parseDay("Module 1: A", "Stage 1 of 3");
    }
    @Test(expected = AssertionError.class) public void dayNeedsModuleTitle() {
        ModuleStage.parseDay("", "Day 1 of 3");
    }
    @Test(expected = IllegalArgumentException.class) public void invalidModuleDayFails() {
        ModuleStage.parseDay("Module 1: A", "Day 4 of 3");
    }

    private static final class Header extends ModulesPageObject {
        private final String label;
        private final boolean both;
        private final RemoteWebElement title = new RemoteWebElement();
        Header(boolean days, String label, boolean both) {
            super(new RemoteWebDriver() {}, "block", "module", "stage", "day", days);
            this.label = label;
            this.both = both;
        }
        @Override public WebElement waitForElementVisible(String locator, String error, long timeout) {
            if ("module".equals(locator)) return title;
            Assert.assertEquals(label.startsWith("Day ") ? "day" : "stage", locator);
            return new RemoteWebElement();
        }
        @Override public String getElementAccessibleName(WebElement element) {
            return element == title ? "Module 1: A" : label;
        }
        @Override public boolean isElementVisible(String locator) {
            Assert.assertEquals(label.startsWith("Day ") ? "stage" : "day", locator);
            return both;
        }
    }

    @Test public void currentHimAndLegacyHeadersUseTheirOwnLabels() {
        Assert.assertEquals(new ModuleStage(1, 1, 3), new Header(true, "Day 1 of 3", false).position());
        Assert.assertEquals(new ModuleStage(1, 1, 3), new Header(false, "Stage 1 of 3", false).position());
    }
    @Test(expected = AssertionError.class) public void mixedDayAndStageAreRejected() {
        new Header(true, "Day 1 of 3", true).position();
    }
    @Test public void updateCanRenameAStageButCannotChangeItsPositionOrTotal() {
        ModuleStage previous = new Header(false, "Stage 2 of 7", false).position();
        Assert.assertEquals(previous, new Header(true, "Day 2 of 7", false).position());
        Assert.assertNotEquals(previous, new Header(true, "Day 3 of 7", false).position());
        Assert.assertNotEquals(previous, new Header(true, "Day 2 of 8", false).position());
        Assert.assertNotEquals(previous, ModuleStage.parseDay("Module 2: B", "Day 2 of 7"));
    }
    @Test public void touchingEdgesDoNotOverlap() {
        Assert.assertFalse(ModulesPageObject.overlaps(new Rectangle(0, 0, 20, 10),
                new Rectangle(10, 0, 20, 10)));
    }
    @Test public void positiveAreaIntersectionIsAnOverlap() {
        Assert.assertTrue(ModulesPageObject.overlaps(new Rectangle(0, 0, 20, 10),
                new Rectangle(9, 0, 20, 10)));
    }
    @Test(expected = AssertionError.class) public void partiallyClippedElementFails() {
        ModulesPageObject.assertContained(new Rectangle(0, 0, 100, 100), new Rectangle(95, 5, 10, 10));
    }
    @Test(expected = AssertionError.class) public void emptyElementFails() {
        ModulesPageObject.assertContained(new Rectangle(0, 0, 100, 100), new Rectangle(5, 5, 0, 10));
    }
    @Test public void nonSquareContainerUsesHeightAndWidthCorrectly() {
        ModulesPageObject.assertContained(new Rectangle(0, 0, 200, 100), new Rectangle(90, 190, 10, 10));
    }
}
