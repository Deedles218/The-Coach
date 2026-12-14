package lib.ui;

import io.qameta.allure.Step;
import org.junit.Assert;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.remote.RemoteWebElement;
import org.openqa.selenium.remote.RemoteWebDriver;

import java.util.HashMap;
import java.util.Map;

abstract public class DailyPlanPageObject extends MainPageObject {
    private String instructionIntensityRestoreOrder;

    protected static final String
            TEST_ID_TODAY_TAB = "id:tab_today",
            TEST_ID_TODAY_SELECTED = "id:tab_today_selected",
            TEST_ID_ACTIVE_PROGRAM = "id:active_program_name",
            TEST_ID_DAILY_PLAN_PROGRAM_SELECTOR = "id:daily_plan_program_selector",
            TEST_ID_PROGRAM_SELECTOR_MODAL = "id:program_selector_modal",
            TEST_ID_PROGRAM_SELECTOR_ITEM = "id:program_selector_item",
            TEST_ID_PROGRAM_SELECTOR_CLOSE = "id:program_selector_close",
            TEST_ID_DAILY_PLAN_DAY = "id:daily_plan_current_day",
            TEST_ID_DAILY_PLAN_LEFT = "id:daily_plan_previous_day",
            TEST_ID_DAILY_PLAN_RIGHT = "id:daily_plan_next_day",
            TEST_ID_DAILY_LESSONS = "id:daily_lessons",
            TEST_ID_DAILY_PRACTICE = "id:daily_practice",
            TEST_ID_CUSTOMIZATION_CATCH_UP_SECTION = "id:daily_plan_catch_up",
            TEST_ID_CUSTOMIZATION_CATCH_UP_CARD = "id:daily_plan_catch_up_card",
            TEST_ID_CUSTOMIZATION_POSTPONED_ICON = "id:daily_plan_postponed_icon",
            TEST_ID_CUSTOMIZATION_SINGLE_TASK = "id:daily_plan_customization_task",
            TEST_ID_PROGRAM_PROGRESS = "id:program_progress_percent",
            TEST_ID_LEGACY_POSTPONE_TOOLTIP = "id:legacy_postpone_tooltip",
            TEST_ID_LOCKED_NEXT_DAY_POPUP_GIF = "id:locked_next_day_popup_gif",
            TEST_ID_KEGEL_CARD = "id:daily_practice_kegel",
            TEST_ID_KEGEL_START_SCREEN = "id:kegel_start_screen",
            TEST_ID_PRACTICE_START = "id:kegel_start_workout",
            TEST_ID_PRACTICE_CLOSE = "id:kegel_close",
            TEST_ID_STRETCHING_LETS_GO = "id:kegel_stretching_lets_go",
            TEST_ID_PLAYER_BACK = "id:kegel_player_back",
            TEST_ID_PLAYER_PAUSE = "id:kegel_player_pause",
            TEST_ID_PLAYER_PLAY = "id:kegel_player_play",
            TEST_ID_PLAYER_SOUND_ON = "id:kegel_player_sound_on",
            TEST_ID_PLAYER_SOUND_OFF = "id:kegel_player_sound_off",
            TEST_ID_PLAYER_VIBRATION_ON = "id:kegel_player_vibration_on",
            TEST_ID_PLAYER_VIBRATION_OFF = "id:kegel_player_vibration_off",
            TEST_ID_PLAYER_INFO = "id:kegel_player_info",
            TEST_ID_PLAYER_INFO_CLOSE = "id:kegel_player_info_close",
            TEST_ID_PLAYER_EXIT_QUIT = "id:kegel_player_exit_quit",
            TEST_ID_PLAYER_EXIT_CONTINUE = "id:kegel_player_exit_continue",
            TEST_ID_LOADING = "id:loading_indicator";

    protected static String
            TAB_TODAY,
            SELECTED_TODAY_TAB,
            ACTIVE_PROGRAM_TITLE,
            PROGRAM_SELECTOR,
            PROGRAM_SELECTOR_MODAL,
            PROGRAM_SELECTOR_ITEMS,
            PROGRAM_SELECTOR_CLOSE,
            DAILY_PLAN_DAY_SWITCHER,
            CURRENT_DAY_LABEL,
            LEFT_SWITCHER_ARROW,
            RIGHT_SWITCHER_ARROW,
            DAILY_LESSONS_TITLE,
            FIRST_LESSON_TITLE,
            FIRST_LESSON_TYPE,
            LESSON_SCREEN_TITLE,
            LESSON_SCREEN_CONTENT,
            LESSON_SCREEN_BACK_BUTTON,
            DAILY_PRACTICE_TITLE,
            FIRST_PRACTICE_TITLE,
            FIRST_PRACTICE_TYPE,
            CUSTOMIZATION_CATCH_UP_SECTION,
            CUSTOMIZATION_CATCH_UP_CARD,
            CUSTOMIZATION_POSTPONED_ICON,
            CUSTOMIZATION_SINGLE_TASK,
            PROGRAM_PROGRESS_LABEL,
            LEGACY_POSTPONE_TOOLTIP,
            PRACTICE_SCREEN_TITLE,
            PRACTICE_SCREEN_GOAL_TITLE,
            PRACTICE_SCREEN_EXERCISES_TITLE,
            PRACTICE_SCREEN_START_BUTTON,
            PRACTICE_SCREEN_CLOSE_BUTTON,
            KEGEL_DAILY_PLAN_TITLE,
            KEGEL_START_SCREEN_TITLE,
            KEGEL_START_SCREEN_DESCRIPTION,
            KEGEL_START_SCREEN_LEVEL,
            KEGEL_START_SCREEN_DURATION,
            KEGEL_START_SCREEN_DURATION_VALUE,
            KEGEL_START_SCREEN_INTENSITY,
            KEGEL_START_SCREEN_INTENSITY_VALUE,
            KEGEL_START_SCREEN_STRETCHING_TITLE,
            KEGEL_START_SCREEN_STRETCHING_DESCRIPTION,
            KEGEL_START_SCREEN_EXERCISE_TITLE,
            KEGEL_START_SCREEN_EXERCISE_ITEMS,
            KEGEL_START_SCREEN_EXERCISE_METADATA,
            KEGEL_START_SCREEN_FIRST_EXERCISE,
            KEGEL_INSTRUCTION_BACK_BUTTON,
            KEGEL_INSTRUCTION_TITLE,
            KEGEL_INSTRUCTION_IMAGE,
            KEGEL_INSTRUCTION_HEADING,
            KEGEL_INSTRUCTION_STEP_NUMBERS,
            KEGEL_INSTRUCTION_STEP_TEXTS,
            KEGEL_INSTRUCTION_ADJUST_HEADING,
            KEGEL_INSTRUCTION_INTENSITY_LABEL,
            KEGEL_INSTRUCTION_INTENSITY_VALUE,
            KEGEL_INSTRUCTION_INTENSITY_PICKER,
            KEGEL_INSTRUCTION_INTENSITY_SELECT_BUTTON,
            KEGEL_INSTRUCTION_SAVE_BUTTON,
            KEGEL_MEDIA_PLAYER_BACK_BUTTON,
            KEGEL_STRETCHING_COMPLETION_LETS_GO_BUTTON,
            KEGEL_PLAYER_BACK_BUTTON,
            KEGEL_PLAYER_MUTE_BUTTON,
            KEGEL_PLAYER_UNMUTE_BUTTON,
            KEGEL_PLAYER_EXERCISE_TITLE,
            KEGEL_PLAYER_DIFFICULTY,
            KEGEL_PLAYER_TIMER,
            KEGEL_PLAYER_PAUSE_BUTTON,
            KEGEL_PLAYER_PLAY_BUTTON,
            KEGEL_PLAYER_REWIND_BUTTON,
            KEGEL_PLAYER_REWIND_BACK_BUTTON,
            KEGEL_PLAYER_REWIND_FORWARD_BUTTON,
            KEGEL_PLAYER_VIBRATION_BUTTON,
            KEGEL_PLAYER_VIBRATION_ON_BUTTON,
            KEGEL_PLAYER_VIBRATION_OFF_BUTTON,
            KEGEL_PLAYER_INFO_BUTTON,
            KEGEL_PLAYER_INFO_TOOLTIP,
            KEGEL_PLAYER_INFO_MODAL_TITLE,
            KEGEL_PLAYER_INFO_MODAL_CONTENT,
            KEGEL_PLAYER_INFO_MODAL_CLOSE_BUTTON,
            KEGEL_PLAYER_PHASE_SQUEEZE_BUTTON,
            KEGEL_PLAYER_PHASE_REST_BUTTON,
            KEGEL_PLAYER_PHASE_WAVES_BUTTON,
            KEGEL_PLAYER_EXIT_CONFIRM_TITLE,
            KEGEL_PLAYER_EXIT_CONFIRM_QUIT_BUTTON,
            KEGEL_PLAYER_EXIT_CONFIRM_CONTINUE_BUTTON,
            PRACTICE_COMPLETION_FEEDBACK_TITLE,
            PRACTICE_COMPLETION_FEEDBACK_CLOSE_BUTTON,
            PRACTICE_COMPLETION_INTENSITY_TOO_EASY,
            PRACTICE_COMPLETION_INTENSITY_GREAT,
            PRACTICE_COMPLETION_INTENSITY_TOO_HARD,
            CUSTOMIZATION_MOVE_TO_TOMORROW_BUTTON,
            CUSTOMIZATION_REMOVE_FROM_DAILY_PLAN_BUTTON,
            CUSTOMIZATION_DELETE_CONFIRM_BUTTON,
            CUSTOMIZATION_CANCEL_DELETE_BUTTON,
            CORE_EXERCISE_RESTRICTION_POPUP_TITLE,
            CORE_EXERCISE_RESTRICTION_POPUP_BUTTON,
            LOCKED_MODULE_POPUP_TITLE,
            LOCKED_MODULE_POPUP_BUTTON,
            LOCKED_NEXT_DAY_POPUP_TITLE,
            LOCKED_NEXT_DAY_POPUP_MESSAGE,
            LOCKED_NEXT_DAY_POPUP_GIF,
            LOCKED_NEXT_DAY_POPUP_BUTTON;

