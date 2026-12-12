package lib.ui.ios;

import io.qameta.allure.Step;
import lib.PostAuthQuestionnaireException;
import lib.ui.OnboardingGoal;
import lib.ui.OnboardingPageObject;
import org.junit.Assert;
import org.openqa.selenium.Alert;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.NoAlertPresentException;
import org.openqa.selenium.Rectangle;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.support.ui.Quotes;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;

public class iOSOnboardingPageObject extends OnboardingPageObject {
    private boolean preserveNotificationPermissionPrompt;
    private static final String START_BUTTON = iOSCoachFlowPageObject.WELCOME_START_BUTTON;
    private static final String GOAL_TITLE =
            "xpath://XCUIElementTypeStaticText[contains(translate(@name, "
                    + "'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ'), "
                    + "'WHAT DO YOU WANT TO ACHIEVE')]";
    private static final String CONTINUE_BUTTON = "id:CONTINUE";
    private static final String ADDITIONAL_GOALS_TITLE =
            "xpath://XCUIElementTypeStaticText[translate(normalize-space(@name), "
                    + "'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')='WHAT ELSE DO YOU WANT TO ACHIEVE?']";
    private static final String PAYWALL_MARKER = "id:subscription_paywall";
    private static final String PAYWALL_MARKER_FALLBACK = "id:START FREE TRIAL";
    private static final String TESTFLIGHT_PAYWALL_CLOSE = "id:ic_outline_close";
    private static final String TESTFLIGHT_PAYWALL_RESTORE = "id:RESTORE";
    private static final String SPECIAL_OFFER_CLOSE = "id:SpecialOfferClose";
    private static final String WORKBOOK_CLOSE =
            "xpath://XCUIElementTypeButton[@name='PDFGuideUpsellCloseImage' or @name='PDFGuideUpsellCloseImageFemale']";
    private static final String TODAY_TAB = "id:Today";
    private static final String EMAIL_SKIP_WARNING =
            "xpath://XCUIElementTypeStaticText[@visible='true' and starts-with(@name,"
                    + "'If you continue without attaching email,')]";
    private static final String GRAPHICAL_CLOSENESS_QUESTION =
            "id:How close do you currently feel to your partner?";
    private static final String SATISFACTION_QUESTION = "id:How satisfied are you with your intimate life?";
    private static final String WEB_VIEW = "//XCUIElementTypeWebView[@visible='true']";
    private static final String WEB_SCALE = WEB_VIEW
            + "[.//XCUIElementTypeStaticText[@name='Rate from 1 to 5:' and @visible='true']]";
    private static final String WEB_MULTI_CHOICE = WEB_VIEW
            + "[.//XCUIElementTypeStaticText[@visible='true' and ("
            + "@name='Would you like to explore any of these?'"
            + " or @name='Anything else spark your interest?'"
            + " or @name='Are you also interested in following topics?'"
            + " or @name='Are you also interested in the following topics?')]]";
    private static final String WEB_STATEMENT = WEB_VIEW
            + "[.//XCUIElementTypeStaticText[@visible='true'"
            + " and @name='Do you relate to the following statement?']]";
    private static final String WEB_HEADER = "//XCUIElementTypeOther[@visible='true' and contains(@traits,'Header')]";
    private static final By PROGRAM_PICKER_CARD = By.xpath(
            "//XCUIElementTypeOther[@name='ProgramSelectionCardView' and @visible='true']"
    );

    private static final By SEMANTIC_QUESTIONNAIRE_ACTION = By.xpath(
            "//XCUIElementTypeButton[@visible='true' and @enabled='true' and ("
                    + "translate(normalize-space(@name), 'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')='GOT IT' "
                    + "or translate(normalize-space(@name), 'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')='CONTINUE' "
                    + "or translate(normalize-space(@name), 'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')='NEXT' "
                    + "or translate(normalize-space(@name), 'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')='LET’S GO' "
                    + "or translate(normalize-space(@name), 'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')=\"LET'S GO\" "
                    + "or translate(normalize-space(@name), 'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')='LET’S START' "
                    + "or translate(normalize-space(@name), 'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')=\"LET'S START\")]"
    );
    private static final By NOTIFICATION_PROMPT_SKIP = By.xpath(
            "//XCUIElementTypeButton[@visible='true' and @enabled='true' "
                    + "and translate(normalize-space(@name), "
                    + "'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')='MAYBE LATER']"
    );
    private static final By QUESTIONNAIRE_ANSWER = By.xpath(
            "(//XCUIElementTypeWebView//XCUIElementTypeButton[@visible='true' and @enabled='true' "
                    + "and string-length(normalize-space(@name)) > 0 "
                    + "and not(@name='Back') and not(@name='Close')] "
                    + "| //XCUIElementTypeWebView//XCUIElementTypeStaticText[@visible='true' and @enabled='true' "
                    + "and number(@y) >= 300 and string-length(normalize-space(@name)) > 0])[1]"
    );
    private static final By NATIVE_QUESTIONNAIRE_ANSWER = By.xpath(
            "(//XCUIElementTypeOther[(@name='StartQuestionnaireOneTapAnswerView' "
                    + "or @name='StartQuestionnaireCheckedView') and @visible='true']"
                    + "//XCUIElementTypeStaticText[@visible='true' and @enabled='true' "
                    + "and string-length(normalize-space(@name)) > 0])[1]"
    );
    private static final By SELECTED_NATIVE_QUESTIONNAIRE_ANSWER = By.xpath(
            "//XCUIElementTypeOther[@name='StartQuestionnaireCheckedView' and @visible='true']"
                    + "//XCUIElementTypeButton[@visible='true' and @value='1']"
    );

