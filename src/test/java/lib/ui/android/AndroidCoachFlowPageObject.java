package lib.ui.android;

import io.appium.java_client.android.AndroidDriver;
import io.appium.java_client.android.nativekey.AndroidKey;
import io.appium.java_client.android.nativekey.KeyEvent;
import io.qameta.allure.Step;
import lib.Platform;
import lib.AccountVariantMismatchException;
import lib.CoreTestCase;
import lib.ui.CoachFlowPageObject;
import lib.ui.DailyPlanPageObject;
import lib.ui.factories.DailyPlanPageObjectFactory;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriverException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.By;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.remote.RemoteWebElement;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.junit.Assert;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Android navigation and authentication contract for The Coach 1.40.x.
 *
 * The OTP control is a custom Android view rather than an EditText. The
 * implementation therefore prefers Appium's mobile:type command and keeps a
 * native key-event fallback for emulators where the custom view does not
 * expose a writable value.
 */
public class AndroidCoachFlowPageObject extends CoachFlowPageObject {
    private String androidId(String name) { return "id:" + APP_PACKAGE + ":id/" + name; }
    private static String androidText(String text) {
        return "xpath://*[@text=" + xpathLiteral(text) + "]";
    }
    private static String xpathLiteral(String text) {
        if (text.contains("'")) return "\"" + text + "\"";
        return "'" + text + "'";
    }

    private void openProfileItem(String locator) {
        scrollSettingsToBottom();
        waitForElementAndClick(locator, "Profile action is unavailable", 10);
    }

    @Override public void openAccountSettingsFromProfile() {
        openProfileItem(PROFILE_ACCOUNT_SETTINGS_BUTTON);
        waitForElementVisible("xpath://android.webkit.WebView", "Account settings WebView is absent", 15);
        waitForElementVisible("xpath://*[contains(@text,'Please enter your email')]", "Account email form did not load", 25);
        waitForElementVisible("xpath://android.widget.EditText", "Account email field is absent", 10);
    }

    @Override public void openSupportFromProfile() {
        openProfileItem(PROFILE_SUPPORT_BUTTON);
        waitForElementVisible(androidId("tvHelp"), "Support heading is absent", 15);
        waitForElementVisible(androidText("Billing & Payments"), "Support categories are absent", 10);
    }

    @Override public void openFaqFromProfile() {
        openProfileItem(PROFILE_FAQ_BUTTON);
        String url=System.getProperty("coach.profile.faq.url");
        if(url!=null) {
            String text=System.getProperty("coach.profile.faq.text");
            Assert.assertTrue("Configure the reviewed FAQ text",text!=null&&!text.trim().isEmpty());
            new AndroidWebViewPageObject(driver).assertLoaded(url,text);
        } else {
            waitForElementVisible("xpath://android.webkit.WebView", "FAQ WebView is absent", 15);
            String question = APP_PACKAGE.endsWith(".forher") ? "How to use the app?" : "How do I use The Coach app?";
            waitForElementVisible(androidText(question), "FAQ content did not load", 25);
        }
    }

    @Override public void openTermsFromProfile() {
        openProfileItem(PROFILE_TERMS_BUTTON);
        waitForElementVisible("xpath://android.webkit.WebView", "Terms WebView is absent", 15);
        waitForElementVisible("xpath://*[contains(translate(@text,'abcdefghijklmnopqrstuvwxyz','ABCDEFGHIJKLMNOPQRSTUVWXYZ'),'TERMS OF') or contains(translate(@text,'abcdefghijklmnopqrstuvwxyz','ABCDEFGHIJKLMNOPQRSTUVWXYZ'),'PRIVACY POLICY')]",
                "Legal document content did not load", 25);
    }

    @Override public void closeProfileBrowser() {
        waitForElementAndClick(androidId("btnClose"), "Cannot close Profile WebView", 10);
        assertProfileScreenIsDisplayed();
    }

    @Override public void returnToProfileFromSubscreen() {
        if (isElementVisible(androidId("btnClose"))) closeProfileBrowser();
        else super.returnToProfileFromSubscreen();
    }

    @Override public void returnFromOtpFlowToStartScreen() {
        waitForElementAndClick(CLOSE_LOGIN_BUTTON, "Cannot leave Android OTP", 10);
        waitForFirstElementPresent(new String[]{LOGIN_EMAIL_INPUT,START_BUTTON,ONBOARDING_GOALS_TITLE},
                "OTP cancel did not return to an authentication entry screen",15);
        if(isElementVisible(LOGIN_EMAIL_INPUT)) returnFromLoginFlowToStartScreen();
        else {
            if(isElementVisible(ONBOARDING_GOALS_TITLE))
                leaveGoalEntryForWelcome();
            waitForStartScreen();
        }
    }

    private void leaveGoalEntryForWelcome() {
        final org.openqa.selenium.Rectangle[] previous={null};
        WebElement back=createWait(10).until(d -> {
            WebElement element=driver.findElement(By.id(APP_PACKAGE+":id/ivBackArrow"));
            org.openqa.selenium.Rectangle current=element.getRect();
            boolean stable=current.equals(previous[0]);previous[0]=current;
            return stable&&element.isDisplayed()?element:null;
        });
        Map<String,Object> gesture=new HashMap<String,Object>();
        gesture.put("elementId",((RemoteWebElement)back).getId());
        ((JavascriptExecutor)driver).executeScript("mobile: clickGesture",gesture);
        waitForElementNotVisible(ONBOARDING_GOALS_TITLE,"Goal-entry Back did not return to Welcome",10);
    }