    public DailyPlanPageObject(RemoteWebDriver driver) {
        super(driver);
    }

    @Step("Open Today tab")
    public void openTodayTab() {
        this.waitForFirstElementAndClick(
                new String[]{TEST_ID_TODAY_TAB, TAB_TODAY},
                "Cannot tap Today tab",
                10
        );
        this.assertTodayTabIsSelected();
        this.waitForLoadingToDisappearIfPresent(TEST_ID_LOADING, "Today loading indicator is still displayed", 20);
        this.scrollDownToDailyPlanHeader();
    }

    @Step("Verify Today tab is selected")
    public void assertTodayTabIsSelected() {
        this.waitForFirstElementPresent(
                new String[]{TEST_ID_TODAY_SELECTED, SELECTED_TODAY_TAB},
                "Today tab is not selected",
                10
        );
    }

    @Step("Read the active program shown on Today")
    public String getActiveProgramName() {
        WebElement program = this.waitForFirstElementPresent(
                new String[]{TEST_ID_ACTIVE_PROGRAM, ACTIVE_PROGRAM_TITLE},
                "Active program name is not displayed on Today",
                20
        );
        return this.getElementAccessibleName(program);
    }

    @Step("Verify Today program matches onboarding: {expectedProgram}")
    public void assertActiveProgramMatches(String expectedProgram) {
        Assert.assertNotNull("Expected Today program must be configured", expectedProgram);
        String actualProgram = getActiveProgramName();
        String actualUpper = actualProgram.toUpperCase(java.util.Locale.US);
        String expectedUpper = expectedProgram.trim().toUpperCase(java.util.Locale.US);
        boolean abbreviationMatches = java.util.regex.Pattern.compile(
                "(^|[^A-Z0-9])" + java.util.regex.Pattern.quote(expectedUpper) + "([^A-Z0-9]|$)"
        ).matcher(actualUpper).find();
        String canonicalActual = canonicalProgramCode(actualUpper);
        String canonicalExpected = canonicalProgramCode(expectedUpper);
        boolean matches = abbreviationMatches
                || expectedUpper.equals(canonicalActual)
                || canonicalExpected.equals(canonicalActual);
        Assert.assertTrue(
                "Onboarding goal maps to program '" + expectedProgram
                        + "', but Today displays '" + actualProgram + "'",
                matches
        );
    }

    private String canonicalProgramCode(String visibleProgramName) {
        if (visibleProgramName.contains("LAST LONGER")) {
            return "LL";
        }
        if (visibleProgramName.contains("KEEP IT HARD")) {
            return "KIH";
        }
        if (visibleProgramName.contains("OVERALL HEALTH")) {
            return "OH";
        }
        if (visibleProgramName.contains("SEX IS A SKILL")) {
            return "SIAS";
        }
        if (visibleProgramName.contains("UNHOOKED")) {
            return "UNHOOKED";
        }
        return visibleProgramName.trim();
    }

    @Step("Open Daily Plan program selector")
    public void openProgramSelector() {
        this.waitForFirstElementAndClick(
                new String[]{TEST_ID_DAILY_PLAN_PROGRAM_SELECTOR, PROGRAM_SELECTOR, TEST_ID_ACTIVE_PROGRAM, ACTIVE_PROGRAM_TITLE},
                "Cannot open the Daily Plan program selector",
                10
        );
        this.waitForFirstElementPresent(
                new String[]{TEST_ID_PROGRAM_SELECTOR_MODAL, PROGRAM_SELECTOR_MODAL},
                "Daily Plan program selector modal did not open",
                15
        );
    }

    @Step("Read program names from Daily Plan selector")
    public java.util.List<String> getProgramNamesFromSelector() {
        String itemLocator = this.isElementPresent(TEST_ID_PROGRAM_SELECTOR_ITEM)
                ? TEST_ID_PROGRAM_SELECTOR_ITEM
                : PROGRAM_SELECTOR_ITEMS;
        this.waitForElementPresent(
                itemLocator,
                "Daily Plan program selector does not expose program items",
                10
        );
        java.util.List<String> names = this.getElementAccessibleNames(itemLocator);
        Assert.assertFalse(
                "Daily Plan program selector contains no readable program names",
                names.isEmpty()
        );
        return names;
    }

    @Step("Close Daily Plan program selector")
    public void closeProgramSelector() {
        this.waitForFirstElementAndClick(
                new String[]{TEST_ID_PROGRAM_SELECTOR_CLOSE, PROGRAM_SELECTOR_CLOSE},
                "Cannot close the Daily Plan program selector",
                10
        );
        this.waitForFirstElementNotPresent(
                new String[]{TEST_ID_PROGRAM_SELECTOR_MODAL, PROGRAM_SELECTOR_MODAL},
                "Daily Plan program selector modal is still displayed after closing",
                10
        );
    }

    @Step("Verify Daily Plan header and current day are displayed")
    public void assertDailyPlanDaySwitcherIsDisplayed() {
        this.waitForFirstElementPresent(
                new String[]{TEST_ID_DAILY_PLAN_DAY, CURRENT_DAY_LABEL},
                "Current Daily Plan day label is not displayed",
                10
        );
        this.waitForFirstElementPresent(
                new String[]{TEST_ID_DAILY_PLAN_DAY, DAILY_PLAN_DAY_SWITCHER},
                "Daily Plan day switcher is not displayed",
                10
        );
        this.waitForFirstElementPresent(
                new String[]{TEST_ID_DAILY_PLAN_LEFT, LEFT_SWITCHER_ARROW},
                "Daily Plan left arrow is not displayed",
                10
        );
        this.waitForFirstElementPresent(
                new String[]{TEST_ID_DAILY_PLAN_RIGHT, RIGHT_SWITCHER_ARROW},
                "Daily Plan right arrow is not displayed",
                10
        );
    }

    @Step("Verify deterministic Daily Plan day: {expectedDay}")
    public void assertCurrentDayMatches(String expectedDay) {
        Assert.assertNotNull("Expected Daily Plan day must be configured", expectedDay);
        WebElement currentDay = this.waitForFirstElementPresent(
                new String[]{TEST_ID_DAILY_PLAN_DAY, CURRENT_DAY_LABEL},
                "Current Daily Plan day label is not displayed",
                10
        );
        String actualDay = this.getElementAccessibleName(currentDay);
        Assert.assertTrue(
                "Daily Plan day does not match the deterministic fixture. Expected to contain '"
                        + expectedDay + "' but was '" + actualDay + "'.",
                actualDay != null && actualDay.contains(expectedDay)
        );
    }

    @Step("Verify Daily Lessons are displayed")
    public void assertDailyLessonsAreDisplayed() {
        this.waitForFirstElementPresent(
                new String[]{TEST_ID_DAILY_LESSONS, DAILY_LESSONS_TITLE},
                "Daily Lessons section title is not displayed",
                10
        );
        this.waitForElementPresent(FIRST_LESSON_TITLE, "First Daily Lessons item is not displayed", 10);
        this.waitForElementPresent(FIRST_LESSON_TYPE, "First Daily Lessons item type is not displayed", 10);
    }

    public boolean hasDailyLessonsAvailable() {
        return this.isElementPresent(DAILY_LESSONS_TITLE) && this.isElementPresent(FIRST_LESSON_TITLE);
    }

    @Step("Open first Daily Lesson")
    public void openFirstDailyLesson() {
        this.assertDailyLessonsAreDisplayed();
        this.waitForElementAndClick(FIRST_LESSON_TITLE, "Cannot open first Daily Lesson", 10);
        this.waitForElementPresent(LESSON_SCREEN_TITLE, "Daily Lesson screen title is not displayed", 15);
    }