    public iOSOnboardingPageObject(RemoteWebDriver driver) {
        super(driver);
    }

    @Step("Reach the iOS notification prompt without granting or skipping permission")
    public void completeFreshJourneyToNotificationPermission() {
        preserveNotificationPermissionPrompt = true;
        try {
            if (!notificationPermissionPromptIsVisible()) {
                createWait(25).withMessage("Fresh iOS push journey opened neither Start, Main Journey nor the notification prompt")
                        .until(ignored -> !new iOSCoachFlowPageObject(driver).closeOptionalFeedbackSurveyIfPresent()
                                && (isElementVisible(START_BUTTON)
                                    || isFreshPushMainSelectionVisible() || notificationPermissionPromptIsVisible()));
                if (!isFreshPushMainSelectionVisible() && !notificationPermissionPromptIsVisible()) {
                    completeNewUserJourneyToPaywall(lib.Platform.getInstance().getOnboardingGoal());
                }
                createWait(25).withMessage("Fresh iOS push journey did not reach Main Journey or the notification prompt")
                        .until(ignored -> {
                            closePaywallsAndPopupsUntil(() -> notificationPermissionPromptIsVisible()
                                    || isFreshPushMainSelectionVisible());
                            return notificationPermissionPromptIsVisible() || isFreshPushMainSelectionVisible();
                        });
                if (isFreshPushMainSelectionVisible()) startRecommendedJourney();
            }
            createWait(20).withMessage("iOS notification prompt did not appear during fresh onboarding")
                    .until(ignored -> {
                        closePaywallsAndPopupsUntil(this::notificationPermissionPromptIsVisible);
                        return notificationPermissionPromptIsVisible();
                    });
        } finally {
            preserveNotificationPermissionPrompt = false;
        }
    }

    private void startRecommendedJourney() {
        IOSProgramSelectionPageObject selection = new IOSProgramSelectionPageObject(driver);
        String main = selection.showMyJourney();
        selection.acceptRecommendation(main);
        selection.selectOnly(java.util.Collections.emptyList());
        selection.openSummary();
        selection.start(main);
    }

    private boolean isFreshPushMainSelectionVisible() {
        return isElementVisible("id:SHOW MY JOURNEY") || isElementVisible("id:SOUNDS GOOD");
    }

    private boolean notificationPermissionPromptIsVisible() {
        return isElementVisible("id:REMIND ME TO PRACTICE")
                || isElementVisible("xpath://XCUIElementTypeStaticText[@name='Allow notifications to stay on track' and @visible='true']");
    }

    @Override
    @Step("Verify iOS fresh TestFlight Start screen")
    public void assertFreshStartIsDisplayed() {
        iOSCoachFlowPageObject coach = new iOSCoachFlowPageObject(driver);
        createWait(25).withMessage(
                "iOS is not on the fresh new-user Start screen. Reinstall The Coach from TestFlight before this test."
        ).until(ignored -> !coach.closeOptionalFeedbackSurveyIfPresent() && isElementVisible(START_BUTTON));
    }

    public boolean isGoalSelectionDisplayed() {
        return isElementVisible(GOAL_TITLE);
    }

    @Override
    @Step("Open iOS Start now")
    public void openStartFlow() {
        if (isElementVisible(GOAL_TITLE)
                || isPreQuestionnairePromptVisible()
                || questionnaireOrDestinationIsVisible()) {
            return;
        }
        waitForElementAndClick(START_BUTTON, "Cannot tap the first iOS Start now button", 20);
        createWait(20).withMessage("iOS Start now opened neither a goal nor a resumed onboarding destination")
                .until(ignored -> isElementVisible(GOAL_TITLE) || questionnaireOrDestinationIsVisible()
                        || isPreQuestionnairePromptVisible());
    }

    @Override
    @Step("Select iOS onboarding goal: {goal.displayName}")
    public void selectGoal(OnboardingGoal goal) {
        selectGoal(goal.getDisplayName());
    }

    @Step("Complete fresh iOS questionnaire for configured goal: {goal}")
    public void completeNewUserJourneyToPaywall(String goal) {
        assertFreshStartIsDisplayed();
        openStartFlow();
        selectGoal(goal);
        completeQuestionnaire();
    }

    @Step("Select configured iOS goal: {goal}")
    public void selectGoal(String goal) {
        if (!isElementVisible(GOAL_TITLE)) {
            closePreQuestionnairePrompts();
            completeAdditionalGoalsIfPresent();
            Assert.assertTrue(
                    "iOS resumed after goal selection, but questionnaire did not appear",
                    questionnaireOrDestinationIsVisible()
            );
            return;
        }
        String expected = goal.toUpperCase(Locale.US);
        String goalLocator = "xpath:(//XCUIElementTypeButton | //XCUIElementTypeStaticText)["
                + "@visible='true' and translate(normalize-space(@name), "
                + "'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')="
                + xpathLiteral(expected) + "]";
        waitForElementAndClick(
                goalLocator,
                "Cannot select iOS onboarding goal '" + goal + "'",
                20
        );

        createWait(30).until(webDriver ->
                isElementVisible(CONTINUE_BUTTON)
                        || questionnaireOrDestinationIsVisible()
                        || isPreQuestionnairePromptVisible()
        );
        closePreQuestionnairePrompts();
        completeAdditionalGoalsIfPresent();
    }