    @Override public void cleanupForNextTest() {
        if (isElementPresent(ANDROID_POST_AUTH_QUESTIONNAIRE_MARKER)) {
            // Back only changes navigation; it does not verify that the authenticated user was signed out.
            // Let the existing state controller perform its configured, bounded app-local recovery.
            throw new IllegalStateException("Android questionnaire prevents verified logout; "
                    + "configure reinstall recovery with the test APK instead of accepting Welcome navigation");
        }
        ensureLoggedOutOnStartScreen();
    }

    @Override public void openMyWorkbookFromProfile() {
        openProfileItem(PROFILE_MY_WORKBOOK_BUTTON);
        waitForElementVisible(androidId("tvEworkbook"), "Workbook offer is absent: check no-PDF fixture", 15);
    }

    @Override public void assertPdfGuideUpsellIsDisplayed() {
        waitForElementVisible(androidId("tvEworkbook"), "PDF offer is absent", 15);
        waitForElementEnabled(androidId("btnClose"), "PDF close control is absent", 10);
        waitForElementNotVisible(androidId("pbLoading"),"PDF product details are still loading",20);
        WebElement price=waitForElementVisible(androidId("tvNewPrice"),"PDF price is absent",10);
        Assert.assertTrue("PDF price did not load",price.getText().matches(".*[0-9].*"));
        for(int n=0;n<5&&!isElementVisible(androidId("btnContinue"));n++) {
            Map<String,Object> scroll=new HashMap<String,Object>();
            scroll.put("elementId",((RemoteWebElement)driver.findElement(By.id(APP_PACKAGE+":id/scroll"))).getId());
            scroll.put("direction","down");scroll.put("percent",.7);
            ((JavascriptExecutor)driver).executeScript("mobile: scrollGesture",scroll);
        }
        waitForElementEnabled(androidId("btnContinue"), "PDF purchase control is absent", 10);
    }

    @Override public void closePdfGuideUpsell() {
        waitForElementAndClick(androidId("btnClose"), "Cannot close PDF offer", 10);
        waitForElementNotVisible(androidId("tvEworkbook"), "PDF offer did not close", 12);
    }

    private final String APP_PACKAGE = Platform.getInstance().getAndroidAppPackage();
    private final String ANDROID_POST_AUTH_QUESTIONNAIRE_MARKER =
            "id:" + APP_PACKAGE + ":id/tvAnswerNum";
    private static final String ANDROID_PERMISSION_DENY_BUTTON =
            "id:com.android.permissioncontroller:id/permission_deny_button";