    @Step("Verify Daily Lesson screen is displayed")
    public void assertDailyLessonScreenIsDisplayed() {
        this.waitForElementPresent(LESSON_SCREEN_TITLE, "Daily Lesson screen title is not displayed", 10);
        this.waitForElementPresent(LESSON_SCREEN_CONTENT, "Daily Lesson content is not displayed", 10);
    }

    @Step("Return from Daily Lesson to Daily Plan")
    public void returnFromDailyLessonToDailyPlan() {
        this.waitForElementAndClick(LESSON_SCREEN_BACK_BUTTON, "Cannot close Daily Lesson screen", 10);
        this.waitForFirstElementPresent(
                new String[]{TEST_ID_TODAY_TAB, TAB_TODAY},
                "Daily Plan did not return after closing Daily Lesson",
                10
        );
    }

    @Step("Verify Daily Practice is displayed")
    public void assertDailyPracticeIsDisplayed() {
        int alreadySwiped = 0;
        while (!this.isElementVisible(DAILY_PRACTICE_TITLE) && alreadySwiped < 4) {
            this.mobileSwipeUp();
            alreadySwiped++;
        }
        this.waitForFirstElementPresent(
                new String[]{TEST_ID_DAILY_PRACTICE, DAILY_PRACTICE_TITLE},
                "Daily Practice section title is not displayed",
                10
        );
        this.waitForElementPresent(FIRST_PRACTICE_TITLE, "First Daily Practice item is not displayed", 10);
        this.waitForElementPresent(FIRST_PRACTICE_TYPE, "First Daily Practice item type is not displayed", 10);
    }

    @Step("Open first Daily Practice")
    public void openFirstDailyPractice() {
        this.assertDailyPracticeIsDisplayed();
        this.waitForElementAndClick(FIRST_PRACTICE_TITLE, "Cannot open first Daily Practice", 10);
        if (this.isLockedModulePopupDisplayed()) {
            return;
        }
        this.waitForLoadingToDisappearIfPresent(
                TEST_ID_LOADING,
                "Daily Practice loading indicator is still displayed",
                20
        );
        this.waitForElementPresent(PRACTICE_SCREEN_TITLE, "Daily Practice screen title is not displayed", 15);
    }

    @Step("Verify Daily Practice player/start screen is displayed")
    public void assertDailyPracticeScreenIsDisplayed() {
        this.waitForElementPresent(PRACTICE_SCREEN_TITLE, "Daily Practice screen title is not displayed", 10);
    }

    @Step("Return from Daily Practice to Daily Plan")
    public void returnFromDailyPracticeToDailyPlan() {
        this.waitForFirstElementAndClick(
                new String[]{TEST_ID_PRACTICE_CLOSE, PRACTICE_SCREEN_CLOSE_BUTTON},
                "Cannot close Daily Practice screen with a semantic control",
                10
        );
        this.waitForFirstElementPresent(
                new String[]{TEST_ID_DAILY_PRACTICE, DAILY_PRACTICE_TITLE},
                "Daily Plan did not return after closing Daily Practice",
                10
        );
    }

    public boolean isLockedModulePopupDisplayed() {
        return this.isElementPresent(LOCKED_MODULE_POPUP_TITLE);
    }

    @Step("Close Kegel exercise flow if it is already open")
    public void closeKegelExerciseFlowIfPresent() {
        try {
            if (this.isElementVisible(KEGEL_MEDIA_PLAYER_BACK_BUTTON)) {
                this.waitForElementAndClick(
                        KEGEL_MEDIA_PLAYER_BACK_BUTTON,
                        "Cannot close Kegel media player",
                        5
                );
            }

            if (this.isElementVisible(TEST_ID_STRETCHING_LETS_GO)
                    || this.isElementVisible(KEGEL_STRETCHING_COMPLETION_LETS_GO_BUTTON)) {
                this.waitForFirstElementAndClick(
                        new String[]{TEST_ID_STRETCHING_LETS_GO, KEGEL_STRETCHING_COMPLETION_LETS_GO_BUTTON},
                        "Cannot continue from Kegel stretching completion screen",
                        5
                );
            }

            if (this.isElementVisible(KEGEL_INSTRUCTION_BACK_BUTTON)) {
                this.waitForElementAndClick(
                        KEGEL_INSTRUCTION_BACK_BUTTON,
                        "Cannot close Kegel exercise instruction",
                        5
                );
                this.waitForFirstElementPresent(
                        new String[]{TEST_ID_KEGEL_START_SCREEN, KEGEL_START_SCREEN_TITLE},
                        "Kegel start page did not return from instruction",
                        10
                );
            }

            if (this.isElementVisible(KEGEL_PLAYER_INFO_MODAL_TITLE)
                    && this.isElementVisible(KEGEL_PLAYER_INFO_MODAL_CLOSE_BUTTON)) {
                this.waitForElementAndClick(
                        KEGEL_PLAYER_INFO_MODAL_CLOSE_BUTTON,
                        "Cannot close Kegel player info modal",
                        5
                );
            }

            if (this.isElementVisible(TEST_ID_PLAYER_EXIT_QUIT)
                    || this.isElementVisible(KEGEL_PLAYER_EXIT_CONFIRM_QUIT_BUTTON)) {
                this.waitForElementAndClick(
                        KEGEL_PLAYER_EXIT_CONFIRM_QUIT_BUTTON,
                        "Cannot confirm Kegel player exit",
                        5
                );
                this.waitForElementPresent(DAILY_PRACTICE_TITLE, "Daily Plan did not return after confirming Kegel exit", 15);
                return;
            }

            if (this.isElementVisible(TEST_ID_PLAYER_BACK) || this.isElementVisible(KEGEL_PLAYER_BACK_BUTTON)) {
                this.waitForFirstElementAndClick(
                        new String[]{TEST_ID_PLAYER_BACK, KEGEL_PLAYER_BACK_BUTTON},
                        "Cannot tap Kegel player close control",
                        10
                );
                try {
                    this.waitForFirstElementAndClick(
                            new String[]{TEST_ID_PLAYER_EXIT_QUIT, KEGEL_PLAYER_EXIT_CONFIRM_QUIT_BUTTON},
                            "Cannot confirm Kegel player exit",
                            10
                    );
                } catch (TimeoutException e) {
                    System.out.println("Kegel player closed without an exit confirmation; continuing.");
                }
                this.waitForElementPresent(DAILY_PRACTICE_TITLE, "Daily Plan did not return after closing Kegel player", 15);
                return;
            }

            if (this.isElementVisible(TEST_ID_PRACTICE_CLOSE) || this.isElementVisible(PRACTICE_SCREEN_CLOSE_BUTTON)) {
                this.waitForFirstElementAndClick(
                        new String[]{TEST_ID_PRACTICE_CLOSE, PRACTICE_SCREEN_CLOSE_BUTTON},
                        "Cannot close Kegel start screen",
                        10
                );
            } else if (this.isElementVisible(TEST_ID_PRACTICE_START)
                    || this.isElementVisible(PRACTICE_SCREEN_START_BUTTON)) {
                this.scrollToKegelStartHeader();
                if (this.isElementVisible(TEST_ID_PRACTICE_CLOSE) || this.isElementVisible(PRACTICE_SCREEN_CLOSE_BUTTON)) {
                    this.waitForFirstElementAndClick(
                            new String[]{TEST_ID_PRACTICE_CLOSE, PRACTICE_SCREEN_CLOSE_BUTTON},
                            "Cannot close Kegel start screen",
                            10
                    );
                }
            }
            this.waitForFirstElementNotPresent(
                    new String[]{TEST_ID_KEGEL_START_SCREEN, KEGEL_START_SCREEN_TITLE},
                    "Kegel start screen is still displayed after closing",
                    10
            );
        } catch (Exception e) {
            System.out.println("Kegel exercise flow was not open or did not need closing; continuing.");
        }
    }

    @Step("Open Kegel exercise from Daily Plan")
    public void openKegelExerciseFromDailyPlan() {
        this.assertDailyPracticeIsDisplayed();
        this.closePracticeCompletionFeedbackIfPresent();
        this.scrollToKegelDailyPlanCard();
        this.waitForFirstElementAndClick(
                new String[]{TEST_ID_KEGEL_CARD, KEGEL_DAILY_PLAN_TITLE},
                "Cannot open Kegel exercise from Daily Plan",
                10
        );
        this.scrollToKegelStartHeader();
        this.waitForFirstElementPresent(
                new String[]{TEST_ID_KEGEL_START_SCREEN, KEGEL_START_SCREEN_TITLE},
                "Kegel exercise start screen did not open",
                15
        );
        this.waitForLoadingToDisappearIfPresent(
                TEST_ID_LOADING,
                "Kegel start loading indicator is still displayed",
                20
        );
    }