    @Step("Complete the two native iOS login goal questions for the configured fixture")
    public void completePostLoginGoalQuestions(String goal) {
        if (!isGoalSelectionDisplayed()) {
            if (isElementVisible(ADDITIONAL_GOALS_TITLE) || isUnexpectedPostLoginQuestionnaireVisible()) {
                throw new PostAuthQuestionnaireException("Unexpected or resumed questionnaire after OTP; "
                        + "ordinary login only answers the two native goal questions from their first screen");
            }
            return;
        }
        if (goal == null || goal.trim().isEmpty()) {
            throw new PostAuthQuestionnaireException("Configure an explicit fixture goal after OTP with "
                    + "coach.ios.postAuthGoal; no default answer is selected");
        }
        // selectGoal already handles the observed primary and additional-goals
        // screens, including the named Increase self confidence choice.
        selectGoal(goal);
        if (isGoalSelectionDisplayed() || isElementVisible(ADDITIONAL_GOALS_TITLE)
                || isUnexpectedPostLoginQuestionnaireVisible()) {
            throw new PostAuthQuestionnaireException("Unexpected questionnaire after the two login goals; "
                    + "full onboarding was not completed automatically");
        }
    }

    protected boolean isUnexpectedPostLoginQuestionnaireVisible() {
        return !driver.findElements(By.xpath("//XCUIElementTypeWebView[@visible='true']"
                + " | //XCUIElementTypeStaticText[@visible='true' and (starts-with(@name,'QUESTION ')"
                + " or starts-with(@name,'STEP '))]"
                + " | //XCUIElementTypeOther[@visible='true' and (@name='StartQuestionnaireOneTapAnswerView'"
                + " or @name='StartQuestionnaireCheckedView')]")).isEmpty();
    }

    @Override
    @Step("Complete iOS runtime questionnaire")
    public void completeQuestionnaire() {
        for (int actionNumber = 1; actionNumber <= MAX_QUESTIONNAIRE_ACTIONS; actionNumber++) {
            if (notificationPermissionPromptIsVisible() || isElementVisible(WORKBOOK_CLOSE)) return;
            if (acceptSystemAlertIfPresent()) {
                continue;
            }
            if (dismissProgramPickerIfPresent()) {
                continue;
            }
            if (isElementVisible(ADDITIONAL_GOALS_TITLE)) {
                completeAdditionalGoalsIfPresent();
                continue;
            }
            if (isPaywallVisible() || isElementVisible(TODAY_TAB) || isFreshPushMainSelectionVisible()
                    || isElementVisible(iOSCoachFlowPageObject.PARTNER_PROMO_TITLE)
                    || isElementVisible(iOSCoachFlowPageObject.CONTENT_PROMO_TITLE)) {
                return;
            }
            if (completeVariantQuestionnaireScreen()) continue;
            if (selectSatisfactionRatingIfPresent() || selectGraphicalClosenessAnswerIfPresent()) continue;
            if (selectKnownWebQuestionnaireAnswerIfPresent()) continue;

            WebElement action = firstDisplayedEnabled(NOTIFICATION_PROMPT_SKIP);
            if (action == null) {
                action = firstDisplayedEnabled(SEMANTIC_QUESTIONNAIRE_ACTION);
            }
            WebElement nativeAnswer = firstDisplayedEnabled(NATIVE_QUESTIONNAIRE_ANSWER);
            boolean continueNeedsAnswer = action != null
                    && "CONTINUE".equals(elementText(action).toUpperCase(Locale.US))
                    && nativeAnswer != null
                    && firstDisplayedEnabled(SELECTED_NATIVE_QUESTIONNAIRE_ANSWER) == null;
            if (action == null || continueNeedsAnswer) {
                action = nativeAnswer;
            }
            if (action == null) {
                action = firstDisplayedEnabled(QUESTIONNAIRE_ANSWER);
            }
            if (action == null) {
                createWait(15).withMessage("iOS questionnaire has no actionable answer or destination")
                        .until(ignored -> notificationPermissionPromptIsVisible()
                                || isElementVisible(WORKBOOK_CLOSE)
                                || isPaywallVisible() || isElementVisible(TODAY_TAB) || isFreshPushMainSelectionVisible()
                                || isElementVisible(iOSCoachFlowPageObject.PARTNER_PROMO_TITLE)
                                || isElementVisible(iOSCoachFlowPageObject.CONTENT_PROMO_TITLE)
                                || isElementVisible(GRAPHICAL_CLOSENESS_QUESTION)
                                || isElementVisible(SATISFACTION_QUESTION)
                                || firstDisplayedEnabled(SEMANTIC_QUESTIONNAIRE_ACTION) != null
                                || firstDisplayedEnabled(NOTIFICATION_PROMPT_SKIP) != null
                                || firstDisplayedEnabled(NATIVE_QUESTIONNAIRE_ANSWER) != null
                                || firstDisplayedEnabled(QUESTIONNAIRE_ANSWER) != null);
                continue;
            }
            Assert.assertNotNull(
                    "iOS questionnaire is blocked at action " + actionNumber
                            + ". No semantic action or selectable WebView answer is exposed.",
                    action
            );
            String beforeAnswer = safePageSource();
            if (requiresCoordinateTap(action)) {
                tapElementCenterAndWaitForStateChange(action, 8);
            } else {
                clickAndWaitForStateChange(action, 8);
            }
            Assert.assertFalse("The selected questionnaire answer did not change the screen; inspect its semantic locator",
                    beforeAnswer.equals(safePageSource()));
        }

        Assert.fail(
                "iOS questionnaire exceeded " + MAX_QUESTIONNAIRE_ACTIONS
                        + " actions without reaching a paywall or Today"
        );
    }