    {
        TAB_TODAY = "id:" + APP_PACKAGE + ":id/nav_graph_daily";
        TAB_TODAY_SELECTED = "xpath://android.widget.FrameLayout[@resource-id='" + APP_PACKAGE + ":id/nav_graph_daily' and @selected='true']";
        TAB_EXPLORE = "id:" + APP_PACKAGE + ":id/nav_graph_explore";
        TAB_EXPLORE_SELECTED = "xpath://android.widget.FrameLayout[@resource-id='" + APP_PACKAGE + ":id/nav_graph_explore' and @selected='true']";
        TAB_SHOP = "id:" + APP_PACKAGE + ":id/nav_graph_shop";
        TAB_SHOP_SELECTED = "xpath://android.widget.FrameLayout[@resource-id='" + APP_PACKAGE + ":id/nav_graph_shop' and @selected='true']";
        SHOP_CONTENT_MARKER = "id:" + APP_PACKAGE + ":id/shop_screen";
        SHOP_CONTENT_FALLBACK = "id:" + APP_PACKAGE + ":id/nav_graph_shop";

        START_SCREEN_TITLE = "xpath://android.widget.TextView[@resource-id='" + APP_PACKAGE + ":id/tvTitle' and contains(@text,'FEEL THE NEW LEVEL')]";
        START_BUTTON = "id:" + APP_PACKAGE + ":id/btnSignInAnonymous";
        LOGIN_BUTTON = "id:" + APP_PACKAGE + ":id/btnLogin";
        LOGIN_SCREEN_TITLE = "xpath://android.widget.TextView[@resource-id='" + APP_PACKAGE + ":id/tvTitleText' and (contains(@text,'ENTER THE EMAIL') or @text='ENTER YOUR EMAIL TO SYNC YOUR PROGRESS AND SETTINGS')]";
        LOGIN_EMAIL_INPUT = "id:" + APP_PACKAGE + ":id/edtEmail";
        LOGIN_CONTINUE_BUTTON = "id:" + APP_PACKAGE + ":id/btnContinue";
        OTP_SCREEN_TITLE = "xpath://android.widget.TextView[@resource-id='" + APP_PACKAGE + ":id/tvTitleText' and @text='ENTER SECURITY CODE']";
        OTP_EMAIL_SENT_TEXT = "id:" + APP_PACKAGE + ":id/tvSubTitleText";
        OTP_RESEND_CODE_BUTTON = "id:" + APP_PACKAGE + ":id/tvResend";
        OTP_CODE_INPUT = "id:" + APP_PACKAGE + ":id/smsVerifyView";
        OTP_CONFIRMATION_TITLE = "id:" + APP_PACKAGE + ":id/tvConfirmText";
        OTP_CONFIRMATION_CLOSE_BUTTON = "id:" + APP_PACKAGE + ":id/btnClose";
        POST_AUTH_ONBOARDING_MARKER = TAB_EXPLORE;
        CLOSE_LOGIN_BUTTON = "id:" + APP_PACKAGE + ":id/btnNavigateUp";
        AUTHORIZED_DASHBOARD_MARKER = TAB_EXPLORE;
        LOGIN_ACCOUNT_VARIANT_ERROR =
                "xpath://android.widget.TextView["
                        + "contains(translate(@text,'abcdefghijklmnopqrstuvwxyz','ABCDEFGHIJKLMNOPQRSTUVWXYZ'),'REGULAR COACH APP')"
                        + " or contains(translate(@text,'abcdefghijklmnopqrstuvwxyz','ABCDEFGHIJKLMNOPQRSTUVWXYZ'),'COACH FOR HER APP')"
                        + " or contains(translate(@text,'abcdefghijklmnopqrstuvwxyz','ABCDEFGHIJKLMNOPQRSTUVWXYZ'),'ANOTHER COACH APP')"
                        + "]";
        LOGIN_VALIDATION_ERROR =
                "xpath://android.widget.TextView[not(@displayed='false') and ("
                        + "(@resource-id='" + APP_PACKAGE + ":id/tvEmailNotfoundError' and string-length(normalize-space(@text)) > 0)"
                        + " or contains(translate(@text,'abcdefghijklmnopqrstuvwxyz','ABCDEFGHIJKLMNOPQRSTUVWXYZ'),'VALID EMAIL')"
                        + " or contains(translate(@text,'abcdefghijklmnopqrstuvwxyz','ABCDEFGHIJKLMNOPQRSTUVWXYZ'),'EMAIL IS NOT'))]";

        PROFILE_BUTTON = "id:" + APP_PACKAGE + ":id/btnAction";
        PROFILE_BUTTON_FEMALE = null;
        PROFILE_BUTTON_LEGACY = null;
        PROFILE_SCREEN = "id:" + APP_PACKAGE + ":id/rvSettings";
        ANONYMOUS_PROFILE_MARKER =
                "xpath://android.widget.TextView[@resource-id='" + APP_PACKAGE + ":id/tvMainTitleStr' and contains(@text,'Connect your email')]";
        ANONYMOUS_PROFILE_CONNECT_BUTTON = "id:" + APP_PACKAGE + ":id/btnConnect";
        PROFILE_PROGRESS_EXERCISES = "id:" + APP_PACKAGE + ":id/tvExercisesText";
        PROFILE_PROGRESS_LESSONS = "id:" + APP_PACKAGE + ":id/tvLessonsText";
        PROFILE_PROGRESS_STREAK = "id:" + APP_PACKAGE + ":id/tvStreakText";
        PROFILE_PROGRAM_SETTINGS_TITLE =
                "xpath://android.widget.TextView[@text='Program settings']";
        PROFILE_PERSONALIZATION_BUTTON =
                "xpath://android.widget.TextView[@resource-id='" + APP_PACKAGE + ":id/tvTitle' and @text='Personalization']";
        PROFILE_ACCOUNT_SETTINGS_BUTTON =
                "xpath://android.widget.TextView[@resource-id='" + APP_PACKAGE + ":id/tvTitle' and @text='Account settings']";
        PROFILE_SUPPORT_BUTTON =
                "xpath://android.widget.TextView[@resource-id='" + APP_PACKAGE + ":id/tvTitle' and @text='Support']";
        PROFILE_MY_WORKBOOK_BUTTON =
                "xpath://android.widget.TextView[@resource-id='" + APP_PACKAGE + ":id/tvTitle' and @text='My workbook']";
        PROFILE_FAQ_BUTTON =
                "xpath://android.widget.TextView[@resource-id='" + APP_PACKAGE + ":id/tvTitle' and @text='FAQ']";
        PROFILE_TERMS_BUTTON =
                "xpath://android.widget.TextView[contains(@text,'Terms') and contains(@text,'privacy')]";
        PROFILE_BACKED_BY_SCIENCE_BUTTON = null;
        PROFILE_ACCOUNT_SETTINGS_SCREEN = null;
        PROFILE_SUPPORT_SCREEN = null;
        PROFILE_FAQ_SCREEN = null;
        PROFILE_MY_WORKBOOK_SCREEN = null;
        PROFILE_BROWSER_CLOSE_BUTTON = null;
        PROFILE_SUBSCREEN_BACK_BUTTON = CLOSE_LOGIN_BUTTON;
        LOG_OUT_BUTTON =
                "xpath://android.widget.TextView[@resource-id='" + APP_PACKAGE + ":id/tvText' and @text='Log Out']";
        LOG_OUT_CONFIRM_TITLE = "id:" + APP_PACKAGE + ":id/tvDialogtitle";
        LOG_OUT_CONFIRM_BUTTON = "id:" + APP_PACKAGE + ":id/btnYes";
        ONBOARDING_GOALS_TITLE =
                "xpath://android.widget.TextView[@resource-id='" + APP_PACKAGE + ":id/tvAcive' and contains(@text,'WHAT DO YOU WANT TO')]";
        ONBOARDING_BACK_BUTTON = "id:" + APP_PACKAGE + ":id/ivBackArrow";
    }

    // Keep authentication bound to this page object's app variant.
    private final String AUTH_TODAY = TAB_TODAY;
    private final String AUTH_EXPLORE = TAB_EXPLORE;
    private final String AUTH_CONFIRMATION = OTP_CONFIRMATION_TITLE;
    private final String AUTH_CONFIRMATION_CLOSE = OTP_CONFIRMATION_CLOSE_BUTTON;
    private final String AUTH_VARIANT_ERROR = LOGIN_ACCOUNT_VARIANT_ERROR;
    private final String AUTH_VALIDATION_ERROR = LOGIN_VALIDATION_ERROR;