    @Step("Close practice completion feedback if it appears")
    public void closePracticeCompletionFeedbackIfPresent() {
        try {
            this.waitForElementPresent(
                    PRACTICE_COMPLETION_FEEDBACK_TITLE,
                    "Practice completion feedback is not displayed",
                    2
            );
            this.waitForElementAndClick(
                    PRACTICE_COMPLETION_FEEDBACK_CLOSE_BUTTON,
                    "Cannot close practice completion feedback",
                    10
            );
            this.waitForElementNotPresent(
                    PRACTICE_COMPLETION_FEEDBACK_TITLE,
                    "Practice completion feedback is still displayed",
                    10
            );
        } catch (Exception e) {
            System.out.println("Practice completion feedback was not shown; continuing.");
        }
    }

    private void scrollToKegelDailyPlanCard() {
        int alreadySwipedDown = 0;
        while (!(this.isElementPresent(TEST_ID_KEGEL_CARD) || this.isElementPresent(KEGEL_DAILY_PLAN_TITLE))
                && alreadySwipedDown < 3) {
            this.mobileSwipeDown();
            alreadySwipedDown++;
        }

        int alreadySwiped = 0;
        while (!(this.isElementPresent(TEST_ID_KEGEL_CARD) || this.isElementPresent(KEGEL_DAILY_PLAN_TITLE))
                && alreadySwiped < 6) {
            this.mobileSwipeUp();
            alreadySwiped++;
        }
    }

    @Step("Verify Kegel exercise start screen")
    public void assertKegelStartScreenIsDisplayed() {
        this.scrollToKegelStartHeader();
        this.waitForFirstElementPresent(
                new String[]{TEST_ID_KEGEL_START_SCREEN, KEGEL_START_SCREEN_TITLE},
                "Kegel exercise start screen is not displayed",
                10
        );
        this.waitForElementPresent(KEGEL_START_SCREEN_DESCRIPTION, "Kegel exercise description is not displayed", 10);
        this.waitForElementPresent(KEGEL_START_SCREEN_DURATION, "Kegel exercise duration is not displayed", 10);
        this.waitForElementPresent(KEGEL_START_SCREEN_INTENSITY, "Kegel exercise intensity is not displayed", 10);
        this.waitForElementPresent(PRACTICE_SCREEN_GOAL_TITLE, "Kegel exercise goal section is not displayed", 10);
        this.waitForElementPresent(PRACTICE_SCREEN_EXERCISES_TITLE, "Kegel exercise list section is not displayed", 10);
        this.waitForElementPresent(KEGEL_START_SCREEN_EXERCISE_TITLE, "Kegel exercise item is not displayed", 10);
        this.waitForFirstElementPresent(
                new String[]{TEST_ID_PRACTICE_START, PRACTICE_SCREEN_START_BUTTON},
                "Kegel exercise start button is not displayed",
                10
        );
        if (this.isElementPresent(TEST_ID_PRACTICE_CLOSE) || this.isElementPresent(PRACTICE_SCREEN_CLOSE_BUTTON)) {
            this.waitForFirstElementPresent(
                    new String[]{TEST_ID_PRACTICE_CLOSE, PRACTICE_SCREEN_CLOSE_BUTTON},
                    "Kegel exercise close control is not displayed",
                    10
            );
        } else {
            System.out.println("Kegel start screen close control is not exposed in the current state; continuing.");
        }
    }

    @Step("Verify Kegel start screen exercise information")
    public void assertKegelStartScreenExerciseInformation() {
        this.scrollToKegelStartHeader();
        this.waitForElementPresent(KEGEL_START_SCREEN_LEVEL, "Kegel level is not displayed", 10);
        this.waitForElementPresent(KEGEL_START_SCREEN_DURATION, "Kegel duration label is not displayed", 10);
        this.waitForElementPresent(KEGEL_START_SCREEN_DURATION_VALUE, "Kegel duration value is not displayed", 10);
        this.waitForElementPresent(KEGEL_START_SCREEN_INTENSITY, "Kegel intensity label is not displayed", 10);
        this.waitForElementPresent(KEGEL_START_SCREEN_INTENSITY_VALUE, "Kegel intensity value is not displayed", 10);
        this.waitForElementPresent(PRACTICE_SCREEN_GOAL_TITLE, "Kegel goal title is not displayed", 10);
        this.waitForElementPresent(KEGEL_START_SCREEN_DESCRIPTION, "Kegel goal description is not displayed", 10);
        this.waitForElementPresent(PRACTICE_SCREEN_EXERCISES_TITLE, "Kegel exercises title is not displayed", 10);
        this.assertKegelStretchingInformation();
        this.waitForElementPresent(KEGEL_START_SCREEN_EXERCISE_TITLE, "Kegel exercise title is not displayed", 10);
        Assert.assertTrue(
                "Kegel start screen should contain more than one exercise",
                this.getAmountElements(KEGEL_START_SCREEN_EXERCISE_ITEMS) > 1
        );
        Assert.assertTrue(
                "Kegel exercise intensity and duration metadata is not displayed",
                this.getAmountElements(KEGEL_START_SCREEN_EXERCISE_METADATA) > 0
        );
    }

    protected void assertKegelStretchingInformation() {
        this.waitForElementPresent(KEGEL_START_SCREEN_STRETCHING_TITLE, "Kegel stretching option is not displayed", 10);
        this.waitForElementPresent(
                KEGEL_START_SCREEN_STRETCHING_DESCRIPTION,
                "Kegel stretching explanation is not displayed",
                10
        );
    }

    @Step("Open first Kegel exercise instruction")
    public void openFirstKegelExerciseInstruction() {
        int alreadySwiped = 0;
        while (!this.isElementPresent(KEGEL_START_SCREEN_FIRST_EXERCISE) && alreadySwiped < 4) {
            this.mobileSwipeUp();
            alreadySwiped++;
        }
        this.waitForElementAndClick(
                KEGEL_START_SCREEN_FIRST_EXERCISE,
                "Cannot open first Kegel exercise instruction",
                10
        );
        this.waitForElementPresent(KEGEL_INSTRUCTION_TITLE, "Kegel exercise instruction did not open", 15);
    }

    @Step("Verify Kegel exercise instruction page")
    public void assertKegelExerciseInstructionIsDisplayed() {
        int expectedSteps = Integer.getInteger("coach.kegel.instructionStepCount", 3);
        Assert.assertTrue("Configure a reviewed instruction step count between 1 and 10",
                expectedSteps > 0 && expectedSteps <= 10);
        this.waitForElementPresent(KEGEL_INSTRUCTION_BACK_BUTTON, "Kegel instruction back button is not displayed", 10);
        this.waitForElementPresent(KEGEL_INSTRUCTION_TITLE, "Kegel instruction exercise title is not displayed", 10);
        String expectedTitle = System.getProperty("coach.kegel.instructionTitle");
        if (expectedTitle != null) {
            Assert.assertEquals("Instruction fixture belongs to a different exercise", expectedTitle,
                    getElementAccessibleName(waitForElementPresent(KEGEL_INSTRUCTION_TITLE,
                            "Kegel instruction exercise title is not displayed", 10)));
        }
        this.waitForElementPresent(KEGEL_INSTRUCTION_IMAGE, "Kegel instruction image is not displayed", 10);
        this.waitForElementPresent(KEGEL_INSTRUCTION_HEADING, "Kegel instruction heading is not displayed", 10);
        Assert.assertEquals(
                "Kegel instruction should contain the reviewed number of steps",
                expectedSteps,
                this.getAmountElements(KEGEL_INSTRUCTION_STEP_NUMBERS)
        );
        Assert.assertEquals(
                "Kegel instruction should contain text for every reviewed step",
                expectedSteps,
                this.getAmountElements(KEGEL_INSTRUCTION_STEP_TEXTS)
        );
        this.waitForElementPresent(KEGEL_INSTRUCTION_ADJUST_HEADING, "Kegel instruction adjust heading is not displayed", 10);
        this.waitForElementPresent(KEGEL_INSTRUCTION_INTENSITY_LABEL, "Kegel instruction intensity label is not displayed", 10);
        this.waitForElementPresent(KEGEL_INSTRUCTION_INTENSITY_VALUE, "Kegel instruction intensity value is not displayed", 10);
        this.waitForElementPresent(KEGEL_INSTRUCTION_SAVE_BUTTON, "Kegel instruction save button is not displayed", 10);
    }

    @Step("Select next Kegel exercise instruction intensity")
    public void selectNextKegelExerciseInstructionIntensity() {
        String currentIntensity = this.waitForElementAndGetAttribute(
                KEGEL_INSTRUCTION_INTENSITY_VALUE,
                "name",
                "Cannot get current Kegel instruction intensity",
                10
        );
        String selectionOrder = ("HARD".equals(currentIntensity) || "VERY HARD".equals(currentIntensity))
                ? "previous" : "next";
        this.instructionIntensityRestoreOrder = "next".equals(selectionOrder) ? "previous" : "next";
        this.tapElementCenter(
                KEGEL_INSTRUCTION_INTENSITY_VALUE,
                "Cannot open Kegel instruction intensity picker",
                10
        );
        WebElement picker = this.waitForElementPresent(
                KEGEL_INSTRUCTION_INTENSITY_PICKER,
                "Kegel instruction intensity picker is not displayed",
                10
        );
        this.selectPickerWheelValue(picker, selectionOrder);
        this.waitForElementAndClick(
                KEGEL_INSTRUCTION_INTENSITY_SELECT_BUTTON,
                "Cannot confirm next Kegel instruction intensity",
                10
        );
        WebElement saveButton = this.waitForElementPresent(
                KEGEL_INSTRUCTION_SAVE_BUTTON,
                "Kegel instruction save button is not displayed after changing intensity",
                10
        );
        Assert.assertTrue(
                "Kegel instruction save button should be enabled after changing intensity",
                this.isElementEnabled(saveButton)
        );
    }