    /** Optional variant-specific screen; the default questionnaire flow is unchanged. */
    protected boolean completeVariantQuestionnaireScreen() { return false; }

    protected String preferredWebRatingAnswer() { return "1"; }
    protected String preferredWebBinaryAnswer() { return "No"; }
    protected String preferredWebMultiChoiceAnswer() { return null; }

    /** Recognized survey widgets only; native goals and unrelated web forms retain their own contracts. */
    protected boolean selectKnownWebQuestionnaireAnswerIfPresent() {
        if (firstDisplayedEnabled(By.xpath(WEB_SCALE)) != null) {
            String rating = preferredWebRatingAnswer();
            Assert.assertTrue("The configured web rating must be between 1 and 5", rating.matches("[1-5]"));
            String completeScale = WEB_SCALE;
            for (int digit = 1; digit <= 5; digit++) {
                completeScale += "[.//XCUIElementTypeStaticText[@name='" + digit
                        + "' and @visible='true' and @enabled='true']]";
            }
            WebElement answer = waitForElementPresent("xpath:" + completeScale
                            + "//XCUIElementTypeStaticText[@name=" + Quotes.escape(rating)
                            + " and @visible='true' and @enabled='true']",
                    "The observed rating scale does not expose all five numeric answers", 10);
            WebElement question = firstDisplayedEnabled(By.xpath(WEB_SCALE + WEB_HEADER
                    + "[@name!='Rate from 1 to 5:']"));
            Assert.assertNotNull("The rating scale has no observable question heading", question);
            answerAndRequireNewWebHeading(answer, question.getAttribute("name"));
            return true;
        }
        WebElement multiChoice = firstDisplayedEnabled(By.xpath(WEB_MULTI_CHOICE));
        if (multiChoice != null) {
            String preferred = preferredWebMultiChoiceAnswer();
            String selected = WEB_MULTI_CHOICE
                    + "//XCUIElementTypeSwitch[@visible='true' and (@value='1' or @value='true')]"
                    + (preferred == null ? "" : "[@name=" + Quotes.escape(preferred) + "]");
            String footer = "xpath:" + WEB_MULTI_CHOICE
                    + "//XCUIElementTypeButton[@name='CONTINUE' and @visible='true']";
            if (isElementVisible("xpath:" + selected)) {
                waitForElementEnabled(footer, "Continue did not become available after choosing a web answer", 10);
                return false;
            }
            waitForElementPresent(footer,
                    "The observed multiple-choice question has no Continue control", 10);
            WebElement answer = createWait(10).withMessage("No complete answer is visible above the quiz footer")
                    .until(ignored -> {
                        WebElement currentView = firstDisplayedEnabled(By.xpath(WEB_MULTI_CHOICE));
                        if (currentView == null) return null;
                        for (WebElement currentFooter : driver.findElements(getLocatorByString(footer))) {
                            try {
                                if (currentFooter.isDisplayed()) return firstWebOptionAboveFooter(
                                        currentView.getRect(), currentFooter.getRect(), preferred);
                            } catch (StaleElementReferenceException rerendered) {
                                // Read the current WebView and fixed footer again on the next poll.
                            }
                        }
                        return null;
                    });
            String name = answer.getAttribute("name");
            Assert.assertTrue("The multiple-choice answer has no accessible name", name != null && !name.trim().isEmpty());
            tapElementCenterAndWaitForStateChange(answer, 8);
            waitForElementVisible("xpath:" + WEB_MULTI_CHOICE + "//XCUIElementTypeSwitch[@name="
                            + Quotes.escape(name) + " and @visible='true' and (@value='1' or @value='true')]",
                    "The chosen web answer was not selected; Continue was not submitted", 10);
            return true;
        }
        if (firstDisplayedEnabled(By.xpath(WEB_STATEMENT)) == null) return false;
        createWait(10).withMessage("The statement question must expose both No and Yes")
                .until(ignored -> firstDisplayedEnabled(By.xpath(WEB_STATEMENT
                        + "//XCUIElementTypeStaticText[@name='No']")) != null
                        && firstDisplayedEnabled(By.xpath(WEB_STATEMENT
                        + "//XCUIElementTypeStaticText[@name='Yes']")) != null);
        WebElement statement = firstDisplayedEnabled(By.xpath(WEB_STATEMENT + WEB_HEADER));
        Assert.assertNotNull("The binary question has no observable statement heading", statement);
        String binaryAnswer = preferredWebBinaryAnswer();
        Assert.assertTrue("The configured binary answer must be No or Yes", "No".equals(binaryAnswer) || "Yes".equals(binaryAnswer));
        WebElement answer = firstDisplayedEnabled(By.xpath(WEB_STATEMENT
                + "//XCUIElementTypeStaticText[@name=" + Quotes.escape(binaryAnswer) + "]"));
        answerAndRequireNewWebHeading(answer, statement.getAttribute("name"));
        return true;
    }

