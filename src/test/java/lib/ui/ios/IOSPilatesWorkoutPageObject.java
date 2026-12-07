package lib.ui.ios;

import io.qameta.allure.Step;
import lib.ui.MainPageObject;
import org.junit.Assert;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.support.ui.Quotes;

/** Observed iOS TrackSport flow; regular Kegel and Android keep their own player contracts. */
public final class IOSPilatesWorkoutPageObject extends MainPageObject {
    private static final String PLAYER = "xpath://XCUIElementTypeNavigationBar[@name='TrackSport.ExerciseView' and @visible='true']";
    private static final String PAUSE = "xpath://XCUIElementTypeButton[@name='ic outline pause' and @visible='true']";
    private static final String PLAY = "xpath://XCUIElementTypeButton[@name='ic outline play' and @visible='true']";
    private static final String CLOSE = "id:CloseSmallGrey";
    private static final String EXIT = "xpath://XCUIElementTypeStaticText[@name='TitleBlock.Title' and @label='End The Workout' and @visible='true']";
    private final String workoutTitle;

    public IOSPilatesWorkoutPageObject(RemoteWebDriver driver, String workoutTitle) {
        super(driver);
        Assert.assertTrue("An observed Pilates overview title is required", workoutTitle != null && !workoutTitle.trim().isEmpty());
        this.workoutTitle = workoutTitle;
    }

    private String title() {
        return "xpath://XCUIElementTypeStaticText[@name=" + Quotes.escape(workoutTitle) + " and @visible='true']";
    }

    @Step("Verify the Pilates workout overview")
    public void assertOverview() {
        waitForElementVisible(title(), "The selected Pilates workout did not open", 15);
        waitForElementVisible(iOSDailyPlanPageObject.kegelStartDurationValueLocator(), "Pilates duration is absent", 10);
        waitForElementVisible("id:Intensity:", "Pilates intensity is absent", 10);
        waitForElementVisible("xpath://XCUIElementTypeStaticText[@label='EXERCISES' and @visible='true']", "Pilates exercises heading is absent", 10);
        waitForElementVisible("id:START WORKOUT", "Pilates Start is absent", 10);
    }

    @Step("Open the first Pilates exercise instruction and return to the same workout")
    public void inspectInstruction(Runnable inspect) {
        String row = "xpath:(//XCUIElementTypeOther[@name='KegelStartExerciseView'])[1]//XCUIElementTypeStaticText[1]";
        swipeUpToFindFirstVisibleElement(new String[]{row}, "Pilates exercise list is absent", 5);
        WebElement first = waitForElementVisible(row, "First Pilates exercise is not visible", 10);
        String exercise = first.getText();
        Assert.assertFalse("Pilates exercise title is empty", exercise.trim().isEmpty());
        first.click();
        waitForElementVisible("id:GreyBackButton", "Pilates instruction did not open", 10);
        waitForElementVisible("xpath://XCUIElementTypeStaticText[@name=" + Quotes.escape(exercise) + " and @visible='true']",
                "Instruction belongs to another Pilates exercise", 10);
        waitForElementVisible("xpath://XCUIElementTypeStaticText[@label='INSTRUCTION:' and @visible='true']",
                "Pilates instruction body is absent", 10);
        inspect.run();
        waitForElementAndClick("id:GreyBackButton", "Cannot return from Pilates instruction", 10);
        assertOverview();
    }

    @Step("Inspect the active and paused Pilates player, then leave without completing the workout")
    public void inspectPlayerAndLeave(Runnable inspect) {
        waitForElementAndClick("id:START WORKOUT", "Cannot start Pilates", 10);
        waitForElementVisible(PLAYER, "The Pilates player did not open", 30);
        waitForElementVisible(PAUSE, "The Pilates player did not start playing", 10);
        inspect.run();
        waitForElementAndClick(PAUSE, "Cannot pause Pilates", 10);
        waitForElementVisible(PLAY, "Pilates did not pause", 10);
        inspect.run();
        leavePlayer(inspect);
    }

    private void leavePlayer(Runnable inspect) {
        waitForElementAndClick(CLOSE, "Cannot close the Pilates player", 10);
        waitForElementVisible(EXIT, "Unfinished Pilates exit confirmation is absent", 10);
        inspect.run();
        waitForElementAndClick("id:LEAVE", "Cannot leave the unfinished Pilates workout", 10);
        waitForElementVisible("id:Today", "Today did not return after leaving Pilates", 15);
        waitForElementNotVisible(PLAYER, "Pilates player remained open", 10);
    }

    /** Strict restoration of only this observed flow, also after an assertion failure. */
    public void closeIfOpen() {
        if (isElementVisible(EXIT)) {
            waitForElementAndClick("id:LEAVE", "Cannot confirm Pilates cleanup", 10);
            waitForElementVisible("id:Today", "Today did not return during Pilates cleanup", 15);
        } else if (isElementVisible(PLAYER)) {
            leavePlayer(() -> { });
        } else if (isElementVisible("id:GreyBackButton")) {
            waitForElementAndClick("id:GreyBackButton", "Cannot close workout instruction during cleanup", 10);
        }
        if (isElementVisible(title())) {
            waitForElementAndClick("id:ProgramCloseButtonIcon", "Cannot close Pilates overview", 10);
            waitForElementVisible("id:Today", "Today did not return after closing Pilates overview", 15);
        }
    }
}