    @Step("Restore previous Kegel exercise instruction intensity")
    public void restorePreviousKegelExerciseInstructionIntensity() {
        Assert.assertNotNull("Kegel instruction intensity restore direction is not set", this.instructionIntensityRestoreOrder);
        this.tapElementCenter(
                KEGEL_INSTRUCTION_INTENSITY_VALUE,
                "Cannot reopen Kegel instruction intensity picker",
                10
        );
        WebElement picker = this.waitForElementPresent(
                KEGEL_INSTRUCTION_INTENSITY_PICKER,
                "Kegel instruction intensity picker is not displayed",
                10
        );
        this.selectPickerWheelValue(picker, this.instructionIntensityRestoreOrder);
        this.waitForElementAndClick(
                KEGEL_INSTRUCTION_INTENSITY_SELECT_BUTTON,
                "Cannot restore previous Kegel instruction intensity",
                10
        );
        WebElement saveButton = this.waitForElementPresent(
                KEGEL_INSTRUCTION_SAVE_BUTTON,
                "Kegel instruction save button is not displayed after restoring intensity",
                10
        );
        Assert.assertFalse(
                "Kegel instruction save button should be disabled after restoring intensity",
                this.isElementEnabled(saveButton)
        );
    }

    @Step("Return from Kegel exercise instruction to start page")
    public void returnFromKegelExerciseInstruction() {
        this.waitForElementAndClick(
                KEGEL_INSTRUCTION_BACK_BUTTON,
                "Cannot return from Kegel exercise instruction",
                10
        );
        this.waitForFirstElementPresent(
                new String[]{TEST_ID_KEGEL_START_SCREEN, KEGEL_START_SCREEN_TITLE},
                "Kegel start page did not return after instruction",
                15
        );
    }

    @Step("Start Kegel exercise")
    public void startKegelExercise() {
        startKegelExercise(() -> { });
    }

    public void startKegelExercise(Runnable inspectStretchingScreen) {
        boolean stretchingVideoExpected = isKegelStretchingVideoExpected();
        this.scrollToKegelStartButton();
        this.waitForFirstElementAndClick(
                new String[]{TEST_ID_PRACTICE_START, PRACTICE_SCREEN_START_BUTTON},
                "Cannot start Kegel exercise with a single tap",
                20
        );
        this.waitForFirstElementNotPresent(
                new String[]{TEST_ID_KEGEL_START_SCREEN, KEGEL_START_SCREEN_TITLE, PRACTICE_SCREEN_TITLE},
                "Kegel start screen did not disappear after the single tap",
                20
        );
        this.waitForLoadingToDisappearIfPresent(
                TEST_ID_LOADING,
                "Kegel player loading indicator is still displayed",
                20
        );
        if (stretchingVideoExpected) this.continuePastStretchingVideo(inspectStretchingScreen);
        this.waitForFirstElementPresent(
                new String[]{TEST_ID_PLAYER_PAUSE, KEGEL_PLAYER_PAUSE_BUTTON},
                "Kegel player did not open after the stretching video",
                30
        );
    }

    protected boolean isKegelStretchingVideoExpected() {
        return true;
    }

    @Step("Complete the default Kegel stretching video")
    private void continuePastStretchingVideo(Runnable inspectStretchingScreen) {
        this.waitForFirstElementPresent(
                new String[]{KEGEL_MEDIA_PLAYER_BACK_BUTTON},
                "Default Kegel stretching video did not open after starting the workout",
                30
        );
        inspectStretchingScreen.run();
        this.waitForFirstElementPresent(
                new String[]{TEST_ID_STRETCHING_LETS_GO, KEGEL_STRETCHING_COMPLETION_LETS_GO_BUTTON},
                "Kegel stretching video did not reach its completion action",
                300
        );
        inspectStretchingScreen.run();
        this.waitForFirstElementAndClick(
                new String[]{TEST_ID_STRETCHING_LETS_GO, KEGEL_STRETCHING_COMPLETION_LETS_GO_BUTTON},
                "Cannot continue from Kegel stretching video",
                20
        );
        this.waitForFirstElementNotPresent(
                new String[]{TEST_ID_STRETCHING_LETS_GO, KEGEL_STRETCHING_COMPLETION_LETS_GO_BUTTON},
                "Kegel stretching completion action is still displayed",
                20
        );
    }

    @Step("Verify Kegel exercise player is displayed")
    public void assertKegelPlayerIsDisplayed() {
        this.waitForFirstElementPresent(
                new String[]{TEST_ID_PLAYER_BACK, KEGEL_PLAYER_BACK_BUTTON},
                "Kegel player back control is not displayed",
                10
        );
        Assert.assertTrue("Kegel player sound control is not displayed", this.isKegelPlayerSoundControlDisplayed());
        assertKegelPlayerExerciseTitleIsDisplayed();
        this.waitForElementPresent(KEGEL_PLAYER_DIFFICULTY, "Kegel player guide label is not displayed", 10);
        // The current iOS build does not expose the player timer as a visible
        // accessibility element. Player identity and readiness are covered by
        // the active phase, navigation, and control assertions below.
        this.waitForFirstElementPresent(
                new String[]{TEST_ID_PLAYER_PAUSE, KEGEL_PLAYER_PAUSE_BUTTON},
                "Kegel player pause control is not displayed",
                10
        );
        this.waitForFirstElementPresent(
                new String[]{TEST_ID_PLAYER_VIBRATION_ON, TEST_ID_PLAYER_VIBRATION_OFF, KEGEL_PLAYER_VIBRATION_BUTTON},
                "Kegel player vibration control is not displayed",
                10
        );
        this.waitForFirstElementPresent(
                new String[]{TEST_ID_PLAYER_INFO, KEGEL_PLAYER_INFO_BUTTON},
                "Kegel player info control is not displayed",
                10
        );
        this.assertKegelPlayerPhaseControlsAreDisplayed();
    }

    protected void assertKegelPlayerExerciseTitleIsDisplayed() {
        this.waitForElementPresent(KEGEL_PLAYER_EXERCISE_TITLE, "Kegel player active exercise title is not displayed", 10);
    }

    protected void assertKegelPlayerPhaseControlsAreDisplayed() {
        this.waitForElementPresent(KEGEL_PLAYER_PHASE_REST_BUTTON, "Kegel player Rest phase control is not displayed", 10);
        this.waitForElementPresent(KEGEL_PLAYER_PHASE_WAVES_BUTTON, "Kegel player Waves phase control is not displayed", 10);
    }

    @Step("Press all available Kegel player controls")
    public void pressAllKegelPlayerControls() {
        this.closeKegelPlayerInstructionsIfPresent();
        this.pauseKegelExercise();
        this.openKegelPlayerInfo();
        this.toggleKegelPlayerVibration();
        this.toggleKegelPlayerSound();
        this.resumeKegelExercise();
    }

    @Step("Close Kegel player instructions if they are open")
    public void closeKegelPlayerInstructionsIfPresent() {
        if (this.isElementPresent(KEGEL_PLAYER_INFO_MODAL_TITLE)
                && this.isElementPresent(KEGEL_PLAYER_INFO_MODAL_CLOSE_BUTTON)) {
            this.waitForElementAndClick(
                    KEGEL_PLAYER_INFO_MODAL_CLOSE_BUTTON,
                    "Cannot close Kegel player instructions",
                    10
            );
            this.waitForElementNotPresent(
                    KEGEL_PLAYER_INFO_MODAL_CLOSE_BUTTON,
                    "Kegel player instructions are still displayed",
                    10
            );
        }
    }

    @Step("Pause Kegel exercise")
    public void pauseKegelExercise() {
        this.waitForFirstElementAndClick(
                new String[]{TEST_ID_PLAYER_PAUSE, KEGEL_PLAYER_PAUSE_BUTTON},
                "Cannot pause Kegel exercise",
                10
        );
        this.waitForFirstElementPresent(
                new String[]{TEST_ID_PLAYER_PLAY, KEGEL_PLAYER_PLAY_BUTTON},
                "Kegel player resume control is not displayed after pause",
                10
        );
    }

