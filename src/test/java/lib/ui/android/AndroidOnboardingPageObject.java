package lib.ui.android;

import io.appium.java_client.InteractsWithApps;
import io.qameta.allure.Step;
import lib.Platform;
import lib.PostAuthQuestionnaireException;
import lib.ui.OnboardingGoal;
import lib.ui.OnboardingPageObject;
import org.junit.Assert;
import org.openqa.selenium.By;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.remote.RemoteWebElement;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;

public class AndroidOnboardingPageObject extends OnboardingPageObject {
    private static final String APP_PACKAGE = Platform.getInstance().getAndroidAppPackage();
    private static final String ID_PREFIX = APP_PACKAGE + ":id/";

    private static final String START_BUTTON = "id:" + ID_PREFIX + "btnSignInAnonymous";
    private static final String GOAL_TITLE = "id:" + ID_PREFIX + "tvAcive";
    private static final String CONTINUE_BUTTON = "id:" + ID_PREFIX + "bContinue";
    private static final String QUESTION_NUMBER = "id:" + ID_PREFIX + "tvAnswerNum";
    private static final String PRIMARY_GOAL_TITLE = "xpath://android.widget.TextView[@resource-id='" + ID_PREFIX
            + "tvAcive' and contains(translate(@text,'abcdefghijklmnopqrstuvwxyz','ABCDEFGHIJKLMNOPQRSTUVWXYZ'),'WHAT DO YOU WANT TO')]";
    private static final String QUESTIONNAIRE_WEBVIEW =
            "xpath://android.webkit.WebView[.//android.widget.TextView[starts-with(@text,'STEP ')] "
                    + "or .//*[@resource-id='question'] or .//*[starts-with(@resource-id,'answer-')] "
                    + "or .//*[@text='SELECT YOUR AGE TO START'] "
                    + "or (.//*[@text='HOW OLD ARE YOU?'] "
                    + "and .//*[@text='Age: 18-29' or @content-desc='Age: 18-29'])]";
    private static final String PAYWALL_ROOT = "id:" + ID_PREFIX + "clPaywallContainer";
    private static final String PAYWALL_CLOSE = "id:" + ID_PREFIX + "btnClose";
    private static final String TODAY_TAB = "id:" + ID_PREFIX + "nav_graph_daily";
    private static final String JOURNEY_SELECTION = "xpath://*[@text="
            + org.openqa.selenium.support.ui.Quotes.escape(AndroidProgramSelectionPageObject.FIRST_INTERSTITIAL) + "]";
    private static final String WORKBOOK_UPSELL = "id:" + ID_PREFIX + "tvEworkbook";
    private static final By QUESTIONNAIRE_DESTINATION = By.xpath(
            "//*[@resource-id='" + ID_PREFIX + "clPaywallContainer'"
                    + " or @resource-id='" + ID_PREFIX + "tvEworkbook'"
                    + " or @resource-id='" + ID_PREFIX + "tvHeader'"
                    + " or @resource-id='" + ID_PREFIX + "nav_graph_daily'"
                    + " or (@text=" + org.openqa.selenium.support.ui.Quotes.escape(
                            AndroidProgramSelectionPageObject.FIRST_INTERSTITIAL)
                    + " and not(@displayed='false'))]");
    private static final String IMMERSIVE_HINT_TITLE = "id:com.android.systemui:id/immersive_cling_title";
    private static final String IMMERSIVE_HINT_CONFIRM = "id:com.android.systemui:id/ok";
    private static final By OPTIONAL_TRANSIENT_CLOSE = By.xpath(
            "//*[@enabled='true' and @clickable='true' and ("
                    + "@resource-id='" + ID_PREFIX + "ivClose' "
                    + "or @resource-id='" + ID_PREFIX + "ivButtonClose' "
                    + "or @resource-id='" + ID_PREFIX + "btnSkip' "
                    + "or @resource-id='com.android.permissioncontroller:id/permission_deny_button' "
                    + "or translate(normalize-space(@text), 'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')='LATER' "
                    + "or translate(normalize-space(@text), 'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')='NOT NOW' "
                    + "or translate(normalize-space(@text), 'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')='MAYBE LATER' "
                    + "or translate(normalize-space(@text), 'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')='SKIP')]"
    );