    public AndroidCoachFlowPageObject(RemoteWebDriver driver) {
        super(driver);
    }

    // No @Step: do not include the fixture email in Allure parameters.
    public void assertAuthenticatedProfileForEmail(String email) {
        waitForElementNotVisible(androidId("pbLoading"), "Profile account state is still loading", 20);
        Assert.assertFalse("Profile is anonymous", isAnonymousProfileDisplayed());
        createWait(20).withMessage("Profile email has not loaded").until(ignored -> {
            List<WebElement> users = driver.findElements(By.id(APP_PACKAGE + ":id/tvUserName"));
            return !users.isEmpty() && users.get(0).isDisplayed() && users.get(0).getText().contains("@");
        });
        String actual = driver.findElement(By.id(APP_PACKAGE + ":id/tvUserName")).getText();
        Assert.assertTrue("Android Profile identity differs from the configured fixture",
                email.equalsIgnoreCase(actual.trim()));
        CoreTestCase.checkpointAuthenticatedAccount(driver, email);
    }

    @Override
    public void ensureExistingProgressUserIsLoggedIn(String email, String otpCode) {
        closeAuthorizedTransientSurfaceIfPresent();
        if (isAuthorizedDashboardDisplayed()) {
            openToday();
            openProfile();
            waitForElementNotVisible(androidId("pbLoading"), "Profile account state is still loading", 20);
            if (!isAnonymousProfileDisplayed()) {
                createWait(20).withMessage("Profile email has not loaded").until(d -> {
                    java.util.List<WebElement> users = driver.findElements(By.id(APP_PACKAGE + ":id/tvUserName"));
                    return !users.isEmpty() && users.get(0).getText().contains("@");
                });
                String actualEmail = driver.findElement(By.id(APP_PACKAGE + ":id/tvUserName")).getText();
                returnToMainScreenFromProfile();
                if (email.equalsIgnoreCase(actualEmail.trim())) {
                    CoreTestCase.checkpointAuthenticatedAccount(driver, email);
                    return;
                }
            }
        }

        ensureLoggedOutOnStartScreen();
        loginWithEmailAndOtp(email, otpCode);
    }

    @Override
    public void ensureLoggedOutOnStartScreen() {
        activateAppIfPossible();

        if (isElementPresent(PROFILE_SCREEN)) {
            if (isAnonymousProfileDisplayed()) {
                resetAnonymousAndroidAppToWelcome();
                return;
            }
            logOut();
            return;
        }

        closeAuthorizedTransientSurfaceIfPresent();

        if (isAuthorizedDashboardDisplayed()) {
            // The Profile affordance is rendered in the Today header. An
            // authenticated noReset session may be left on Explore by the
            // previous test, where the same accessibility id is absent.
            openToday();
            openProfile();
            logOut();
            return;
        }

        if(isElementVisible(ONBOARDING_GOALS_TITLE)) {
            leaveGoalEntryForWelcome();
            waitForStartScreen();return;
        }

        if (isElementPresent(START_SCREEN_TITLE) || isElementPresent(LOGIN_BUTTON)) {
            waitForStartScreen();
            return;
        }

        if (isElementPresent(CLOSE_LOGIN_BUTTON)) {
            waitForElementAndClick(CLOSE_LOGIN_BUTTON, "Cannot close Android login or OTP flow", 10);
            if (isElementVisible(ONBOARDING_GOALS_TITLE)) {
                leaveGoalEntryForWelcome();
            }
            waitForStartScreen();
            return;
        }

        waitForStartScreen();
    }

    @Override
    @Step("Verify Android Profile smoke content")
    public void assertProfileScreenIsDisplayed() {
        assertProfileSmokeContentIsDisplayed();
    }

    @Override
    @Step("Open Android Profile from the top of Today")
    public void openProfile() {
        dismissMainTabOverlaysIfPresent();
        scrollTodayToTopIfPresent();
        try {
            super.openProfile();
        } catch (TimeoutException firstAttempt) {
            if (!(driver instanceof AndroidDriver) || !isAuthorizedDashboardDisplayed()) throw firstAttempt;
            if (isElementVisible(androidId("btnOk"))) {
                waitForElementAndClick(androidId("btnOk"), "Cannot dismiss Android program hint", 10);
            } else {
                // The local Her capture has an inaccessible Compose tooltip. Never blindly tap this ratio by default.
                if (!APP_PACKAGE.endsWith(".forher")
                        || !Boolean.getBoolean("coach.android.allowProfileTooltipFallback")) throw firstAttempt;
                Dimension size = driver.manage().window().getSize();
                Map<String, Object> dismissTooltip = new HashMap<>();
                dismissTooltip.put("x", Math.round(size.getWidth() * 0.475));
                dismissTooltip.put("y", Math.round(size.getHeight() * 0.165));
                ((JavascriptExecutor) driver).executeScript("mobile: clickGesture", dismissTooltip);
            }
            waitForFirstElementPresent(new String[]{TAB_TODAY, TAB_EXPLORE},
                    "Android main tabs disappeared after dismissing the first-visit hint", 10);
            super.openProfile();
        }
    }