    private WebElement firstWebOptionAboveFooter(Rectangle webView, Rectangle footer, String preferred) {
        int bottom = Math.min(webView.y + webView.height, footer.y);
        for (WebElement option : driver.findElements(By.xpath(WEB_MULTI_CHOICE
                + "//XCUIElementTypeSwitch[@visible='true' and @enabled='true']"))) {
            try {
                if (!option.isDisplayed() || !isElementEnabled(option)) continue;
                if (preferred != null && !preferred.equals(option.getAttribute("name"))) continue;
                Rectangle bounds = option.getRect();
                if (bounds.width > 0 && bounds.height > 0 && bounds.y >= webView.y
                        && bounds.y + bounds.height <= bottom && bounds.x >= webView.x
                        && bounds.x + bounds.width <= webView.x + webView.width) return option;
            } catch (StaleElementReferenceException rerendered) {
                // Reacquire the option in the existing explicit wait.
            }
        }
        return null;
    }

    private void answerAndRequireNewWebHeading(WebElement answer, String previousHeading) {
        Assert.assertTrue("The survey question has no accessible heading", previousHeading != null && !previousHeading.isEmpty());
        tapElementCenterAndWaitForStateChange(answer, 8);
        waitForElementNotVisible("xpath:" + WEB_VIEW + WEB_HEADER + "[@name=" + Quotes.escape(previousHeading) + "]",
                "The selected web answer did not advance to another question", 12);
    }

    @Step("Choose the first visual answer in the iOS closeness questionnaire")
    public boolean selectGraphicalClosenessAnswerIfPresent() {
        if (!isElementVisible(GRAPHICAL_CLOSENESS_QUESTION)) return false;
        WebElement heading = firstDisplayedEnabled(By.xpath(
                "//XCUIElementTypeWebView//XCUIElementTypeOther[@visible='true' "
                        + "and @name='How close do you currently feel to your partner?' "
                        + "and contains(@traits,'Header')]"));
        Assert.assertNotNull("The visual question has no stable heading anchor", heading);
        Rectangle bounds = heading.getRect();
        // This TestFlight WebView exposes neither the seven picture answers nor a
        // web context. The observed first answer is 60 pt below the heading box.
        // Keep this fallback limited to this exact question and require transition.
        Map<String,Object> tap = new HashMap<>();
        tap.put("x", bounds.x + bounds.width / 2);
        tap.put("y", bounds.y + bounds.height + 60);
        Assert.assertTrue("Visual answer lies outside the portrait viewport",
                bounds.width > 0 && bounds.y + bounds.height + 60 < driver.manage().window().getSize().height);
        ((JavascriptExecutor) driver).executeScript("mobile: tap", tap);
        waitForElementNotPresent(GRAPHICAL_CLOSENESS_QUESTION,
                "The graphical closeness answer did not advance the questionnaire", 12);
        io.qameta.allure.Allure.addAttachment("Graphical closeness question answered",
                "The exact visual question was observed, its anchored first answer was tapped, and the question disappeared.");
        return true;
    }

    public static String satisfactionRatingAnswerLocator() {
        return "xpath://XCUIElementTypeWebView[.//XCUIElementTypeStaticText"
                + "[@name='How satisfied are you with your intimate life?']"
                + " and .//XCUIElementTypeStaticText[@name='Rate from 1 to 5:']]"
                + "//XCUIElementTypeStaticText[@name='1' and @visible='true' and @enabled='true']";
    }

    @Step("Answer the observed 1–5 satisfaction scale")
    public boolean selectSatisfactionRatingIfPresent() {
        if (!isElementVisible(SATISFACTION_QUESTION)) return false;
        WebElement answer = waitForElementPresent(satisfactionRatingAnswerLocator(),
                "The satisfaction scale does not expose its first numeric answer", 10);
        tapElementCenterAndWaitForStateChange(answer, 8);
        waitForElementNotPresent(SATISFACTION_QUESTION, "The numeric rating did not advance the questionnaire", 12);
        io.qameta.allure.Allure.addAttachment("Numeric satisfaction question answered",
                "The observed 1–5 question advanced after selecting its visible numeric answer, without a vertical coordinate filter.");
        return true;
    }

    @Override
    @Step("Close iOS onboarding paywalls and optional popups")
    public int closePaywallsAndPopups() {
        return closePaywallsAndPopupsUntil(() -> false);
    }

    @Override
    protected int finishNewUserJourneyToToday() {
        if (!"com.vamapps.The-Coach".equals(lib.Platform.getInstance().getIOSBundleId())) {
            return super.finishNewUserJourneyToToday();
        }
        int closed = new IOSEmailReleasePageObject(driver, "en", this).finishNewUserOnboarding();
        waitForToday();
        return closed;
    }