    private static final By SEMANTIC_QUESTIONNAIRE_ACTION = By.xpath(
            "//*[@enabled='true' and "
                    + "(translate(normalize-space(@text), 'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')='GOT IT' "
                    + "or translate(normalize-space(@text), 'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')='CONTINUE' "
                    + "or translate(normalize-space(@text), 'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')='NEXT' "
                    + "or translate(normalize-space(@text), 'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')='LET’S GO' "
                    + "or translate(normalize-space(@text), 'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')=\"LET'S GO\")]"
    );
    private static final By QUESTIONNAIRE_ANSWER = By.xpath(
            "(//android.webkit.WebView//android.view.View[starts-with(@resource-id,'answer-') "
                    + "and @enabled='true']"
                    + " | //android.webkit.WebView//android.widget.TextView[starts-with(@resource-id,'answer-') "
                    + "and @enabled='true']"
                    + " | //android.webkit.WebView//android.view.View["
                    + "count(android.widget.TextView)=1 and count(android.view.View)=1]"
                    + "/android.widget.TextView[string-length(normalize-space(@text)) > 0])[1]"
    );
    private static final By RELEASE_AGE_ANSWER = By.xpath(
            "//android.webkit.WebView[.//*[@text='SELECT YOUR AGE TO START' or @text='HOW OLD ARE YOU?']]"
                    + "//*[@enabled='true' and (@text='Age: 18-29' or @content-desc='Age: 18-29')]");
    private static final By FIRST_RELEASE_MULTI_CHOICE = By.xpath(
            "(//android.webkit.WebView//*[@enabled='true' and ("
                    + "starts-with(@text,'Experimenting with my ') or starts-with(@content-desc,'Experimenting with my ') "
                    + "or @text='New Positions' or @content-desc='New Positions' "
                    + "or @text='Unlocking Your Magnetism' or @content-desc='Unlocking Your Magnetism')])[1]");
    private static final By RELEASE_MULTI_CHOICE_QUESTION = By.xpath(
            "//android.webkit.WebView//*[@text='Would you like to explore any of these?' "
                    + "or contains(@text,'Anything else spark your interest') "
                    + "or contains(@text,'Are you also interested in the following topics')]");

    public AndroidOnboardingPageObject(RemoteWebDriver driver) {
        super(driver);
    }

    @Override
    @Step("Verify Android fresh Start screen")
    public void assertFreshStartIsDisplayed() {
        createWait(20).withMessage(
                "Android is not on the fresh new-user Start screen. Run with fullReset=true and noReset=false.")
                .until(ignored -> {
                    if (dismissOptionalNotificationPermissionIfPresent()) return false;
                    return isElementVisible(START_BUTTON);
                });
    }

    /** Samsung may show POST_NOTIFICATIONS before Welcome despite autoGrantPermissions. */
    protected boolean dismissOptionalNotificationPermissionIfPresent() {
        WebElement deny = null;
        String controller = null;
        for (String candidate : new String[]{"com.android.permissioncontroller:id/", "com.google.android.permissioncontroller:id/"}) {
            deny = firstDisplayedEnabled(By.id(candidate + "permission_deny_and_dont_ask_again_button"));
            if (deny == null) deny = firstDisplayedEnabled(By.id(candidate + "permission_deny_button"));
            if (deny != null) { controller = candidate; break; }
        }
        if (deny == null) return false;
        WebElement message = firstDisplayedEnabled(By.id(controller + "permission_message"));
        Assert.assertTrue("Unexpected Android permission prompt before Welcome",
                message != null && message.getText().toLowerCase(Locale.ROOT).contains("notification"));
        clickAndWaitForStateChange(deny, 8);
        return true;
    }

    @Override
    @Step("Open Android Start now")
    public void openStartFlow() {
        waitForElementAndClick(START_BUTTON, "Cannot tap the first Android Start now button", 20);
        waitForElementPresent(GOAL_TITLE, "Android onboarding goal screen did not open", 20);
    }

    @Override
    @Step("Select Android onboarding goal: {goal.displayName}")
    public void selectGoal(OnboardingGoal goal) {
        selectGoal(goal.getDisplayName());
    }

    @Override
    public void completeNewUserJourneyToPaywall(String goal) {
        assertFreshStartIsDisplayed();
        openStartFlow();
        selectGoal(goal);
        completeQuestionnaire();
    }

