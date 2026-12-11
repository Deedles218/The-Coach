package lib.ui;

import io.appium.java_client.HasSettings;
import io.qameta.allure.Step;
import lib.Platform;
import lib.ui.factories.BookmarksPageObjectFactory;
import lib.ui.factories.CoachFlowPageObjectFactory;
import lib.ui.android.AndroidProgramSelectorPageObject;
import lib.ui.ios.iOSProgramSelectorPageObject;
import org.junit.Assert;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Rectangle;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.remote.RemoteWebElement;
import org.openqa.selenium.support.ui.Quotes;

import java.util.HashMap;
import java.util.Map;
import java.util.Collections;

/** COA-9549 controls observed in the preprod iOS and 1.41.2 Android builds. */
public final class ProgramSwitchFeaturePageObject extends MainPageObject {
    private static final String ANDROID_ID = Platform.getInstance().getAndroidAppPackage() + ":id/";
    private static final String ANDROID_TODAY_STAGE = "id:" + ANDROID_ID + "tvDaysNumber";
    private static final String ANDROID_LESSON_RATING = "id:" + ANDROID_ID + "rvFeedBackDetails";
    private static final String ANDROID_LESSON_REACTION = "id:" + ANDROID_ID + "button_like";
    private static final String ANDROID_LOADING_FEEDBACK_CLOSE = "xpath://*[@resource-id='" + ANDROID_ID + "btnClose'"
            + " and @enabled='true' and ../*[@resource-id='" + ANDROID_ID + "pbLoading']]";

    private enum ReaderTransition { NEXT_PAGE, FINISHED }

    private final DailyPlanPageObject today;
    private final boolean android;

    public ProgramSwitchFeaturePageObject(RemoteWebDriver driver) {
        super(driver);
        android = Platform.getInstance().isAndroid();
        today = android ? new AndroidProgramSelectorPageObject(driver) : new iOSProgramSelectorPageObject(driver);
        if (android && driver instanceof HasSettings) {
            // Android's tooltip is a separate popup window. Include all windows
            // in UiAutomator2's source before looking for its accessible text.
            ((HasSettings) driver).setSetting("enableMultiWindows", true);
        }
    }

    public void openToday() { today.openTodayTab(); }

    public String activeProgram() { return today.getActiveProgramName(); }

    public boolean isFirstTooltipVisible() { return isElementVisible(firstTooltip()); }
    public boolean isSecondTooltipVisible() { return isElementVisible(secondTooltip()); }
    public boolean isConfirmationVisible() { return isElementVisible(confirmation()); }
    public String androidProgress() {
        Assert.assertTrue("Progress checkpoint is Android-only", android);
        return waitForElementVisible("id:" + ANDROID_ID + "tvPercentages", "Daily progress is absent", 10).getText();
    }

    private String firstTooltip() {
        return android
                ? "xpath://*[normalize-space(@text)='Tap to explore other programs']"
                : "xpath://XCUIElementTypeStaticText[@name='Tap to explore more programs' and @visible='true']";
    }

    private String secondTooltip() {
        return android
                ? "xpath://*[normalize-space(@text)='To switch back, tap here']"
                : "xpath://XCUIElementTypeStaticText[@name='To switch back, tap here' and @visible='true']";
    }

    private String confirmation() {
        return android ? "id:" + ANDROID_ID + "tvDialogtitle"
                : "id:Cancel";
    }

    public void assertFirstTooltipAbsent() {
        Assert.assertFalse("COA-9549: first tooltip appeared before a Daily Plan item was completed",
                isElementVisible(firstTooltip()));
    }

    public void waitForFirstTooltip() {
        waitForElementVisible(firstTooltip(),
                "COA-9549: first tooltip is absent. On Android, expose its text/OK in the accessibility tree.", 15);
    }

    @Step("Dismiss the first program switch tooltip")
    public void dismissFirstTooltip() {
        waitForFirstElementAndClick(android
                        ? new String[]{"id:" + ANDROID_ID + "btnOk", "xpath://android.widget.Button[@text='OK']"}
                        : new String[]{"id:OK"},
                "COA-9549: first tooltip OK is not accessible", 10);
        waitForElementNotPresent(firstTooltip(), "First tooltip remained after OK", 10);
    }