    @Step("Close paywalls without consuming the first product onboarding slide")
    public int closePaywallsBeforeSlides(String firstSlideHeader) {
        String firstSlide = "id:" + firstSlideHeader;
        boolean nativeJourney = "com.vamapps.The-Coach".equals(lib.Platform.getInstance().getIOSBundleId());
        int closed = closePaywallsAndPopupsUntil(() -> isElementVisible(firstSlide)
                || (nativeJourney && isFreshPushMainSelectionVisible() && !isPaywallVisible()));
        if (nativeJourney && !isElementVisible(firstSlide) && isFreshPushMainSelectionVisible() && !isPaywallVisible()) {
            startRecommendedJourney();
            closed += closePaywallsAndPopupsUntil(() -> isElementVisible(firstSlide));
        }
        waitForElementPresent("id:" + firstSlideHeader,
                "Product onboarding did not appear; verify first-visit state and active configuration", 30);
        return closed;
    }

    @Step("Close optional paywalls while preserving any reappearing product slide")
    public int closePaywallsWithoutConsumingSlides(String[] slideHeaders) {
        return closePaywallsAndPopupsUntil(() -> {
            for (String header : slideHeaders) {
                if (isElementVisible("id:" + header)) return true;
            }
            return false;
        });
    }

    int closePaywallsBeforePartnerOffer() {
        return closePaywallsAndPopupsUntil(() -> false, true);
    }

    int closePaywallsAndPopupsUntil(BooleanSupplier destinationVisible) {
        return closePaywallsAndPopupsUntil(destinationVisible, false);
    }

    private int closePaywallsAndPopupsUntil(BooleanSupplier destinationVisible, boolean preservePartnerOffer) {
        int paywallsClosed = 0;
        for (int attempt = 0; attempt < MAX_TRANSIENT_SCREENS; attempt++) {
            if (destinationVisible.getAsBoolean()
                    || (preservePartnerOffer && isElementVisible(iOSCoachFlowPageObject.PARTNER_PROMO_TITLE))) {
                return paywallsClosed;
            }
            if (acceptSystemAlertIfPresent()) {
                continue;
            }
            if (new iOSCoachFlowPageObject(driver).closeOptionalFeedbackSurveyIfPresent()) continue;
            if (dismissOptionalEmailWarningIfPresent()) continue;
            if (notificationPermissionPromptIsVisible()) {
                new iOSCoachFlowPageObject(driver).closeNotificationPromptIfPresent();
                continue;
            }
            if (isElementVisible(WORKBOOK_CLOSE)) {
                new iOSCoachFlowPageObject(driver).closePdfGuideUpsellIfPresent();
                continue;
            }
            if (isElementVisible(iOSCoachFlowPageObject.PARTNER_PROMO_TITLE)) {
                // The offer can appear after the stop check at the start of this iteration.
                if (preservePartnerOffer) return paywallsClosed;
                new iOSCoachFlowPageObject(driver).closePartnerPromoIfPresent();
                continue;
            }
            if (isElementVisible(iOSCoachFlowPageObject.CONTENT_PROMO_TITLE)) {
                new iOSCoachFlowPageObject(driver).closeContentPromoIfPresent();
                continue;
            }
            if (dismissProgramPickerIfPresent()) {
                continue;
            }

            if (isPaywallVisible()) {
                WebElement close = firstDisplayedEnabled(By.xpath(
                        "//XCUIElementTypeButton[@visible='true' and @enabled='true' and ("
                                + "@name='subscription_close' or @name='CloseRoundBlack' "
                                + "or @name='navBarRoundClose' or @name='ic outline close' "
                                + "or @name='ic_outline_close' "
                                + "or @name='SpecialOfferClose' "
                                + "or @name='Close' or @label='Close')]"
                ));
                Assert.assertNotNull(
                        "iOS subscription paywall is displayed without an accessible close control",
                        close
                );
                String before = safePageSource();
                close.click();
                waitForSourceToChange(before, 12);
                Assert.assertFalse(
                        "iOS paywall close did not dismiss or advance the paywall",
                        before.equals(safePageSource()) && isPaywallVisible()
                );
                paywallsClosed++;
                continue;
            }

            WebElement optionalClose = firstDisplayedEnabled(By.xpath(
                    "//XCUIElementTypeButton[@visible='true' and @enabled='true' and ("
                            + "@name='push_permission_close' or @name='connect_email_later' "
                            + "or @name='CloseRoundBlack' or @name='ic outline close' "
                            + "or translate(normalize-space(@name), 'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')='LATER' "
                            + "or translate(normalize-space(@name), 'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')='NOT NOW' "
                            + "or translate(normalize-space(@name), 'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')='MAYBE LATER' "
                            + "or translate(normalize-space(@name), 'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')='SKIP' "
                            + "or translate(normalize-space(@name), 'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')='GOT IT' "
                            + "or translate(normalize-space(@name), 'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')='LET’S START' "
                            + "or translate(normalize-space(@name), 'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')=\"LET'S START\" "
                            + "or translate(normalize-space(@name), 'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')='ALLOW' "
                            + "or translate(normalize-space(@name), 'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')='REMIND ME TO PRACTICE' "
                            + "or translate(normalize-space(@name), 'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')='OK')]"
            ));
            if (optionalClose != null) {
                clickAndWaitForStateChange(optionalClose, 8);
                continue;
            }

            if (isElementVisible(TODAY_TAB)) {
                return paywallsClosed;
            }
            break;
        }
        return paywallsClosed;
    }