    @Override
    public int completeNewUserJourney(OnboardingGoal goal) {
        completeNewUserJourneyToPaywall(goal);
        return finishNewUserJourneyToToday();
    }

    /** Continuation belongs to a new-user/setup flow, never to ordinary returning-user login. */
    public int finishNewUserJourneyToToday() {
        return finishNewUserJourneyToToday(Collections.emptyList(), false);
    }

    public int finishNewUserJourneyToToday(List<String> secondary, boolean keepProgramTutorial) {
        return finishNewUserJourneyToToday(secondary, keepProgramTutorial, true);
    }

    /** Anonymous scenarios must never silently turn into linked-email fixtures. */
    public int finishAnonymousNewUserJourneyToToday(List<String> secondary, boolean keepProgramTutorial) {
        return finishNewUserJourneyToToday(secondary, keepProgramTutorial, false);
    }

    private int finishNewUserJourneyToToday(List<String> secondary, boolean keepProgramTutorial,
                                             boolean allowEmailRegistration) {
        int closed = closePaywallsAndPopupsUntil(() -> isJourneySelectionVisible()
                || isElementVisible(TODAY_TAB) || isRequiredEmailVisible());
        if (isJourneySelectionVisible()) {
            AndroidProgramSelectionPageObject selection = new AndroidProgramSelectionPageObject(driver);
            String main = selection.showMyJourney();
            selection.acceptRecommendation(main);
            if (secondary.isEmpty()) selection.skipAdditionalPrograms(main);
            else {
                selection.selectOnly(secondary);
                selection.openSummary();
            }
            if (keepProgramTutorial) selection.startDailyPlanKeepingTutorial(main, allowEmailRegistration);
            else selection.startDailyPlan(main, allowEmailRegistration);
        } else if (isRequiredEmailVisible()) {
            Assert.assertTrue("Anonymous fixture reached mandatory email; prepare an eligible anonymous cohort",
                    allowEmailRegistration);
            confirmNewUserEmail();
        }
        waitForToday();
        return closed;
    }

    protected void confirmNewUserEmail() {
        new AndroidNewUserEmailPageObject(driver).confirmNewMailbox();
    }

    public boolean isJourneySelectionVisible() {
        return isElementVisible(JOURNEY_SELECTION);
    }

    public boolean isWorkbookUpsellVisible() {
        return isElementVisible(WORKBOOK_UPSELL);
    }

    /** Explicit linked-account setup: preserve identity rather than registering a replacement email. */
    public void finishLinkedFixtureJourneyToToday(List<String> secondary) {
        finishLinkedFixtureJourneyToToday(secondary, false);
    }

    public void finishLinkedFixtureJourneyToToday(List<String> secondary, boolean keepProgramTutorial) {
        closePaywallsAndPopupsUntil(() -> isJourneySelectionVisible()
                || isRequiredEmailVisible() || isElementVisible(TODAY_TAB));
        if (isJourneySelectionVisible()) {
            AndroidProgramSelectionPageObject selection = new AndroidProgramSelectionPageObject(driver);
            String main = selection.showMyJourney();
            selection.acceptRecommendation(main);
            if (secondary.isEmpty()) selection.skipAdditionalPrograms(main);
            else {
                selection.selectOnly(secondary);
                selection.openSummary();
            }
            if (keepProgramTutorial) selection.startDailyPlanKeepingTutorial(main, false);
            else selection.startDailyPlan(main, false);
        }
        Assert.assertFalse("Linked fixture unexpectedly returned to mandatory email", isRequiredEmailVisible());
        waitForToday();
    }

    public boolean isRequiredEmailVisible() {
        return isElementVisible("xpath://*[@text=" + xpathLiteral(AndroidEmailEnforcementPageObject.FORM_TITLE) + "]");
    }

    /** Android returning-user login includes these two native goal questions, not the runtime questionnaire. */
    @Step("Answer the two expected Android post-login goal questions")
    public void completePostLoginGoalQuestions(String goal) {
        if (!isElementPresent(QUESTION_NUMBER)) {
            rejectUnexpectedLoginQuestionnaire();
            return;
        }
        if (!isElementPresent(PRIMARY_GOAL_TITLE) || isElementPresent(CONTINUE_BUTTON)) {
            throw new PostAuthQuestionnaireException(
                    "Unexpected Android questionnaire before the two post-login goal questions");
        }
        if (goal == null || goal.trim().isEmpty()) {
            throw new IllegalStateException("Android login goals require an explicit postAuth.questionnaire.goal "
                    + "or POST_AUTH_QUESTIONNAIRE_GOAL matching the fixture; no default goal is selected");
        }
        selectGoal(goal, false);
        waitForPostQuestionnaireDestination();
        rejectUnexpectedLoginQuestionnaire();
        closePaywallsAndPopups();
        waitForToday();
    }