    public void waitForSecondTooltip() {
        waitForElementVisible(secondTooltip(),
                "COA-9549: second tooltip is absent. On Android, expose its text/OK in the accessibility tree.", 15);
    }

    @Step("Dismiss the switch-back program tooltip")
    public void dismissSecondTooltip() {
        waitForFirstElementAndClick(android
                        ? new String[]{"id:" + ANDROID_ID + "btnOk", "xpath://android.widget.Button[@text='OK']"}
                        : new String[]{"id:OK"},
                "COA-9549: second tooltip OK is not accessible", 10);
        waitForElementNotPresent(secondTooltip(), "Second tooltip remained after OK", 10);
    }

    public void dismissProgramTooltipsIfPresent() {
        if (isElementVisible(firstTooltip())) dismissFirstTooltip();
        if (isElementVisible(secondTooltip())) dismissSecondTooltip();
    }

    public boolean isProgramTooltipVisible() {
        return isElementVisible(firstTooltip()) || isElementVisible(secondTooltip());
    }

    public void assertTooltipsAbsent() {
        Assert.assertFalse("First tooltip repeated", isElementVisible(firstTooltip()));
        Assert.assertFalse("Second tooltip repeated", isElementVisible(secondTooltip()));
    }

    public void completeDailyPlanItem(String title) {
        completeDailyPlanItem(title, () -> {});
    }

    public void completeDailyPlanItem(String title, Runnable beforeReturningToToday) {
        completeDailyPlanItem(title, beforeReturningToToday, Collections.emptyMap());
    }

    public void completeDailyPlanItemWithAnswers(String title, Map<String, String> preparedAnswers) {
        completeDailyPlanItem(title,
                () -> {
                    if (!android) CoachFlowPageObjectFactory.get(driver).closeNotificationPromptIfPresent();
                }, preparedAnswers);
    }

    public String firstDailyLessonTitle() {
        return waitForElementVisible(dailyItemLocator(null), "First Daily lesson is absent", 10).getText();
    }

    private String dailyItemLocator(String title) {
        return title != null && android
                ? "xpath://*[@resource-id='" + ANDROID_ID + "cvLessonContainer']"
                    + "//*[@resource-id='" + ANDROID_ID + "tvLessonName' and @text=" + Quotes.escape(title) + "]"
                : title != null
                    ? "xpath://XCUIElementTypeOther[@name='DailyPlanItem']"
                        + "//XCUIElementTypeStaticText[@name=" + Quotes.escape(title) + "]"
                    : android
                        ? "xpath:(//*[@resource-id='" + ANDROID_ID + "cvLessonContainer' and .//*[@resource-id='" + ANDROID_ID
                            + "tvTagText' and starts-with(@text,'Lesson 1')]])[1]//*[@resource-id='" + ANDROID_ID + "tvLessonName']"
                        : "xpath:(//XCUIElementTypeOther[@name='DailyPlanItem' and .//XCUIElementTypeStaticText[@name='Lesson 1']])[1]"
                            + "//XCUIElementTypeStaticText[not(@name='Lesson 1')][1]";
    }