    @Override
    @Step("Wait for iOS Today")
    public void waitForToday() {
        waitForTodayOr(() -> false);
    }

    void waitForTodayOr(BooleanSupplier otherDestination) {
        createWait(30).withMessage("iOS Today tab did not open after onboarding").until(webDriver -> {
            if (otherDestination.getAsBoolean()) return true;
            if (new iOSCoachFlowPageObject(driver).closeOptionalFeedbackSurveyIfPresent()) return false;
            if (dismissOptionalEmailWarningIfPresent()) return false;
            new iOSCoachFlowPageObject(driver).closeContentPromoIfPresent();
            new iOSCoachFlowPageObject(driver).closePartnerPromoIfPresent();
            WebElement notificationClose = firstDisplayedEnabled(By.xpath(
                    "//XCUIElementTypeStaticText[@name='Allow notifications to stay on track' and @visible='true']"
                            + "/../XCUIElementTypeButton[1]"));
            if (notificationClose != null) {
                notificationClose.click();
                return false;
            }
            new iOSProgramSelectorPageObject(driver).dismissSelectorIfOpen();
            return isElementVisible(TODAY_TAB);
        });
    }

    @Step("Acknowledge the optional email warning during fixture setup")
    public boolean dismissOptionalEmailWarningIfPresent() {
        if (!isElementVisible(EMAIL_SKIP_WARNING)
                || !isElementVisible("id:Enter my email")
                || !isElementVisible("id:Continue without email")) return false;
        waitForElementAndClick("id:Continue without email", "Cannot acknowledge the optional email warning", 5);
        waitForElementNotPresent(EMAIL_SKIP_WARNING, "Optional email warning did not close", 10);
        return true;
    }

    private boolean questionnaireOrDestinationIsVisible() {
        return notificationPermissionPromptIsVisible()
                || isElementVisible(WORKBOOK_CLOSE)
                || isPaywallVisible()
                || isElementVisible(iOSCoachFlowPageObject.PARTNER_PROMO_TITLE)
                || isElementVisible(iOSCoachFlowPageObject.CONTENT_PROMO_TITLE)
                || isElementVisible(TODAY_TAB)
                || isFreshPushMainSelectionVisible()
                || isProgramPickerVisible()
                || !driver.findElements(By.xpath("//XCUIElementTypeWebView[@visible='true']")).isEmpty()
                || !driver.findElements(By.xpath(
                        "//XCUIElementTypeStaticText[starts-with(@name,'QUESTION ') "
                                + "or starts-with(@name,'STEP ')]"
                )).isEmpty()
                || !driver.findElements(SEMANTIC_QUESTIONNAIRE_ACTION).isEmpty();
    }

    private boolean isPreQuestionnairePromptVisible() {
        return !driver.findElements(By.xpath(
                "//XCUIElementTypeButton[@visible='true' and ("
                        + "@name='REMIND ME TO PRACTICE' or @name='MAYBE LATER')]"
        )).isEmpty();
    }

    private void closePreQuestionnairePrompts() {
        for (int attempt = 0; attempt < 6; attempt++) {
            if (preserveNotificationPermissionPrompt && notificationPermissionPromptIsVisible()) return;
            if (acceptSystemAlertIfPresent()) {
                continue;
            }
            WebElement skipNotifications = firstDisplayedEnabled(NOTIFICATION_PROMPT_SKIP);
            if (skipNotifications == null) {
                break;
            }
            clickAndWaitForStateChange(skipNotifications, 8);
        }
        acceptPendingSystemAlerts();
        if (!questionnaireOrDestinationIsVisible() && !isElementVisible(CONTINUE_BUTTON)) {
            createWait(30).until(webDriver ->
                    questionnaireOrDestinationIsVisible() || isElementVisible(CONTINUE_BUTTON)
            );
        }
    }

    private void completeAdditionalGoalsIfPresent() {
        if (!isElementVisible(ADDITIONAL_GOALS_TITLE)) {
            return;
        }
        acceptPendingSystemAlerts();
        WebElement continueButton = waitForElementPresent(
                CONTINUE_BUTTON,
                "iOS additional-goals Continue button is not displayed",
                5
        );
        if (!isElementEnabled(continueButton)
                || isElementVisible(ADDITIONAL_GOALS_TITLE)) {
            WebElement secondaryGoal = firstDisplayedEnabled(By.xpath(
                    "//XCUIElementTypeOther[@name='StartQuestionnaireCheckedView' and @visible='true']"
                            + "//XCUIElementTypeStaticText[@visible='true' and @enabled='true' and "
                            + "translate(normalize-space(@name), "
                            + "'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')="
                            + "'INCREASE SELF CONFIDENCE']"
            ));
            Assert.assertNotNull(
                    "iOS requires an additional goal, but Increase self confidence is not exposed",
                    secondaryGoal
            );
            tapElementCenterAndWaitForStateChange(secondaryGoal, 8);
            if (!lib.Platform.getInstance().getIOSBundleId().endsWith("The-Coach-for-her")) {
                Assert.assertNotNull(
                        "iOS additional goal tap did not select Increase self confidence",
                        firstDisplayedEnabled(By.xpath(
                                "//XCUIElementTypeOther[@name='StartQuestionnaireCheckedView' and @visible='true' "
                                        + "and .//XCUIElementTypeStaticText[@name='INCREASE SELF CONFIDENCE']]"
                                        + "//XCUIElementTypeButton[@visible='true' and @value='1']"
                        ))
                );
            } else {
                // For Her exposes only the answer text; Continue and the next
                // screen provide the observable confirmation of the choice.
                Assert.assertTrue("Continue remains disabled after selecting the additional goal",
                        isElementEnabled(waitForElementPresent(CONTINUE_BUTTON,
                                "Additional-goals Continue is absent", 5)));
            }
        }

        continueButton = waitForElementPresent(
                CONTINUE_BUTTON,
                "Cannot continue from iOS additional-goals screen",
                15
        );
        tapElementCenterAndWaitForStateChange(continueButton, 12);
        waitForElementNotVisible(ADDITIONAL_GOALS_TITLE, "Additional goals did not advance", 15);
        createWait(30).until(webDriver -> questionnaireOrDestinationIsVisible());
    }