    @Override
    public void swipeUp(int timeOfSwipe) {
        try {
            Dimension size = driver.manage().window().getSize();
            Map<String, Object> args = new HashMap<String, Object>();
            args.put("left", 0);
            args.put("top", 0);
            args.put("width", size.getWidth());
            args.put("height", size.getHeight());
            args.put("direction", "up");
            args.put("percent", 0.8);
            ((JavascriptExecutor) driver).executeScript("mobile: swipeGesture", args);
        } catch (WebDriverException swipeGestureUnavailable) {
            // Appium 2 UiAutomator2 exposes swipeGesture, while older local
            // drivers may only expose an element-scoped scroll gesture.
            scrollSettingsIfPresent();
        }
    }

    @Override
    @Step("Verify Android Profile metrics and settings")
    public void assertProfileSmokeContentIsDisplayed() {
        String contract=System.getProperty("coach.profile.settings",APP_PACKAGE.endsWith(".forher")?"general":"program");
        Assert.assertTrue("coach.profile.settings must be program or general",
                "program".equals(contract)||"general".equals(contract));
        String heading="general".equals(contract)?androidText("General"):PROFILE_PROGRAM_SETTINGS_TITLE;
        for (int n=0; n<3 && !isElementVisible(heading); n++) {
            WebElement list=waitForElementVisible(PROFILE_SCREEN,"Profile settings list absent",10);
            Map<String,Object> args=new HashMap<String,Object>();
            args.put("elementId",((RemoteWebElement)list).getId());args.put("direction","up");args.put("percent",1.0);
            ((JavascriptExecutor)driver).executeScript("mobile: scrollGesture",args);
        }
        waitForElementPresent(PROFILE_SCREEN, "Android Profile screen is not displayed", 10);
        waitForElementPresent(PROFILE_PROGRESS_EXERCISES, "Completed exercises metric is not displayed", 10);
        waitForElementPresent(PROFILE_PROGRESS_LESSONS, "Completed lessons metric is not displayed", 10);
        waitForElementPresent(PROFILE_PROGRESS_STREAK, "Streak metric is not displayed", 10);
        if("general".equals(contract)) {
            waitForElementVisible(heading,"General settings block is not displayed",10);
            waitForElementVisible(androidText("Language"),"Language setting is not displayed",10);
        } else {
            waitForElementPresent(PROFILE_PROGRAM_SETTINGS_TITLE, "Program settings block is not displayed", 10);
            waitForElementPresent(PROFILE_PERSONALIZATION_BUTTON, "Personalization item is not displayed", 10);
        }
        scrollSettingsToBottom();
        waitForElementPresent(PROFILE_ACCOUNT_SETTINGS_BUTTON, "Account settings item is not displayed", 10);
        waitForElementPresent(PROFILE_SUPPORT_BUTTON, "Support item is not displayed", 10);
    }

    @Override
    @Step("Log out from Android Profile")
    public void logOut() {
        waitForElementNotVisible(androidId("pbLoading"), "Profile account state is still loading before logout", 20);
        scrollSettingsToBottom();
        waitForElementAndClick(LOG_OUT_BUTTON, "Cannot tap Android Log Out button", 10);
        confirmLogoutIfNeeded();
        waitForStartScreen();
    }

    @Override
    @Step("Return from Android Login to the auth entry screen")
    public void returnFromLoginFlowToStartScreen() {
        waitForElementAndClick(CLOSE_LOGIN_BUTTON, "Cannot close Android Login flow", 10);
        // On a fresh Android install the Login back action first reveals the
        // first onboarding question. The onboarding back action then returns
        // to the actual Welcome screen. Normalize both transitions so the
        // smoke assertion covers the intended auth entry point.
        waitForFirstElementPresent(
                new String[]{START_SCREEN_TITLE, ONBOARDING_GOALS_TITLE},
                "Android Login did not return to Welcome or the onboarding entry screen",
                15
        );
        if (isElementPresent(ONBOARDING_GOALS_TITLE)) {
            waitForElementAndClick(
                    ONBOARDING_BACK_BUTTON,
                    "Cannot return from the Android onboarding entry screen",
                    10
            );
        }
        waitForStartScreen();
    }

    @Override
    public void loginWithEmailAndOtp(String email, String otpCode) {
        authenticateForFixtureSetup(email, otpCode);
        checkpointAuthenticatedProfile(email);
        if (isElementPresent(ANDROID_POST_AUTH_QUESTIONNAIRE_MARKER)) {
            completePostLoginGoalsIfPresent();
        } else if (isPostLoginOverlayPresent()) {
            closeStartupPaywalls();
        }
        waitForAuthorizedDashboard();
        waitForLoadingToDisappearIfPresent(TEST_ID_LOADING, "Android authorization loading indicator is still displayed", 30);
        openToday();
    }

    /** Only the two expected native goal screens belong to ordinary login, not full onboarding. */
    protected void completePostLoginGoalsIfPresent() {
        new AndroidOnboardingPageObject(driver).completePostLoginGoalQuestions(
                Platform.getInstance().getPostAuthQuestionnaireGoal());
    }

    /** Explicit full-fixture entry point. Ordinary login never calls this method. */
    public void loginForFixturePreparation(String email, String otpCode) {
        Platform.getInstance().validateAndroidPostAuthFixturePreparation();
        authenticateForFixtureSetup(email, otpCode);
        checkpointAuthenticatedProfile(email);
        new AndroidOnboardingPageObject(driver).completePostAuthQuestionnaire();
        waitForAuthorizedDashboard();
        openToday();
    }

    protected void checkpointAuthenticatedProfile(String email) {
        CoreTestCase.checkpointAuthenticatedAccount(driver, email);
    }