    private void completeDailyPlanItem(String title, Runnable beforeReturningToToday,
                                       Map<String, String> preparedAnswers) {
        Assert.assertTrue("An explicit Daily Plan item title must not be blank",
                title == null || !title.trim().isEmpty());
        String item = dailyItemLocator(title);
        if (title != null) {
            for (int swipe = 0; swipe < 10 && !isElementVisible(item); swipe++) today.mobileSwipeUp();
        }
        waitForElementAndClick(item, "Configured Daily Plan item is absent: " + title, 15);
        BookmarksPageObject content = BookmarksPageObjectFactory.get(driver);
        String continueButton = android ? "id:" + ANDROID_ID + "bContinueLesson" : "id:CONTINUE";
        String finishButton = android ? continueButton : "id:FINISH";
        for (int page = 0; page < 20; page++) {
            assertContentAccessible(content);
            for (Map.Entry<String, String> answer : preparedAnswers.entrySet()) {
                String question = android ? "xpath://*[@text=" + org.openqa.selenium.support.ui.Quotes.escape(answer.getKey()) + "]"
                        : "id:" + answer.getKey();
                if (isElementVisible(question)) {
                    String choice = android ? "xpath://*[@text=" + org.openqa.selenium.support.ui.Quotes.escape(answer.getValue()) + "]"
                            : "id:" + answer.getValue();
                    waitForElementAndClick(choice, "The prepared Daily Plan answer is absent", 10);
                }
            }
            if (isElementVisible(finishButton)
                    && (!android || "FINISH".equalsIgnoreCase(waitForElementVisible(finishButton,
                    "Finish button is absent", 3).getText()))) {
                waitForElementAndClick(finishButton, "Cannot finish Daily Plan item", 10);
                break;
            }
            WebElement next = waitForElementEnabled(continueButton, "Cannot advance Daily Plan item", 15);
            assertContentAccessible(content);
            String before = readerContentSignature();
            if (android) Assert.assertFalse("Android reader has no content or action before Continue", before.isEmpty());
            next.click();
            ReaderTransition transition = createWait(10)
                    .withMessage("Daily Plan content did not advance; check its answer fixture")
                    .until(ignored -> {
                        assertContentAccessible(content);
                        String current = readerContentSignature();
                        if (android && current.isEmpty()) {
                            return isAndroidLessonFeedbackVisible() || isElementVisible(ANDROID_TODAY_STAGE)
                                    ? ReaderTransition.FINISHED : null;
                        }
                        return before.equals(current) ? null : ReaderTransition.NEXT_PAGE;
                    });
            if (transition == ReaderTransition.FINISHED) break;
            if (page == 19) Assert.fail("Daily Plan item did not reach FINISH within 20 pages");
        }
        if (android) {
            waitForFirstElementPresent(new String[]{ANDROID_LESSON_RATING, ANDROID_LESSON_REACTION,
                            ANDROID_TODAY_STAGE, ANDROID_LOADING_FEEDBACK_CLOSE},
                    "Android did not open Today or optional feedback after Finish", 15);
            if (isAndroidLessonFeedbackVisible()) {
                waitForElementAndClick("id:" + ANDROID_ID + "btnClose", "Cannot close optional lesson feedback", 10);
                waitForElementVisible(ANDROID_TODAY_STAGE, "Today did not return after closing lesson feedback", 10);
            }
        }
        if (!android && isElementVisible("xpath://XCUIElementTypeStaticText[@name='How would you rate the lesson?' and @visible='true']")) {
            waitForElementAndClick("xpath:(//XCUIElementTypeButton[@name='RatingStarClear' and @visible='true'])[5]",
                    "Cannot rate completed lesson", 10);
            waitForElementAndClick("id:SEND", "Cannot submit lesson completion rating", 10);
            waitForElementNotPresent("xpath://XCUIElementTypeStaticText[@name='How would you rate the lesson?' and @visible='true']",
                    "Lesson rating remained after submission", 10);
        }
        beforeReturningToToday.run();
        today.openTodayTab();
    }

    private void assertContentAccessible(BookmarksPageObject content) {
        Assert.assertFalse("Subscription paywall blocks the Daily Plan item; prepare an entitled fixture",
                content.isContentPaywallVisible());
    }

    private boolean isAndroidLessonFeedbackVisible() {
        return isElementVisible(ANDROID_LESSON_RATING) || isElementVisible(ANDROID_LESSON_REACTION)
                || isElementVisible(ANDROID_LOADING_FEEDBACK_CLOSE);
    }

    private String readerContentSignature() {
        if (!android) return driver.getPageSource();
        java.util.List<String> text = getElementAccessibleNames("xpath://*[@resource-id='" + ANDROID_ID
                + "rvLessonDetail']//*[@text!=''] | //*[@resource-id='" + ANDROID_ID + "bContinueLesson']");
        return text.isEmpty() ? "" : text.toString();
    }

    public void openSelector() {
        if (android && AndroidProgramSelectorPageObject.isActivationFlow())
            new lib.ui.android.AndroidMyProgramsPageObject(driver).openProgramSelector();
        else today.openProgramSelector();
    }

    public void returnToDailyAfterTooltip() {
        Assert.assertTrue("This continuation uses Android's system Back", android);
        new AndroidProgramSelectorPageObject(driver).dismissSelectorIfOpen();
    }