    boolean isPaywallVisible() {
        return isElementVisible(PAYWALL_MARKER)
                || isElementVisible("id:subscription_error_illustration")
                || isElementVisible(PAYWALL_MARKER_FALLBACK)
                || isElementVisible(SPECIAL_OFFER_CLOSE)
                || (isElementVisible(TESTFLIGHT_PAYWALL_CLOSE)
                && isElementVisible(TESTFLIGHT_PAYWALL_RESTORE));
    }

    private boolean isProgramPickerVisible() {
        return firstDisplayedEnabled(PROGRAM_PICKER_CARD) != null;
    }

    private boolean dismissProgramPickerIfPresent() {
        WebElement firstCard = firstDisplayedEnabled(PROGRAM_PICKER_CARD);
        if (firstCard == null) {
            return false;
        }
        Rectangle card = firstCard.getRect();
        Map<String, Object> drag = new HashMap<>();
        int centerX = card.getX() + card.getWidth() / 2;
        int sheetTop = Math.max(1, card.getY() - 12);
        int screenBottom = driver.manage().window().getSize().getHeight() - 20;
        drag.put("duration", 0.5);
        drag.put("fromX", centerX);
        drag.put("fromY", sheetTop);
        drag.put("toX", centerX);
        drag.put("toY", screenBottom);
        ((JavascriptExecutor) driver).executeScript("mobile: dragFromToForDuration", drag);
        try {
            createWait(8).until(webDriver -> !isProgramPickerVisible());
        } catch (Exception ignored) {
            Map<String, Object> outsideTap = new HashMap<>();
            outsideTap.put("x", Math.max(1, card.getX() + 10));
            outsideTap.put("y", Math.max(20, card.getY() - 50));
            ((JavascriptExecutor) driver).executeScript("mobile: tap", outsideTap);
            createWait(8).until(webDriver -> !isProgramPickerVisible());
        }
        return true;
    }

    private boolean acceptSystemAlertIfPresent() {
        try {
            Alert alert = driver.switchTo().alert();
            alert.accept();
            return true;
        } catch (NoAlertPresentException ignored) {
            return false;
        } catch (Exception ignored) {
            return false;
        }
    }

    private void acceptPendingSystemAlerts() {
        for (int attempt = 0; attempt < 4; attempt++) {
            if (!acceptSystemAlertIfPresent()) {
                return;
            }
            try {
                Thread.sleep(750L);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    private boolean requiresCoordinateTap(WebElement element) {
        if (element == null) {
            return false;
        }
        try {
            return !element.findElements(By.xpath(
                    "ancestor::XCUIElementTypeOther[@name='StartQuestionnaireOneTapAnswerView' "
                            + "or @name='StartQuestionnaireCheckedView'] "
                            + "| ancestor::XCUIElementTypeWebView"
            )).isEmpty();
        } catch (StaleElementReferenceException ignored) {
            return false;
        }
    }

    protected void tapElementCenterAndWaitForStateChange(WebElement element, long timeoutInSeconds) {
        String sourceBeforeTap = safePageSource();
        Rectangle rectangle = element.getRect();
        Map<String, Object> tap = new HashMap<>();
        tap.put("x", rectangle.getX() + rectangle.getWidth() / 2);
        tap.put("y", rectangle.getY() + rectangle.getHeight() / 2);
        ((JavascriptExecutor) driver).executeScript("mobile: tap", tap);
        waitForSourceToChange(sourceBeforeTap, timeoutInSeconds);
    }

    private WebElement firstDisplayedEnabled(By locator) {
        List<WebElement> candidates = driver.findElements(locator);
        for (WebElement candidate : candidates) {
            try {
                if (candidate.isDisplayed() && isElementEnabled(candidate)) {
                    return candidate;
                }
            } catch (StaleElementReferenceException ignored) {
                // The runtime questionnaire can rerender between polls.
            }
        }
        return null;
    }

    private void waitForSourceToChange(final String previousSource, long timeoutInSeconds) {
        try {
            createWait(timeoutInSeconds).until(webDriver -> !previousSource.equals(safePageSource()));
        } catch (Exception ignored) {
            // The assertion after the wait distinguishes a genuine stuck close.
        }
    }

    private String xpathLiteral(String value) {
        if (!value.contains("'")) {
            return "'" + value + "'";
        }
        return "\"" + value + "\"";
    }
}