    private void rejectUnexpectedLoginQuestionnaire() {
        if (isElementPresent(QUESTION_NUMBER) || isElementPresent(QUESTIONNAIRE_WEBVIEW)
                || isElementPresent(JOURNEY_SELECTION)) {
            throw new PostAuthQuestionnaireException(
                    "Unexpected Android questionnaire or journey selection after the two post-login goals; "
                            + "ordinary login must not complete full onboarding");
        }
    }

    /** Full mutating fixture preparation only; ordinary login uses the bounded goal handler above. */
    @Step("Prepare the explicitly approved Android post-auth questionnaire fixture")
    public void completePostAuthQuestionnaire() {
        completePostAuthQuestionnaire(false);
    }

    public void completePostAuthQuestionnaire(boolean keepProgramTutorial) {
        Platform.getInstance().validateAndroidPostAuthFixturePreparation();
        if (isElementPresent(QUESTION_NUMBER)) {
            if (isElementPresent(PRIMARY_GOAL_TITLE)) {
                // Do not choose the first available primary goal when the configured one is absent.
                selectGoal(Platform.getInstance().getPostAuthQuestionnaireGoal());
            }
            completeQuestionnaire();
            if (driver instanceof InteractsWithApps) {
                InteractsWithApps apps = (InteractsWithApps) driver;
                apps.terminateApp(APP_PACKAGE);
                apps.activateApp(APP_PACKAGE);
                waitForPostQuestionnaireDestination();
            }
        }
        finishLinkedFixtureJourneyToToday(Collections.emptyList(), keepProgramTutorial);
    }

    protected void waitForPostQuestionnaireDestination() {
        // System dialogs can own the accessibility window before the app's destination is visible.
        waitForFirstElementPresent(new String[]{PAYWALL_ROOT, WORKBOOK_UPSELL,
                        "id:" + ID_PREFIX + "tvHeader", TODAY_TAB, JOURNEY_SELECTION, IMMERSIVE_HINT_TITLE,
                        "id:com.android.permissioncontroller:id/permission_deny_button",
                        "id:com.google.android.permissioncontroller:id/permission_deny_button", QUESTIONNAIRE_WEBVIEW},
                "Android did not restore a post-questionnaire destination after relaunch", 30);
    }

    public void selectGoal(String goal) {
        selectGoal(goal, true);
    }

    protected void selectGoal(String goal, boolean allowSecondaryFallback) {
        Assert.assertNotNull("Configured Android goal is required", goal);
        // An existing linked account can resume after the goal questions,
        // directly at the optional workbook offer (observed on 1.40.21).
        if (questionnaireDestinationIsVisible()) return;
        String uppercaseGoal = goal.toUpperCase(Locale.US);
        String goalLocator = "xpath://android.widget.Button["
                + "translate(normalize-space(@text), 'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')="
                + xpathLiteral(uppercaseGoal) + "]";
        waitForElementAndClick(
                goalLocator,
                "Cannot select Android onboarding goal '" + goal + "'",
                20
        );

        WebElement continueButton = waitForElementPresent(
                CONTINUE_BUTTON,
                "Android additional-goals Continue button is not displayed",
                15
        );
        if (!isElementEnabled(continueButton)) {
            WebElement secondaryGoal = firstDisplayedEnabled(By.xpath(
                    "//android.widget.Button[translate(normalize-space(@text), "
                            + "'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')="
                            + "'INCREASE SELF CONFIDENCE' and @enabled='true']"
            ));
            if (secondaryGoal == null && allowSecondaryFallback) {
                secondaryGoal = firstDisplayedEnabled(By.xpath(
                    "//android.widget.Button[@clickable='true' and @enabled='true' "
                            + "and string-length(normalize-space(@text)) > 0 "
                            + "and translate(normalize-space(@text), "
                            + "'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')!='CONTINUE']"
                ));
            }
            Assert.assertNotNull(
                    "Android requires an additional goal, but the expected option is not exposed",
                    secondaryGoal
            );
            secondaryGoal.click();
        }

        waitForElementAndClick(
                CONTINUE_BUTTON,
                "Cannot continue from Android additional-goals screen",
                15
        );
        createWait(30).withMessage("Android questionnaire did not start after goal selection").until(ignored -> {
            if (dismissImmersiveHintIfPresent()) return false;
            return questionnaireDestinationIsVisible() || isElementPresent(QUESTION_NUMBER)
                    || isElementPresent(QUESTIONNAIRE_WEBVIEW);
        });
    }