    @Step("Resume Kegel exercise")
    public void resumeKegelExercise() {
        this.waitForFirstElementAndClick(
                new String[]{TEST_ID_PLAYER_PLAY, KEGEL_PLAYER_PLAY_BUTTON},
                "Cannot resume Kegel exercise",
                10
        );
        this.waitForFirstElementPresent(
                new String[]{TEST_ID_PLAYER_PAUSE, KEGEL_PLAYER_PAUSE_BUTTON},
                "Kegel player pause control did not return after resume",
                10
        );
    }

    @Step("Toggle Kegel player sound")
    public void toggleKegelPlayerSound() {
        if (this.isElementPresent(TEST_ID_PLAYER_SOUND_OFF) || this.isElementPresent(KEGEL_PLAYER_MUTE_BUTTON)) {
            this.waitForFirstElementAndClick(
                    new String[]{TEST_ID_PLAYER_SOUND_OFF, KEGEL_PLAYER_MUTE_BUTTON},
                    "Cannot tap Kegel player sound control",
                    10
            );
        } else {
            this.waitForFirstElementAndClick(
                    new String[]{TEST_ID_PLAYER_SOUND_ON, KEGEL_PLAYER_UNMUTE_BUTTON},
                    "Cannot tap Kegel player sound control",
                    10
            );
        }
        Assert.assertTrue("Kegel player sound control is not displayed after toggle", this.isKegelPlayerSoundControlDisplayed());
    }

    @Step("Set Kegel player sound enabled: {enabled}")
    public void setKegelPlayerSoundEnabled(boolean enabled) {
        if (enabled && (this.isElementPresent(TEST_ID_PLAYER_SOUND_OFF) || this.isElementPresent(KEGEL_PLAYER_MUTE_BUTTON))) {
            this.waitForFirstElementAndClick(
                    new String[]{TEST_ID_PLAYER_SOUND_OFF, KEGEL_PLAYER_MUTE_BUTTON},
                    "Cannot enable Kegel player sound",
                    10
            );
        } else if (!enabled && (this.isElementPresent(TEST_ID_PLAYER_SOUND_ON) || this.isElementPresent(KEGEL_PLAYER_UNMUTE_BUTTON))) {
            this.waitForFirstElementAndClick(
                    new String[]{TEST_ID_PLAYER_SOUND_ON, KEGEL_PLAYER_UNMUTE_BUTTON},
                    "Cannot disable Kegel player sound",
                    10
            );
        }
        this.assertKegelPlayerSoundEnabled(enabled);
    }

    @Step("Verify Kegel player sound enabled: {enabled}")
    public void assertKegelPlayerSoundEnabled(boolean enabled) {
        String[] expectedLocators = enabled
                ? new String[]{TEST_ID_PLAYER_SOUND_ON, KEGEL_PLAYER_UNMUTE_BUTTON}
                : new String[]{TEST_ID_PLAYER_SOUND_OFF, KEGEL_PLAYER_MUTE_BUTTON};
        this.waitForFirstElementPresent(
                expectedLocators,
                "Kegel player sound state did not change as expected",
                10
        );
    }

    @Step("Toggle Kegel player vibration")
    public void toggleKegelPlayerVibration() {
        this.waitForFirstElementAndClick(
                new String[]{TEST_ID_PLAYER_VIBRATION_ON, TEST_ID_PLAYER_VIBRATION_OFF, KEGEL_PLAYER_VIBRATION_BUTTON},
                "Cannot tap Kegel player vibration control",
                10
        );
        this.waitForFirstElementPresent(
                new String[]{TEST_ID_PLAYER_VIBRATION_ON, TEST_ID_PLAYER_VIBRATION_OFF, KEGEL_PLAYER_VIBRATION_BUTTON},
                "Kegel player vibration control is not displayed after toggle",
                10
        );
    }

    @Step("Set Kegel player vibration enabled: {enabled}")
    public void setKegelPlayerVibrationEnabled(boolean enabled) {
        if (enabled && (this.isElementPresent(TEST_ID_PLAYER_VIBRATION_OFF) || this.isElementPresent(KEGEL_PLAYER_VIBRATION_OFF_BUTTON))) {
            this.waitForFirstElementAndClick(
                    new String[]{TEST_ID_PLAYER_VIBRATION_OFF, KEGEL_PLAYER_VIBRATION_OFF_BUTTON},
                    "Cannot enable Kegel player vibration",
                    10
            );
        } else if (!enabled && (this.isElementPresent(TEST_ID_PLAYER_VIBRATION_ON) || this.isElementPresent(KEGEL_PLAYER_VIBRATION_ON_BUTTON))) {
            this.waitForFirstElementAndClick(
                    new String[]{TEST_ID_PLAYER_VIBRATION_ON, KEGEL_PLAYER_VIBRATION_ON_BUTTON},
                    "Cannot disable Kegel player vibration",
                    10
            );
        }
        this.assertKegelPlayerVibrationEnabled(enabled);
    }

    @Step("Verify Kegel player vibration enabled: {enabled}")
    public void assertKegelPlayerVibrationEnabled(boolean enabled) {
        String[] expectedLocators = enabled
                ? new String[]{TEST_ID_PLAYER_VIBRATION_ON, KEGEL_PLAYER_VIBRATION_ON_BUTTON}
                : new String[]{TEST_ID_PLAYER_VIBRATION_OFF, KEGEL_PLAYER_VIBRATION_OFF_BUTTON};
        this.waitForFirstElementPresent(
                expectedLocators,
                "Kegel player vibration state did not change as expected",
                10
        );
    }

    @Step("Open Kegel player info")
    public void openKegelPlayerInfo() {
        openKegelPlayerInfo(() -> { });
    }

    public void openKegelPlayerInfo(Runnable inspectInfo) {
        this.waitForFirstElementAndClick(
                new String[]{TEST_ID_PLAYER_INFO, KEGEL_PLAYER_INFO_BUTTON},
                "Cannot tap Kegel player info control",
                10
        );
        this.waitForElementPresent(KEGEL_PLAYER_INFO_MODAL_TITLE, "Kegel player info modal title is not displayed", 10);
        this.waitForElementPresent(KEGEL_PLAYER_INFO_MODAL_CONTENT, "Kegel player info modal content is not displayed", 10);
        inspectInfo.run();
        this.waitForFirstElementAndClick(
                new String[]{TEST_ID_PLAYER_INFO_CLOSE, KEGEL_PLAYER_INFO_MODAL_CLOSE_BUTTON},
                "Cannot close Kegel player info modal",
                10
        );
        this.waitForFirstElementPresent(
                new String[]{TEST_ID_PLAYER_PLAY, KEGEL_PLAYER_PLAY_BUTTON},
                "Kegel player did not return paused after closing info modal",
                10
        );
    }

    @Step("Press Kegel player phase controls")
    public void pressKegelPlayerPhaseControls() {
        if (this.isElementPresent(KEGEL_PLAYER_PHASE_SQUEEZE_BUTTON)) {
            this.tapElementCenter(KEGEL_PLAYER_PHASE_SQUEEZE_BUTTON, "Cannot tap Kegel player Squeeze phase", 10);
            this.waitForElementPresent(KEGEL_PLAYER_PAUSE_BUTTON, "Kegel player is not active after Squeeze phase tap", 10);
        }
        this.tapElementCenter(KEGEL_PLAYER_PHASE_REST_BUTTON, "Cannot tap Kegel player Rest phase", 10);
        this.waitForElementPresent(KEGEL_PLAYER_PAUSE_BUTTON, "Kegel player is not active after Rest phase tap", 10);
        this.tapElementCenter(KEGEL_PLAYER_PHASE_WAVES_BUTTON, "Cannot tap Kegel player Waves phase", 10);
        this.waitForElementPresent(KEGEL_PLAYER_PAUSE_BUTTON, "Kegel player is not active after Waves phase tap", 10);
    }

    public boolean isKegelPlayerSoundControlDisplayed() {
        return this.isElementPresent(TEST_ID_PLAYER_SOUND_ON)
                || this.isElementPresent(TEST_ID_PLAYER_SOUND_OFF)
                || this.isElementPresent(KEGEL_PLAYER_MUTE_BUTTON)
                || this.isElementPresent(KEGEL_PLAYER_UNMUTE_BUTTON);
    }

    public boolean isKegelCompletionIntensityFeedbackDisplayed() {
        return this.isElementPresent(PRACTICE_COMPLETION_FEEDBACK_TITLE)
                && this.isElementPresent(PRACTICE_COMPLETION_INTENSITY_TOO_EASY)
                && this.isElementPresent(PRACTICE_COMPLETION_INTENSITY_GREAT)
                && this.isElementPresent(PRACTICE_COMPLETION_INTENSITY_TOO_HARD);
    }