    /** Authentication only; setup callers handle the account's required onboarding explicitly. */
    public void authenticateForFixtureSetup(String email, String otpCode) {
        openLoginFlow();
        typeLoginEmail(email);
        assertLoginContinueButtonIsEnabled();
        submitLoginEmail();
        assertOtpScreenIsDisplayedForEmail(email);
        typeSecurityCode(otpCode);
        waitForAuthenticationDestination();
        if (isElementPresent(AUTH_VARIANT_ERROR)) {
            throw new AccountVariantMismatchException(
                    "The account is assigned to another Coach application variant"
            );
        }
        if (isElementPresent(AUTH_VALIDATION_ERROR)) {
            throw new AssertionError("Android authorization returned a validation error after OTP");
        }
    }

    public static String mainProgramIntroductionHeader(String packageName) {
        return "xpath://*[@resource-id='" + packageName + ":id/viewPager']"
                + "//*[@resource-id='" + packageName + ":id/tvHeader'"
                + " and starts-with(@text,'Introducing your main program:')]";
    }

    private boolean isPostLoginOverlayPresent() {
        return (isElementPresent(androidId("tvEworkbook")) && isElementPresent(androidId("btnClose")))
                || (isElementPresent(androidId("btnGotIt")) && isElementPresent(mainProgramIntroductionHeader(APP_PACKAGE)));
    }

    /** Only recognize the surface here. Setup callers may need to inspect it before dismissal. */
    protected void waitForAuthenticationDestination() {
        long seconds = Long.parseLong(System.getProperty("coach.android.auth.timeoutSeconds", "75"));
        Assert.assertTrue("coach.android.auth.timeoutSeconds must be between 1 and 180", seconds >= 1 && seconds <= 180);
        final boolean[] confirmationClosed = {false};
        createWait(seconds).withMessage(
                "Android authorization produced no dashboard, questionnaire, workbook, program introduction or account error after OTP")
                .until(ignored -> {
                    if (isElementPresent(AUTH_TODAY) || isElementPresent(AUTH_EXPLORE)
                            || isElementPresent(ANDROID_POST_AUTH_QUESTIONNAIRE_MARKER)
                            || isElementPresent(AUTH_VARIANT_ERROR) || isElementPresent(AUTH_VALIDATION_ERROR)
                            || isPostLoginOverlayPresent()) return true;
                    if (!confirmationClosed[0] && isElementPresent(AUTH_CONFIRMATION)) {
                        waitForElementAndClick(AUTH_CONFIRMATION_CLOSE,
                                "Cannot close Android email confirmation screen", 10);
                        confirmationClosed[0] = true;
                    }
                    return false;
                });
    }

    @Override
    public void openLoginFlow() {
        if (isElementPresent(LOGIN_SCREEN_TITLE)) {
            return;
        }

        if (isAnonymousProfileDisplayed()) {
            waitForElementAndClick(
                    ANONYMOUS_PROFILE_CONNECT_BUTTON,
                    "Cannot open Android Login from the anonymous Profile",
                    10
            );
            waitForElementPresent(
                    LOGIN_SCREEN_TITLE,
                    "Android Login form did not open from the anonymous Profile",
                    10
            );
            return;
        }

        super.openLoginFlow();
    }

    @Override
    public void typeSecurityCode(String code) {
        if (isAuthorizedDashboardDisplayed()) {
            return;
        }

        waitForFirstElementPresent(
                new String[]{TEST_ID_OTP_SCREEN, OTP_SCREEN_TITLE},
                "Android security code screen is not displayed",
                15
        );

        WebElement codeView = null;
        try {
            codeView = waitForElementPresent(
                    OTP_CODE_INPUT,
                    "Android OTP control is not displayed",
                    8
            );
        } catch (TimeoutException ignored) {
            // Some 1.40.x builds move directly to the analysis screen after
            // the server accepts the code. The dashboard wait below handles
            // that legitimate asynchronous transition.
            if (isAuthorizedDashboardDisplayed()) {
                return;
            }
        }

        if (codeView != null) {
            try {
                codeView.click();
            } catch (WebDriverException ignored) {
                // The custom view may already own focus.
            }
        }

        if (!typeWithAppiumMobileCommand(code)) {
            if (codeView != null) {
                try {
                    codeView.sendKeys(code);
                } catch (WebDriverException ignored) {
                    // Fall through to Android key events.
                }
            }
            typeWithAndroidKeyEvents(code);
        }
    }

    public void closeOtpConfirmationIfPresent() {
        try {
            waitForElementPresent(
                    OTP_CONFIRMATION_TITLE,
                    "Android email confirmation screen is not displayed",
                    15
            );
            waitForElementAndClick(
                    OTP_CONFIRMATION_CLOSE_BUTTON,
                    "Cannot close Android email confirmation screen",
                    10
            );
            waitForElementNotPresent(
                    OTP_CONFIRMATION_TITLE,
                    "Android email confirmation screen is still displayed",
                    20
            );
        } catch (TimeoutException ignored) {
            // Builds that transition directly to the dashboard do not show
            // the confirmation sheet.
        }
    }

    @Override
    public void activateAppIfPossible() {
        try {
            if (driver instanceof AndroidDriver) {
                ((AndroidDriver) driver).activateApp(Platform.getInstance().getAndroidAppPackage());
            }
        } catch (WebDriverException ignored) {
            // A newly created Appium session has already launched the app.
        }
    }

    private boolean isAuthorizedDashboardDisplayed() {
        return isElementPresent(AUTH_TODAY) || isElementPresent(AUTH_EXPLORE);
    }