    @Override
    @Step("Complete Android runtime questionnaire")
    public void completeQuestionnaire() {
        String reader = System.getProperty("coach.android.questionnaireReader",
                System.getProperty("coach.emailRelease.questionnaireReader", "")).trim();
        completeQuestionnaire(true, reader.isEmpty() ? null : Paths.get(reader).toAbsolutePath());
    }

    public void completeReleaseQuestionnaire(Path textReader) {
        completeQuestionnaire(true, textReader);
    }

    private void completeQuestionnaire(boolean release, Path textReader) {
        AndroidQuestionnaireTextReader reader = textReader == null ? null
                : new AndroidQuestionnaireTextReader(driver, textReader);
        for (int actionNumber = 1; actionNumber <= MAX_QUESTIONNAIRE_ACTIONS; actionNumber++) {
            if (questionnaireDestinationIsVisible()) {
                return;
            }

            WebElement multiChoice = release ? firstDisplayedEnabled(RELEASE_MULTI_CHOICE_QUESTION) : null;
            if (multiChoice != null) {
                String question = elementText(multiChoice);
                WebElement answer = firstDisplayedEnabled(FIRST_RELEASE_MULTI_CHOICE);
                Assert.assertNotNull("The release questionnaire multi-choice answer is not exposed", answer);
                // The WebView can expose the visible label without marking its row as clickable.
                driver.executeScript("mobile: clickGesture",
                        Collections.singletonMap("elementId", ((RemoteWebElement) answer).getId()));
                waitForElementAndClick("xpath://android.webkit.WebView//*[@clickable='true' "
                        + "and (@text='CONTINUE' or @text='Continue' or @content-desc='CONTINUE' "
                        + "or @content-desc='Continue')]", "The selected questionnaire answer did not enable Continue", 10);
                createWait(8).withMessage("The multi-choice question did not advance")
                        .until(ignored -> !question.equals(elementText(firstDisplayedEnabled(RELEASE_MULTI_CHOICE_QUESTION))));
                continue;
            }
            WebElement action = firstDisplayedEnabled(SEMANTIC_QUESTIONNAIRE_ACTION);
            if (action == null) {
                action = firstQuestionnaireAnswer();
            }
            if (action == null) {
                waitForQuestionnaireActionOrDestination(reader == null ? 20 : 3);
                if (questionnaireDestinationIsVisible()) {
                    return;
                }
                action = firstDisplayedEnabled(SEMANTIC_QUESTIONNAIRE_ACTION);
                if (action == null) {
                    action = firstQuestionnaireAnswer();
                }
            }
            if (action == null && reader != null && isElementVisible("xpath://android.webkit.WebView")) {
                String before = safePageSource();
                if (reader.tapQuestionnaireAction()) {
                    waitForQuestionnaireProgress(before, reader, 6);
                    continue;
                }
                waitForQuestionnaireActionOrDestination(14);
                if (questionnaireDestinationIsVisible()) return;
                action = firstDisplayedEnabled(SEMANTIC_QUESTIONNAIRE_ACTION);
                if (action == null) action = firstQuestionnaireAnswer();
                if (action == null && reader.tapQuestionnaireAction()) {
                    waitForQuestionnaireProgress(before, reader, 6);
                    continue;
                }
            }
            Assert.assertNotNull(
                    "Android questionnaire is blocked at action " + actionNumber
                            + ". No semantic action or selectable answer is exposed.",
                    action
            );
            // Some release WebView buttons expose a clickable accessibility node
            // but ignore UiAutomator's element click. Use the same touch gesture
            // as the reviewed multi-choice/reader paths and keep the explicit wait.
            String before = safePageSource();
            if (reader != null) reader.rememberQuestion();
            try {
                driver.executeScript("mobile: clickGesture",
                        Collections.singletonMap("elementId", ((RemoteWebElement) action).getId()));
            } catch (StaleElementReferenceException rerendered) {
                continue; // Reacquire the current action; the screenshot read can span a render.
            }
            waitForQuestionnaireProgress(before, reader, 8);
        }

        Assert.fail(
                "Android questionnaire exceeded " + MAX_QUESTIONNAIRE_ACTIONS
                        + " actions without reaching a paywall or Today"
        );
    }