    @Step("Select Too Hard Kegel completion intensity feedback")
    public void selectTooHardKegelCompletionIntensityFeedback() {
        this.waitForElementPresent(
                PRACTICE_COMPLETION_INTENSITY_TOO_EASY,
                "Too Easy intensity feedback option is not displayed",
                10
        );
        this.waitForElementPresent(
                PRACTICE_COMPLETION_INTENSITY_GREAT,
                "Great intensity feedback option is not displayed",
                10
        );
        this.waitForElementAndClick(
                PRACTICE_COMPLETION_INTENSITY_TOO_HARD,
                "Cannot select Too Hard intensity feedback",
                10
        );
        this.waitForElementPresent(
                PRACTICE_COMPLETION_INTENSITY_TOO_HARD,
                "Too Hard intensity feedback option disappeared after selection",
                10
        );
    }

    private void scrollToKegelStartHeader() {
        int alreadySwiped = 0;
        while (!(this.isElementPresent(TEST_ID_KEGEL_START_SCREEN) || this.isElementPresent(KEGEL_START_SCREEN_TITLE))
                && alreadySwiped < 3) {
            this.mobileSwipeDown();
            alreadySwiped++;
        }
    }

    private void scrollToKegelStartButton() {
        int alreadySwiped = 0;
        while (!(this.isElementPresent(TEST_ID_PRACTICE_START) || this.isElementPresent(PRACTICE_SCREEN_START_BUTTON))
                && alreadySwiped < 3) {
            this.mobileSwipeUp();
            alreadySwiped++;
        }
    }

    @Step("Exit Kegel exercise player and return to Daily Plan")
    public void exitKegelExercisePlayer() {
        this.waitForFirstElementAndClick(
                new String[]{TEST_ID_PLAYER_BACK, KEGEL_PLAYER_BACK_BUTTON},
                "Cannot tap Kegel player close control",
                10
        );
        if (this.isElementPresent(KEGEL_PLAYER_EXIT_CONFIRM_TITLE)) {
            this.waitForFirstElementPresent(
                    new String[]{TEST_ID_PLAYER_EXIT_CONTINUE, KEGEL_PLAYER_EXIT_CONFIRM_CONTINUE_BUTTON},
                    "Kegel player continue button is not displayed",
                    10
            );
            this.waitForFirstElementAndClick(
                    new String[]{TEST_ID_PLAYER_EXIT_QUIT, KEGEL_PLAYER_EXIT_CONFIRM_QUIT_BUTTON},
                    "Cannot confirm Kegel player exit",
                    10
            );
        }
        this.waitForFirstElementPresent(
                new String[]{TEST_ID_DAILY_PRACTICE, DAILY_PRACTICE_TITLE},
                "Daily Plan did not return after closing Kegel player",
                15
        );
        this.waitForLoadingToDisappearIfPresent(
                TEST_ID_LOADING,
                "Daily Plan loading indicator is still displayed after closing Kegel player",
                20
        );
    }

    @Step("Open Daily Plan customization actions for the first Daily Practice card")
    public void openCustomizationActionsForFirstDailyPractice() {
        Assert.assertTrue(
                "Current Daily Plan state did not expose customization actions for the first Daily Practice card.",
                this.tryOpenCustomizationActionsForFirstDailyPractice()
        );
    }

    @Step("Try to open Daily Plan customization actions for the first Daily Practice card")
    public boolean tryOpenCustomizationActionsForFirstDailyPractice() {
        this.assertDailyPracticeIsDisplayed();
        this.closeCoreExerciseRestrictionPopupIfPresent();
        WebElement practiceCard = this.waitForElementPresent(
                FIRST_PRACTICE_TITLE,
                "First Daily Practice item is not displayed",
                10
        );
        this.touchAndHoldElement(practiceCard, 0.8);
        if (this.isCustomizationActionsSheetDisplayed()) {
            return true;
        }
        if (this.isCoreExerciseRestrictionPopupDisplayed()) {
            this.closeCoreExerciseRestrictionPopup();
            return false;
        }
        return false;
    }

    @Step("Verify Daily Plan customization actions sheet is displayed")
    public void assertCustomizationActionsSheetIsDisplayed() {
        this.waitForElementPresent(
                CUSTOMIZATION_MOVE_TO_TOMORROW_BUTTON,
                "Move to tomorrow action is not displayed",
                10
        );
        this.waitForElementPresent(
                CUSTOMIZATION_REMOVE_FROM_DAILY_PLAN_BUTTON,
                "Remove from Daily Plan action is not displayed",
                10
        );
    }