    private boolean isAnonymousSessionDisplayed() {
        if (isAnonymousProfileDisplayed()) {
            return true;
        }

        if (!isAuthorizedDashboardDisplayed()) {
            return false;
        }

        // The anonymous Today/Explore shell has the same bottom navigation as
        // the authorized shell. Open Profile once and inspect the explicit
        // Connect affordance; this avoids silently reporting a no-op login as
        // a green authorization check.
        try {
            openToday();
            openProfile();
            boolean anonymous = isAnonymousProfileDisplayed();
            if (isElementPresent(PROFILE_SCREEN)) {
                waitForElementAndClick(
                        CLOSE_LOGIN_BUTTON,
                        "Cannot close Android Profile after checking auth state",
                        10
                );
                waitForFirstElementPresent(
                        new String[]{TAB_TODAY, TAB_EXPLORE},
                        "Android main tabs did not return after checking auth state",
                        10
                );
            }
            return anonymous;
        } catch (WebDriverException ignored) {
            return false;
        }
    }

    private boolean isAnonymousProfileDisplayed() {
        return isElementPresent(ANONYMOUS_PROFILE_CONNECT_BUTTON)
                || isElementPresent(ANONYMOUS_PROFILE_MARKER);
    }

    private void resetAnonymousAndroidAppToWelcome() {
        if (!(driver instanceof io.appium.java_client.InteractsWithApps)) {
            Assert.fail("Android anonymous Profile has no Logout action and the driver cannot reinstall the test app");
        }

        String appPath = Platform.getInstance().getAndroidAppPath();
        Assert.assertTrue(
                "Android anonymous Profile has no Logout action; provide -Dandroid.app=... for clean auth isolation",
                appPath != null && !appPath.trim().isEmpty()
        );

        io.appium.java_client.InteractsWithApps apps =
                (io.appium.java_client.InteractsWithApps) driver;
        String packageName = Platform.getInstance().getAndroidAppPackage();
        if (apps.isAppInstalled(packageName) && !apps.removeApp(packageName)) {
            Assert.fail("Could not remove the Android app while normalizing anonymous auth state");
        }
        apps.installApp(appPath);
        activateAppIfPossible();
        waitForStartScreen();
    }

    private void scrollTodayToTopIfPresent() {
        List<WebElement> scrollViews = driver.findElements(By.id(APP_PACKAGE + ":id/rvQuestions"));
        for (WebElement scrollView : scrollViews) {
            try {
                Map<String, Object> args = new HashMap<String, Object>();
                args.put("elementId", ((RemoteWebElement) scrollView).getId());
                args.put("direction", "up");
                args.put("percent", 1.0);
                ((JavascriptExecutor) driver).executeScript("mobile: scrollGesture", args);
                return;
            } catch (WebDriverException ignored) {
                // The screen may be re-rendered while the list is located.
            }
        }
    }

    private void scrollSettingsIfPresent() {
        List<WebElement> scrollViews = driver.findElements(By.id(APP_PACKAGE + ":id/rvSettings"));
        for (WebElement scrollView : scrollViews) {
            try {
                Map<String, Object> args = new HashMap<String, Object>();
                args.put("elementId", ((RemoteWebElement) scrollView).getId());
                args.put("direction", "up");
                args.put("percent", 0.8);
                ((JavascriptExecutor) driver).executeScript("mobile: scrollGesture", args);
                return;
            } catch (WebDriverException ignored) {
                // The settings list can be re-rendered during a swipe.
            }
        }
    }

    private void scrollSettingsToBottom() {
        for (int attempt = 0; attempt < 10; attempt++) {
            List<WebElement> scrollViews = driver.findElements(By.id(APP_PACKAGE + ":id/rvSettings"));
            for (WebElement scrollView : scrollViews) {
                try {
                    Map<String, Object> args = new HashMap<String, Object>();
                    args.put("elementId", ((RemoteWebElement) scrollView).getId());
                    args.put("direction", "down");
                    args.put("percent", 0.95);
                    ((JavascriptExecutor) driver).executeScript("mobile: scrollGesture", args);
                    break;
                } catch (WebDriverException ignored) {
                    // Retry after the settings list has been re-rendered.
                }
            }
            if (isElementPresent(LOG_OUT_BUTTON)) {
                return;
            }
        }
    }