    private boolean questionnaireDestinationIsVisible() {
        // Evaluate the same destinations in one hierarchy snapshot rather than
        // issuing five separate native searches on every questionnaire poll.
        return !driver.findElements(QUESTIONNAIRE_DESTINATION).isEmpty();
    }

    private WebElement firstQuestionnaireAnswer() {
        WebElement age = firstDisplayedEnabled(RELEASE_AGE_ANSWER);
        return age == null ? firstDisplayedEnabled(QUESTIONNAIRE_ANSWER) : age;
    }

    private void waitForQuestionnaireActionOrDestination(long timeoutInSeconds) {
        try {
            createWait(timeoutInSeconds).until(webDriver ->
                    questionnaireDestinationIsVisible()
                            || firstDisplayedEnabled(SEMANTIC_QUESTIONNAIRE_ACTION) != null
                            || firstQuestionnaireAnswer() != null
            );
        } catch (Exception ignored) {
            // The assertion in completeQuestionnaire reports the blocked state
            // after the bounded wait. This specifically covers the animated
            // "Analyzing the answers" transition before the paywall is ready.
        }
    }

    @Override
    @Step("Close Android onboarding paywalls and optional popups")
    public int closePaywallsAndPopups() {
        return closePaywallsAndPopupsUntil(() -> !isElementPresent(PAYWALL_ROOT)
                && !isElementPresent(WORKBOOK_UPSELL)
                && (isElementVisible(START_BUTTON) || isElementVisible("id:" + ID_PREFIX + "rvSettings")
                || isElementVisible("id:" + ID_PREFIX + "edtEmail")
                || isElementVisible("id:" + ID_PREFIX + "smsVerifyView")));
    }

    @Override
    public int closePaywallsBeforeSlides(String firstSlideHeader) {
        int closed = closePaywallsAndPopupsUntil(() -> isElementVisible(slideHeader(firstSlideHeader)));
        waitForElementVisible(slideHeader(firstSlideHeader),
                "Product onboarding did not appear; verify fresh first visit and active Android configuration", 30);
        return closed;
    }

    @Override
    public int closePaywallsWithoutConsumingSlides(String[] slideHeaders) {
        return closePaywallsAndPopupsUntil(() -> {
            for (String header : slideHeaders) if (isElementVisible(slideHeader(header))) return true;
            return false;
        });
    }

    private String slideHeader(String header) {
        return "xpath://*[@resource-id='" + ID_PREFIX + "viewPager']//*[@resource-id='"
                + ID_PREFIX + "tvHeader' and @text=" + xpathLiteral(header) + "]";
    }

