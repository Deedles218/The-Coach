package lib.ui.ios;

import lib.ui.*;

import lib.ui.factories.DailyPlanPageObjectFactory;
import lib.ui.factories.CoachFlowPageObjectFactory;
import org.junit.Assert;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.support.ui.Quotes;
import java.util.*;
import java.time.Duration;

/** Final-day UI completion reuses the established lesson reader and native Kegel player. */
public final class ProgramCompletionPageObject extends MainPageObject {
    private static final String READER_FEEDBACK = "xpath://XCUIElementTypeStaticText["
            + "@name='How would you rate the lesson?' or @name='How would you rate this exercise?']";
    private final DailyPlanPageObject daily;
    public ProgramCompletionPageObject(RemoteWebDriver driver) {
        super(driver);
        daily = DailyPlanPageObjectFactory.get(driver);
    }
    public void complete(Map<String,Object> activity) {
        String title = (String) activity.get("headline");
        List<?> links = (List<?>) activity.get("link_types");
        if (links.contains("coach_video")) {
            VideoLessonPlayerPageObject video = new VideoLessonPlayerPageObject(driver);
            video.openVideoFromToday(title);
            video.waitUntilReady();
            final int duration = video.durationSeconds();
            video.selectSpeed("x2");
            createWait(duration / 2 + 120).pollingEvery(Duration.ofSeconds(2))
                    .withMessage("Final-day video did not naturally reach its end")
                    .until(d -> isElementVisible(READER_FEEDBACK)
                            || isElementVisible("id:Today") || isElementVisible("id:LessonVideoView")
                            || video.positionSeconds() >= duration - 1);
            video.assertAtEndOrCompletion(duration, title);
            if (isElementVisible("xpath://XCUIElementTypeNavigationBar[@name='The_Coach.SimplePlayerView']")) video.closePlayer();
            if (isElementVisible("id:FINISH")) waitForElementAndClick("id:FINISH", "Cannot finish the watched lesson", 10);
            dismissOptionalPrompts();
            daily.openTodayTab();
            return;
        }
        if ("theory".equals(activity.get("actionable")) || links.contains("coach_lesson")) {
            try {
                new ProgramSwitchFeaturePageObject(driver).completeDailyPlanItem(title, this::dismissOptionalPrompts);
            } catch (TimeoutException blockedReturn) {
                if (isElementVisible("id:FINISH")) {
                    waitForElementAndClick("id:FINISH", "Cannot finish the loaded final lesson page", 10);
                    createWait(20).until(d -> isElementVisible(READER_FEEDBACK)
                            || isElementVisible("id:Enjoying the Coach app?") || isElementVisible("id:Today"));
                } else if (!isElementVisible(READER_FEEDBACK)
                        && !isElementVisible("id:Today's lessons are complete!")) throw blockedReturn;
                dismissOptionalPrompts();
                daily.openTodayTab();
            }
            return;
        }
        String card = "xpath://XCUIElementTypeOther[@name='DailyPlanItem']//XCUIElementTypeStaticText[@name="
                + Quotes.escape(title) + "]";
        swipeUpToFindFirstVisibleElement(new String[]{card}, "Final-day activity is absent: " + title, 10);
        waitForElementAndClick(card, "Cannot open final-day practice", 10);
        waitForElementVisible("id:START WORKOUT", "Unsupported practice flow; inspect its source and UI", 20);
        String mark = "xpath://*[(self::XCUIElementTypeButton or self::XCUIElementTypeStaticText) and "
                + "(translate(normalize-space(@name),'ABCDEFGHIJKLMNOPQRSTUVWXYZ','abcdefghijklmnopqrstuvwxyz')='mark as complete'"
                + " or translate(normalize-space(@label),'ABCDEFGHIJKLMNOPQRSTUVWXYZ','abcdefghijklmnopqrstuvwxyz')='mark as complete')]";
        swipeUpToFindFirstVisibleElement(new String[]{mark}, "Mark as complete is absent from the chosen workout", 10);
        waitForElementAndClick(mark, "Cannot mark the selected Kegel workout complete through UI", 10);
        String confirmation = "xpath://XCUIElementTypeStaticText[@name='TitleBlock.Title' and "
                + "@label='Mark this training as complete in your Daily Plan']";
        waitForElementVisible(confirmation, "Kegel completion confirmation is absent", 10);
        waitForElementAndClick("id:YES", "Cannot confirm marking this Kegel workout complete", 10);
        waitForElementNotVisible(confirmation, "Kegel completion confirmation stayed open", 10);
        waitForElementVisible("id:Please select the reason:", "Kegel completion reason is absent", 10);
        waitForElementAndClick("id:I want to see future training", "Cannot select the QA completion reason", 10);
        waitForElementAndClick("id:CONTINUE", "Cannot submit the Kegel completion reason", 10);
        waitForElementNotVisible("id:Please select the reason:", "Kegel completion reason stayed open", 10);
        createWait(20).until(d -> isElementVisible("id:Today") || isElementVisible(READER_FEEDBACK)
                || daily.isKegelCompletionIntensityFeedbackDisplayed());
        if (daily.isKegelCompletionIntensityFeedbackDisplayed()) daily.closePracticeCompletionFeedbackIfPresent();
        dismissOptionalPrompts();
        daily.openTodayTab();
    }

    public void dismissOptionalPrompts() {
        CoachFlowPageObjectFactory.get(driver).closeNotificationPromptIfPresent();
        if (isElementVisible("id:Today's lessons are complete!")) {
            waitForElementAndClick("id:GOT IT", "Cannot close the lessons-complete prompt", 10);
            waitForElementNotVisible("id:Today's lessons are complete!", "Lessons-complete prompt stayed open", 10);
        }
        if (isElementVisible(READER_FEEDBACK)) {
            waitForElementAndClick("xpath:(//XCUIElementTypeButton[@name='RatingStarClear' and @visible='true'])[5]",
                    "Cannot select the QA lesson rating", 10);
            waitForElementAndClick("id:SEND", "Cannot submit final lesson feedback", 10);
            waitForElementNotVisible(READER_FEEDBACK, "Reader feedback stayed open", 10);
        }
        if (isElementVisible("xpath://XCUIElementTypeButton[@name='PDFGuideUpsellCloseImage' or @name='PDFGuideUpsellCloseImageFemale']")) {
            CoachFlowPageObjectFactory.get(driver).closePdfGuideUpsell();
        }
        if (isElementVisible("id:Enjoying the Coach app?")) {
            waitForElementAndClick("id:NO, THANKS", "Cannot dismiss the app review request", 10);
            waitForElementNotVisible("id:Enjoying the Coach app?", "App review request stayed open", 10);
        }
    }

    public void restartProgramForPreparation(String title) {
        dismissOptionalPrompts();
        IOSProgramCatalogPageObject catalog = new IOSProgramCatalogPageObject(driver);
        catalog.openFromSelector();
        catalog.openProgram(title, "id:ic outline settings");
        waitForElementAndClick("id:ic outline settings", "Program Settings are unavailable", 15);
        waitForElementAndClick("id:RESTART PROGRAM", "Program-only Restart is unavailable", 15);
        waitForElementVisible("xpath://XCUIElementTypeStaticText[@name='TitleBlock.Title' and "
                + "@label='Are you sure that you want to delete all your progress within the program?']",
                "Program-only reset confirmation is absent", 10);
        waitForElementAndClick("id:Yes", "Cannot confirm the programme preparation reset", 10);
        waitForElementNotVisible("id:Yes", "Programme reset confirmation stayed open", 15);
    }
}