    /**
     * noReset Android sessions can start on a native detail screen or on the
     * Kegel start screen left by the previous test. Close only those surfaces;
     * the Today header's btnAction is the Profile button and must never be
     * treated as an Explore detail close action.
     */
    private void closeAuthorizedTransientSurfaceIfPresent() {
        waitForFirstElementPresent(new String[]{START_SCREEN_TITLE, LOGIN_SCREEN_TITLE, OTP_SCREEN_TITLE,
                PROFILE_SCREEN, TAB_TODAY, TAB_EXPLORE, ANDROID_POST_AUTH_QUESTIONNAIRE_MARKER,
                ANDROID_PERMISSION_DENY_BUTTON, "id:com.google.android.permissioncontroller:id/permission_deny_button",
                androidId("containerMain"),
                androidId("clPaywallContainer"), androidId("tvEworkbook"), androidId("tvHeader"), androidId("tvGoalTitle"),
                androidId("tvControlHeader"), androidId("viewPlayer"), androidId("tvProgramTitle"),
                androidId("balloon_text"), CLOSE_LOGIN_BUTTON, "xpath://android.webkit.WebView"},
                "Android did not expose a recognized surface after launch", 20);
        new AndroidOnboardingPageObject(driver).dismissOptionalNotificationPermissionIfPresent();
        if (isElementVisible(androidId("clPaywallContainer")) || isElementVisible(androidId("tvEworkbook"))) closeStartupPaywalls();
        dismissMainTabOverlaysIfPresent();
        if (isElementVisible(androidId("ivClose")) && isElementVisible(androidId("tvHeader"))) {
            waitForElementAndClick(androidId("ivClose"), "Cannot dismiss Android promo", 10);
            waitForElementNotVisible(androidId("ivClose"), "Android promo did not close", 10);
        }
        if (isElementPresent(PROFILE_SCREEN)) {
            returnToMainScreenFromProfile();
        }
        if (isElementPresent(PROFILE_SCREEN)
                || isElementPresent(START_SCREEN_TITLE)
                || isElementPresent(LOGIN_SCREEN_TITLE)
                || isElementPresent(OTP_SCREEN_TITLE)) {
            return;
        }

        try {
            DailyPlanPageObject dailyPlan = DailyPlanPageObjectFactory.get(driver);
            dailyPlan.closeKegelExerciseFlowIfPresent();
        } catch (Exception ignored) {
            // The current screen is not a Kegel surface.
        }

        if (!isAuthorizedDashboardDisplayed()
                && isElementPresent("xpath://android.webkit.WebView")) {
            try {
                waitForElementAndClick(
                        "id:" + APP_PACKAGE + ":id/btnClose",
                        "Cannot close the previous Android WebView",
                        5
                );
            } catch (Exception ignored) {
                // The WebView may already have been dismissed by navigation.
            }
        }

        if (!isAuthorizedDashboardDisplayed()
                && isElementPresent(CLOSE_LOGIN_BUTTON)) {
            try {
                waitForElementAndClick(
                        CLOSE_LOGIN_BUTTON,
                        "Cannot close the previous Android detail screen",
                        5
                );
            } catch (Exception ignored) {
                // The surface may have disappeared during a re-render.
            }
        }
    }

    public void dismissMainTabOverlaysIfPresent() {
        if (!(driver instanceof AndroidDriver)) return;
        if (isAuthorizedDashboardDisplayed() || isElementPresent(androidId("containerMain"))) {
            AndroidDriver android = (AndroidDriver) driver;
            Object previousWindows = android.getSettings().get("enableMultiWindows");
            try {
            lib.ui.ProgramSwitchFeaturePageObject tutorial = new lib.ui.ProgramSwitchFeaturePageObject(driver);
            final long[] stableSince = {0};
            // Closing the foreground sheet and its underlying tutorial can each
            // consume their own explicit transition wait before Today settles.
            createWait(30).withMessage("Today tutorial and program selector did not settle").until(d -> {
                if (isElementVisible(androidId("containerMain"))) {
                    stableSince[0] = 0;
                    new AndroidMyProgramsPageObject(driver).closeProgramSelector();
                    return false;
                }
                if (tutorial.isProgramTooltipVisible()) {
                    stableSince[0] = 0;
                    tutorial.dismissProgramTooltipsIfPresent();
                    return false;
                }
                if (isElementVisible(androidId("pbLoading"))) { stableSince[0] = 0; return false; }
                if (stableSince[0] == 0) stableSince[0] = System.nanoTime();
                return System.nanoTime() - stableSince[0] >= java.time.Duration.ofSeconds(1).toNanos();
            });
            } finally {
                android.setSetting("enableMultiWindows", Boolean.parseBoolean(String.valueOf(previousWindows)));
            }
        }
    }

    protected void closeStartupPaywalls() {
        new AndroidOnboardingPageObject(driver).closePaywallsAndPopupsUntil(() ->
                !isElementVisible(androidId("clPaywallContainer"))
                        && (isElementVisible(TAB_TODAY) || isElementVisible(TAB_EXPLORE)
                        || isElementVisible(PROFILE_SCREEN) || isElementVisible(START_SCREEN_TITLE)
                        || isElementVisible(LOGIN_SCREEN_TITLE) || isElementVisible(OTP_SCREEN_TITLE)));
    }

    private boolean typeWithAppiumMobileCommand(String code) {
        try {
            Map<String, Object> args = new HashMap<String, Object>();
            args.put("text", code);
            ((JavascriptExecutor) driver).executeScript("mobile: type", args);
            return true;
        } catch (WebDriverException ignored) {
            return false;
        }
    }

    private void typeWithAndroidKeyEvents(String code) {
        if (!(driver instanceof AndroidDriver)) {
            return;
        }

        AndroidDriver androidDriver = (AndroidDriver) driver;
        for (int index = 0; index < code.length(); index++) {
            AndroidKey key = keyForDigit(code.charAt(index));
            if (key != null) {
                androidDriver.pressKey(new KeyEvent(key));
            }
        }
    }

    private AndroidKey keyForDigit(char digit) {
        switch (digit) {
            case '0': return AndroidKey.DIGIT_0;
            case '1': return AndroidKey.DIGIT_1;
            case '2': return AndroidKey.DIGIT_2;
            case '3': return AndroidKey.DIGIT_3;
            case '4': return AndroidKey.DIGIT_4;
            case '5': return AndroidKey.DIGIT_5;
            case '6': return AndroidKey.DIGIT_6;
            case '7': return AndroidKey.DIGIT_7;
            case '8': return AndroidKey.DIGIT_8;
            case '9': return AndroidKey.DIGIT_9;
            default: return null;
        }
    }
}