    public int closePaywallsAndPopupsUntil(BooleanSupplier destinationVisible) {
        int paywallsClosed = 0;
        for (int attempt = 0; attempt < MAX_TRANSIENT_SCREENS; attempt++) {
            if (destinationVisible.getAsBoolean()) return paywallsClosed;
            if (dismissImmersiveHintIfPresent()) continue;
            if (isElementPresent("id:" + ID_PREFIX + "containerMain")) {
                new AndroidMyProgramsPageObject(driver).closeProgramSelector();
                continue;
            }
            WebElement paywallClose = firstDisplayedEnabled(By.id(ID_PREFIX + "btnClose"));
            boolean paywallVisible = isElementPresent(PAYWALL_ROOT) || paywallClose != null;
            if (paywallVisible) {
                boolean workbook = isElementPresent(WORKBOOK_UPSELL);
                Assert.assertNotNull(
                        "Android paywall is displayed without a semantic btnClose control",
                        paywallClose
                );
                // The app wires Close only after its product data has loaded.
                // Functional setup needs a ready offer, while missing billing remains an explicit failure.
                if (workbook) new AndroidCoachFlowPageObject(driver).assertPdfGuideUpsellIsDisplayed();
                else if (isElementPresent(PAYWALL_ROOT)) new AndroidSubscriptionPageObject(driver).assertPaywallIsDisplayed();
                paywallClose = firstDisplayedEnabled(By.id(ID_PREFIX + "btnClose"));
                Assert.assertNotNull("Loaded offer has no usable Close", paywallClose);
                String before = safePageSource();
                try {
                    driver.executeScript("mobile: clickGesture",
                            Collections.singletonMap("elementId", ((RemoteWebElement) paywallClose).getId()));
                } catch (StaleElementReferenceException ignored) {
                    // The offer may have closed or rerendered while taking the snapshot.
                    continue;
                }
                if (workbook) {
                    waitForElementNotVisible(WORKBOOK_UPSELL,
                            "Android workbook close did not dismiss the offer", 12);
                }
                waitForSourceToChange(before, 12);
                Assert.assertFalse(
                        "Android paywall close did not dismiss or advance the paywall. "
                                + "Back navigation is intentionally not used because it returns to onboarding.",
                        before.equals(safePageSource()) && isElementPresent(PAYWALL_ROOT)
                );
                paywallsClosed++;
                continue;
            }

            WebElement introduction = firstDisplayedEnabled(By.id(ID_PREFIX + "btnGotIt"));
            if (introduction != null && isElementPresent("id:" + ID_PREFIX + "tvHeader")) {
                clickAndWaitForStateChange(introduction, 8);
                continue;
            }

            WebElement optionalClose = firstDisplayedEnabled(OPTIONAL_TRANSIENT_CLOSE);
            if (optionalClose != null) {
                clickAndWaitForStateChange(optionalClose, 8);
                continue;
            }

            if (isElementPresent(TODAY_TAB)) {
                return paywallsClosed;
            }
            waitForNextOnboardingActionOrDestination(destinationVisible);
        }
        return paywallsClosed;
    }

    protected void waitForNextOnboardingActionOrDestination(BooleanSupplier destinationVisible) {
        createWait(10).withMessage("Android onboarding transition exposed no next action or destination")
                .until(ignored -> destinationVisible.getAsBoolean() || isElementPresent(TODAY_TAB)
                        || isElementVisible(IMMERSIVE_HINT_TITLE)
                        || firstDisplayedEnabled(By.id(ID_PREFIX + "btnClose")) != null
                        || (firstDisplayedEnabled(By.id(ID_PREFIX + "btnGotIt")) != null
                            && isElementPresent("id:" + ID_PREFIX + "tvHeader"))
                        || firstDisplayedEnabled(OPTIONAL_TRANSIENT_CLOSE) != null);
    }

    /** API-36 system hint can cover the app before its own close controls become accessible. */
    protected boolean dismissImmersiveHintIfPresent() {
        if (!isElementVisible(IMMERSIVE_HINT_TITLE)) return false;
        waitForElementAndClick(IMMERSIVE_HINT_CONFIRM, "Cannot dismiss Android full-screen system hint", 10);
        waitForElementNotVisible(IMMERSIVE_HINT_TITLE, "Android full-screen system hint did not close", 10);
        return true;
    }

    @Override
    @Step("Wait for Android Today")
    public void waitForToday() {
        waitForElementPresent(TODAY_TAB, "Android Today tab did not open after onboarding", 30);
    }

    protected WebElement firstDisplayedEnabled(By locator) {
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

    private void waitForQuestionnaireProgress(String previousSource,
                                              AndroidQuestionnaireTextReader reader, long timeoutInSeconds) {
        try {
            createWait(timeoutInSeconds).until(d -> questionnaireDestinationIsVisible()
                    || !previousSource.equals(safePageSource())
                    || (reader != null && reader.hasQuestionChanged()));
        } catch (Exception ignored) {
            // Retain the bounded outer loop for selected answers and transient OCR failures.
            // Its final assertion reports a questionnaire that genuinely cannot advance.
        }
    }

    private String xpathLiteral(String value) {
        if (!value.contains("'")) {
            return "'" + value + "'";
        }
        if (!value.contains("\"")) return "\"" + value + "\"";
        return "concat('" + value.replace("'", "',\"'\",'") + "')";
    }
}