    public void ensureSavedDestination(String title) {
        Assert.assertTrue("Supplemental destination preparation requires Android v3", android && AndroidProgramSelectorPageObject.isActivationFlow());
        AndroidProgramSelectorPageObject selector = new AndroidProgramSelectorPageObject(driver);
        if (!selector.getProgramNamesFromSelector().contains(title)) {
            new lib.ui.android.AndroidMyProgramsPageObject(driver).openAllPrograms();
            lib.ui.android.AndroidProgramSelectionPageObject picker = new lib.ui.android.AndroidProgramSelectionPageObject(driver);
            picker.toggle(title);
            picker.addSelectedPrograms(1);
        }
    }

    public void selectProgramForFirstTime(String title) {
        Assert.assertFalse("Program title cannot contain a quote in this fixture", title.contains("'"));
        if (android && AndroidProgramSelectorPageObject.isActivationFlow()) {
            new lib.ui.android.AndroidMyProgramsPageObject(driver).chooseSavedProgram(title);
            return;
        }
        String item = android
                ? "xpath://*[@resource-id='" + ANDROID_ID + "rvActivePrograms']//*[@resource-id='" + ANDROID_ID
                    + "tvTitle' and @text='" + title + "']"
                : "xpath://XCUIElementTypeOther[@name='ProgramSelectionCardView']"
                    + "//XCUIElementTypeStaticText[@name='TitleBlock.Title' and @label='" + title + "']";
        for (int n = 0; n < 15; n++) {
            if (isElementVisible(item)) {
                waitForElementAndClick(item, "Cannot select program " + title, 10);
                return;
            }
            if (android) {
                WebElement list = waitForElementVisible("id:" + ANDROID_ID + "rvActivePrograms",
                        "Program selector list is absent", 10);
                Map<String,Object> args = new HashMap<String,Object>();
                args.put("elementId", ((RemoteWebElement) list).getId());
                args.put("direction", "down");
                args.put("percent", .8);
                if (!Boolean.TRUE.equals(((JavascriptExecutor) driver).executeScript("mobile: scrollGesture", args))) break;
            } else {
                Rectangle list = waitForElementVisible("xpath://XCUIElementTypeCollectionView"
                        + "[.//XCUIElementTypeOther[@name='ProgramSelectionCardView']]",
                        "Program selector collection is absent", 10).getRect();
                Map<String,Object> args = new HashMap<String,Object>();
                args.put("duration", .5);
                args.put("fromX", list.x + list.width / 2);
                args.put("toX", list.x + list.width / 2);
                args.put("fromY", list.y + (int)(list.height * .8));
                args.put("toY", list.y + (int)(list.height * .4));
                ((JavascriptExecutor) driver).executeScript("mobile: dragFromToForDuration", args);
            }
        }
        Assert.fail("Fixture program is absent from selector: " + title);
    }

    public void waitForConfirmation() {
        waitForElementVisible(confirmation(), "First switch confirmation is absent", 10);
        waitForElementVisible(android ? "id:" + ANDROID_ID + "btnYes" : "id:Switch program",
                "First switch confirmation has no confirm action", 10);
    }

    public void cancelConfirmation() {
        waitForElementAndClick(android ? "id:" + ANDROID_ID + "btnNo" : "id:Cancel",
                "Cannot cancel first switch", 10);
        waitForElementNotPresent(confirmation(), "Confirmation remained after Cancel", 10);
    }

    public void confirmSwitch() {
        waitForElementAndClick(android ? "id:" + ANDROID_ID + "btnYes" : "id:Switch program",
                "Cannot confirm first switch", 10);
        waitForElementNotPresent(confirmation(), "Confirmation remained after Switch", 10);
    }

    public void waitForProgram(String title) {
        createWait(20).until(driver -> title.equalsIgnoreCase(activeProgram()));
    }

    public void waitForDecisionOrProgram(String title) {
        createWait(20).until(driver -> isConfirmationVisible() || title.equalsIgnoreCase(activeProgram()));
    }

    public void assertConfirmationAbsent() {
        Assert.assertFalse("Confirmation repeated after first confirmed switch", isElementVisible(confirmation()));
    }
}