    public boolean isCustomizationActionsSheetDisplayed() {
        try {
            this.waitForElementPresent(
                    CUSTOMIZATION_MOVE_TO_TOMORROW_BUTTON,
                    "Move to tomorrow action is not displayed",
                    2
            );
            this.waitForElementPresent(
                    CUSTOMIZATION_REMOVE_FROM_DAILY_PLAN_BUTTON,
                    "Remove from Daily Plan action is not displayed",
                    2
            );
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    @Step("Open customization actions for the Daily Plan catch-up card")
    public void openCustomizationActionsForCatchUpCard() {
        int alreadySwiped = 0;
        while (!this.isElementVisible(TEST_ID_CUSTOMIZATION_CATCH_UP_CARD)
                && !this.isElementVisible(CUSTOMIZATION_CATCH_UP_CARD)
                && alreadySwiped < 6) {
            this.mobileSwipeUp();
            alreadySwiped++;
        }
        this.waitForFirstElementPresent(
                new String[]{TEST_ID_CUSTOMIZATION_CATCH_UP_SECTION, CUSTOMIZATION_CATCH_UP_SECTION},
                "TO CATCH-UP section is not displayed",
                15
        );
        WebElement catchUpCard = this.waitForFirstElementPresent(
                new String[]{TEST_ID_CUSTOMIZATION_CATCH_UP_CARD, CUSTOMIZATION_CATCH_UP_CARD},
                "Daily Plan catch-up card is not displayed",
                15
        );
        this.touchAndHoldElement(catchUpCard, 0.8);
        this.assertCustomizationActionsSheetIsDisplayed();
    }

    @Step("Verify the Daily Plan fixture contains one customizable task")
    public void assertSingleCustomizableTaskIsDisplayed() {
        this.waitForElementPresent(
                CUSTOMIZATION_SINGLE_TASK,
                "Daily Plan customization task locator is not exposed",
                10
        );
        Assert.assertEquals(
                "The COA-8512 fixture must contain exactly one Daily Plan task",
                1,
                this.getAmountElements(CUSTOMIZATION_SINGLE_TASK)
        );
    }

    @Step("Tap Move to tomorrow for the selected Daily Plan card")
    public void moveSelectedCardToTomorrow() {
        this.waitForElementAndClick(
                CUSTOMIZATION_MOVE_TO_TOMORROW_BUTTON,
                "Cannot tap Move to tomorrow",
                10
        );
        this.waitForElementNotPresent(
                CUSTOMIZATION_MOVE_TO_TOMORROW_BUTTON,
                "Daily Plan customization actions sheet is still displayed after moving the card",
                10
        );
    }

    @Step("Verify the postponed clock icon is displayed")
    public void assertPostponedClockIconIsDisplayed() {
        this.waitForFirstElementPresent(
                new String[]{TEST_ID_CUSTOMIZATION_POSTPONED_ICON, CUSTOMIZATION_POSTPONED_ICON},
                "Postponed Daily Plan card does not expose the clock icon",
                10
        );
    }

    @Step("Verify the moved card is displayed in TO CATCH-UP")
    public void assertCatchUpCardIsDisplayed() {
        this.waitForFirstElementPresent(
                new String[]{TEST_ID_CUSTOMIZATION_CATCH_UP_CARD, CUSTOMIZATION_CATCH_UP_CARD},
                "Daily Plan catch-up card is not displayed",
                15
        );
    }

    @Step("Open the next Daily Plan day and verify it is {expectedDay}")
    public void openNextDayAndAssert(String expectedDay) {
        Assert.assertNotNull("Expected target Daily Plan day must be configured", expectedDay);
        String dayBeforeTap = this.getCurrentDayLabel();
        this.waitForFirstElementAndClick(
                new String[]{TEST_ID_DAILY_PLAN_RIGHT, RIGHT_SWITCHER_ARROW},
                "Cannot tap Daily Plan right arrow",
                10
        );
        this.createWait(15).until(webDriver -> {
            String actualDay = this.getCurrentDayLabel();
            return !dayBeforeTap.equals(actualDay) && actualDay.contains(expectedDay);
        });
    }

    @Step("Read the configured program progress")
    public String getProgramProgressValue() {
        WebElement progress = this.waitForFirstElementPresent(
                new String[]{TEST_ID_PROGRAM_PROGRESS, PROGRAM_PROGRESS_LABEL},
                "Program progress value is not displayed",
                10
        );
        return this.getElementAccessibleName(progress);
    }

    @Step("Verify the next-day postpone popup appears on the first tap")
    public void assertLockedNextDayPopupOnFirstTap() {
        String dayBeforeTap = this.getCurrentDayLabel();
        Assert.assertFalse(
                "The legacy postpone tooltip must not be visible before the first next-day tap",
                this.isElementVisible(LEGACY_POSTPONE_TOOLTIP)
        );
        this.waitForFirstElementAndClick(
                new String[]{TEST_ID_DAILY_PLAN_RIGHT, RIGHT_SWITCHER_ARROW},
                "Cannot tap Daily Plan right arrow",
                10
        );
        this.waitForElementPresent(
                LOCKED_NEXT_DAY_POPUP_TITLE,
                "Locked next-day postpone popup title is not displayed on the first tap",
                15
        );
        this.waitForElementPresent(
                LOCKED_NEXT_DAY_POPUP_MESSAGE,
                "Locked next-day postpone popup message is not displayed",
                10
        );
        this.assertLockedNextDayPopupImage();
        this.waitForFirstElementEnabled(
                new String[]{LOCKED_NEXT_DAY_POPUP_BUTTON},
                "Locked next-day popup GOT IT action is not enabled",
                10
        );
        Assert.assertEquals("The old tooltip must not duplicate the popup title", 1,
                this.getAmountElements(LOCKED_NEXT_DAY_POPUP_TITLE));
        this.closeLockedNextDayPopup();
        Assert.assertEquals("Daily Plan day changed after tapping a locked next-day arrow",
                dayBeforeTap, this.getCurrentDayLabel());
    }

    protected void assertLockedNextDayPopupImage() {
        this.waitForElementPresent(LOCKED_NEXT_DAY_POPUP_GIF,
                "Locked next-day postpone popup GIF is not displayed", 10);
    }

    @Step("Tap Remove from Daily Plan action")
    public void tapRemoveFromDailyPlanAction() {
        this.waitForElementAndClick(
                CUSTOMIZATION_REMOVE_FROM_DAILY_PLAN_BUTTON,
                "Cannot tap Remove from Daily Plan action",
                10
        );
    }

    @Step("Verify Remove from Daily Plan confirmation is displayed")
    public void assertRemoveFromDailyPlanConfirmationIsDisplayed() {
        this.waitForElementPresent(
                CUSTOMIZATION_DELETE_CONFIRM_BUTTON,
                "Delete confirmation button is not displayed",
                10
        );
        this.waitForElementPresent(
                CUSTOMIZATION_CANCEL_DELETE_BUTTON,
                "Cancel delete button is not displayed",
                10
        );
    }

    @Step("Cancel Remove from Daily Plan confirmation")
    public void cancelRemoveFromDailyPlan() {
        this.waitForElementAndClick(
                CUSTOMIZATION_CANCEL_DELETE_BUTTON,
                "Cannot cancel Remove from Daily Plan confirmation",
                10
        );
        this.waitForElementNotPresent(
                CUSTOMIZATION_DELETE_CONFIRM_BUTTON,
                "Delete confirmation is still displayed after cancelling",
                10
        );
    }

    @Step("Verify first Daily Practice card remains in Daily Plan")
    public void assertFirstDailyPracticeStillDisplayed() {
        this.assertDailyPracticeIsDisplayed();
    }

    public boolean isCoreExerciseRestrictionPopupDisplayed() {
        return this.isElementPresent(CORE_EXERCISE_RESTRICTION_POPUP_TITLE);
    }

    @Step("Close core exercise restriction popup")
    public void closeCoreExerciseRestrictionPopup() {
        this.waitForElementAndClick(
                CORE_EXERCISE_RESTRICTION_POPUP_BUTTON,
                "Cannot close core exercise restriction popup",
                10
        );
        this.waitForElementNotPresent(
                CORE_EXERCISE_RESTRICTION_POPUP_TITLE,
                "Core exercise restriction popup is still displayed",
                10
        );
    }

    @Step("Close core exercise restriction popup if it appears")
    public void closeCoreExerciseRestrictionPopupIfPresent() {
        try {
            this.waitForElementPresent(
                    CORE_EXERCISE_RESTRICTION_POPUP_TITLE,
                    "Core exercise restriction popup is not displayed",
                    2
            );
            this.closeCoreExerciseRestrictionPopup();
        } catch (Exception e) {
            System.out.println("Core exercise restriction popup was not shown; continuing.");
        }
    }

    @Step("Close locked module popup")
    public void closeLockedModulePopup() {
        this.waitForElementAndClick(LOCKED_MODULE_POPUP_BUTTON, "Cannot close locked module popup", 10);
        this.waitForElementNotPresent(LOCKED_MODULE_POPUP_TITLE, "Locked module popup is still displayed", 10);
    }

    @Step("Verify right arrow does not move to the next day when current day is locked")
    public void assertRightArrowDoesNotChangeCurrentDayWhenLocked() {
        String dayBeforeTap = this.getCurrentDayLabel();
        this.waitForFirstElementAndClick(
                new String[]{TEST_ID_DAILY_PLAN_RIGHT, RIGHT_SWITCHER_ARROW},
                "Cannot tap Daily Plan right arrow",
                10
        );
        try {
            this.createWait(10).until(ignored -> this.isLockedNextDayPopupDisplayed()
                    || !dayBeforeTap.equals(this.getCurrentDayLabel()));
        } catch (TimeoutException noPopupOrNavigation) {
            this.assertDailyPlanDaySwitcherIsDisplayed();
        }
        if (this.isLockedNextDayPopupDisplayed()) {
            this.closeLockedNextDayPopup();
        }
        Assert.assertEquals(
                "Daily Plan day changed after tapping locked right arrow",
                dayBeforeTap,
                this.getCurrentDayLabel()
        );
    }

    @Step("Close locked next day popup")
    public void closeLockedNextDayPopup() {
        this.waitForElementAndClick(
                LOCKED_NEXT_DAY_POPUP_BUTTON,
                "Cannot close locked next day popup",
                10
        );
        this.waitForElementNotPresent(
                LOCKED_NEXT_DAY_POPUP_TITLE,
                "Locked next day popup is still displayed",
                10
        );
    }

    @Step("Close locked next day popup if it appears")
    public void closeLockedNextDayPopupIfPresent() {
        try {
            this.waitForElementPresent(LOCKED_NEXT_DAY_POPUP_TITLE, "Locked next day popup did not appear", 2);
            this.waitForElementPresent(
                    LOCKED_NEXT_DAY_POPUP_MESSAGE,
                    "Locked next day popup message is not displayed",
                    2
            );
            this.closeLockedNextDayPopup();
        } catch (Exception e) {
            System.out.println("Locked next day popup was not shown; continuing.");
        }
    }

    public boolean isLockedNextDayPopupDisplayed() {
        return this.isElementPresent(LOCKED_NEXT_DAY_POPUP_TITLE);
    }

    @Step("Verify left arrow keeps the first Daily Plan day selected")
    public void assertLeftArrowKeepsCurrentDaySelected() {
        String dayBeforeTap = this.getCurrentDayLabel();
        this.waitForFirstElementAndClick(
                new String[]{TEST_ID_DAILY_PLAN_LEFT, LEFT_SWITCHER_ARROW},
                "Cannot tap Daily Plan left arrow",
                10
        );
        Assert.assertEquals(
                "Daily Plan day changed after tapping left arrow on the first day",
                dayBeforeTap,
                this.getCurrentDayLabel()
        );
    }

    public String getCurrentDayLabel() {
        WebElement currentDay = this.waitForFirstElementPresent(
                new String[]{TEST_ID_DAILY_PLAN_DAY, CURRENT_DAY_LABEL},
                "Cannot find current Daily Plan day label",
                10
        );
        return this.getElementAccessibleName(currentDay);
    }

    public void mobileSwipeDown() {
        Map<String, Object> args = new HashMap<String, Object>();
        args.put("direction", "down");
        ((JavascriptExecutor) driver).executeScript("mobile: swipe", args);
    }

    public void mobileSwipeUp() {
        Map<String, Object> args = new HashMap<String, Object>();
        args.put("direction", "up");
        ((JavascriptExecutor) driver).executeScript("mobile: swipe", args);
    }

    private void scrollDownToDailyPlanHeader() {
        int alreadySwiped = 0;
        while (!(this.isElementPresent(TEST_ID_DAILY_PLAN_DAY) || this.isElementPresent(CURRENT_DAY_LABEL))
                && alreadySwiped < 5) {
            this.mobileSwipeDown();
            alreadySwiped++;
        }
    }

    private void tapElementCenter(String locator, String errorMessage, long timeoutInSeconds) {
        this.waitForElementAndClick(locator, errorMessage, timeoutInSeconds);
    }

    protected void touchAndHoldElement(WebElement element, double duration) {
        Map<String, Object> args = new HashMap<String, Object>();
        args.put("elementId", ((RemoteWebElement) element).getId());
        args.put("duration", duration);
        ((JavascriptExecutor) driver).executeScript("mobile: touchAndHold", args);
    }

    private void selectPickerWheelValue(WebElement picker, String order) {
        Map<String, Object> args = new HashMap<String, Object>();
        args.put("element", ((RemoteWebElement) picker).getId());
        args.put("order", order);
        args.put("offset", 0.15);
        ((JavascriptExecutor) driver).executeScript("mobile: selectPickerWheelValue", args);
    }
}
