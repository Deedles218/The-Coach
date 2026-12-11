package lib.ui.ios;

import lib.Platform;
import lib.CoreTestCase;
import lib.RestoringTestAction;
import lib.TestData;
import lib.ui.CoachFlowPageObject;
import lib.ui.MainPageObject;
import lib.ui.factories.CoachFlowPageObjectFactory;
import org.junit.Assert;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.By;
import org.openqa.selenium.StaleElementReferenceException;
import java.util.Collections;

/** iOS account linking through the approved test-account UI. Never deletes accounts. */
public final class iOSTestAccountPageObject extends MainPageObject {
    private static final String MAIL_TITLE = anonymousEmailTitleLocator();
    private static final String EXISTING_ACCOUNT_TITLE = existingAccountTitleLocator();
    public iOSTestAccountPageObject(RemoteWebDriver driver) { super(driver); }

    public static String anonymousEmailTitleLocator() {
        return "xpath://XCUIElementTypeStaticText[translate(normalize-space(@name),"
                + "'abcdefghijklmnopqrstuvwxyz','ABCDEFGHIJKLMNOPQRSTUVWXYZ')="
                + "'ENTER YOUR EMAIL TO SYNC YOUR PROGRESS AND SETTINGS']";
    }

    public static String existingAccountTitleLocator() {
        return "xpath://XCUIElementTypeStaticText[translate(normalize-space(@name),"
                + "'abcdefghijklmnopqrstuvwxyz','ABCDEFGHIJKLMNOPQRSTUVWXYZ')="
                + "'WE’VE FOUND AN EXISTING ACCOUNT']";
    }

    // No @Step: the expected linked address is a credential.
    public void assertMarketingProfileEmail(String email) throws Exception {
        Assert.assertTrue("Marketing Profile adapter is iOS-only", Platform.getInstance().isIOS());
        Assert.assertTrue("Configure the complete expected marketing email", email != null && email.contains("@"));
        String profile = "xpath://XCUIElementTypeNavigationBar[contains(@name, 'UserProfileView')]";
        waitForElementVisible(profile, "Marketing link did not open Profile", 10);
        String identitySurface;
        try {
            identitySurface = createWait(10).ignoring(StaleElementReferenceException.class)
                    .withMessage("Marketing Profile has no linked email or Confirm action").until(ignored -> {
                Assert.assertFalse("Marketing Profile is still unlinked", isElementVisible("id:CONNECT"));
                if (marketingEmailIsVisible(email)) return "address";
                return isElementVisible("id:CONFIRM") ? "confirm" : null;
            });
        } catch (org.openqa.selenium.TimeoutException wrongAccount) {
            throw new AssertionError("Marketing link logged into an unexpected profile");
        }
        if ("address".equals(identitySurface)) return;
        // COA-6802 case 3 permits an unconfirmed web-paid profile. Read the
        // complete linked address; never send a code or substitute manual login.
        String confirmation = "id:CONFIRM YOUR EMAIL";
        RestoringTestAction.run(() -> {
            waitForElementAndClick("id:CONFIRM", "Marketing Profile has no Confirm action", 10);
            waitForElementVisible(confirmation, "Confirm opened an unexpected screen", 10);
            try {
                createWait(10).ignoring(StaleElementReferenceException.class)
                        .withMessage("Marketing link logged into an unexpected profile")
                        .until(ignored -> marketingEmailIsVisible(email));
            } catch (org.openqa.selenium.TimeoutException wrongAccount) {
                throw new AssertionError("Marketing link logged into an unexpected profile");
            }
        }, () -> {
            if (isElementVisible(confirmation)) {
                waitForElementAndClick("id:CloseRoundBlack", "Cannot close linked-email confirmation", 10);
                waitForElementNotVisible(confirmation, "Linked-email confirmation remained open", 10);
                waitForElementVisible(profile, "Closing confirmation did not restore Profile", 10);
            }
        });
    }

    private boolean marketingEmailIsVisible(String email) {
        for (WebElement text : driver.findElements(By.className("XCUIElementTypeStaticText"))) {
            if (text.isDisplayed() && email.equalsIgnoreCase(text.getText().trim())) return true;
        }
        return false;
    }

    /** Mail form for connecting an anonymous profile, not the Welcome login form. */
    public void openAnonymousEmailForm() {
        CoachFlowPageObject coach = CoachFlowPageObjectFactory.get(driver);
        if (!isElementVisible("xpath://XCUIElementTypeNavigationBar[contains(@name, 'UserProfileView')]")) coach.openProfile();
        waitForElementAndClick("id:CONNECT", "Anonymous profile must expose CONNECT", 10);
        waitForElementPresent(MAIL_TITLE, "CONNECT opened an unexpected mail form", 10);
        waitForElementPresent("xpath://XCUIElementTypeTextField", "Connect mail form did not open", 10);
    }

    public void finishMailEditing() {
        waitForElementAndClick(MAIL_TITLE, "Cannot finish editing the CONNECT mail form", 10);
    }

    public void assertDisabledMailContinueIsNoOp() {
        tapDisabledAndAssertNoTransition(new String[]{"id:CONTINUE"}, new String[]{MAIL_TITLE},
                new String[]{"id:ENTER SECURITY CODE", EXISTING_ACCOUNT_TITLE},
                "Disabled CONNECT Continue", 10);
    }

    // No credential argument is captured in Allure step metadata.
    public void assertExistingAccountPrompt(String email) {
        waitForElementPresent(EXISTING_ACCOUNT_TITLE, "Existing-account prompt is absent", 10);
        // The prompt is animated: re-query detached text nodes within the same
        // bounded wait, without re-submitting email or repeating the login action.
        createWait(10).ignoring(StaleElementReferenceException.class)
                .withMessage("Existing-account prompt does not identify the requested email").until(ignored -> {
            for (WebElement text : driver.findElements(By.className("XCUIElementTypeStaticText"))) {
                if (text.isDisplayed() && email.equals(text.getAttribute("label"))) return true;
            }
            return false;
        });
    }

    /** Existing-account Login sends the code and opens OTP directly in the current iOS flow. */
    @io.qameta.allure.Step("Open OTP from the existing-account Login prompt")
    public void openOtpForExistingAccount() {
        waitForElementAndClick("id:LOGIN", "Cannot log into the approved existing account", 10);
    }

    /** Reuse the CONNECT login flow when preparing an existing account. */
    public void loginExistingAccountFromAnonymousProfile(TestData.TestAccount account) {
        loginExistingAccountFromAnonymousProfile(account.getEmail(), account.getOtp());
    }

    // Keep credentials out of Allure step arguments, including the setup adapter.
    public void loginExistingAccountFromAnonymousProfile(String email, String otp) {
        CoachFlowPageObject coach = CoachFlowPageObjectFactory.get(driver);
        openAnonymousEmailForm();
        coach.typeLoginEmail(email);
        finishMailEditing();
        coach.submitEmailAndOpenExistingAccountLoginStep();
        assertExistingAccountPrompt(email);
        openOtpForExistingAccount();
        coach.assertOtpScreenIsDisplayedForEmail(email);
        coach.typeSecurityCode(otp);
        coach.completeAuthorizationAfterSecurityCode();
        CoreTestCase.checkpointAuthenticatedAccount(driver, email);
    }

    public boolean resumeAnonymousMailProfile() {
        String warning = "xpath://XCUIElementTypeStaticText[contains(@name, 'Your account is currently anonymous')]";
        if (isElementVisible(warning)) {
            waitForElementAndClick("id:CANCEL", "Cannot preserve the anonymous mail fixture", 5);
        }
        String profile = "xpath://XCUIElementTypeNavigationBar[contains(@name, 'UserProfileView')]";
        if (!isElementVisible(profile) && isElementVisible("id:Today")) {
            CoachFlowPageObjectFactory.get(driver).openProfile();
        }
        if (!isElementVisible(profile)) return false;
        for (int i = 0; i < 4 && !isElementVisible("id:CONNECT"); i++) {
            ((JavascriptExecutor) driver).executeScript("mobile: swipe", Collections.singletonMap("direction", "down"));
        }
        return isElementVisible("id:CONNECT");
    }

    public void preserveAnonymousMailProfile() {
        for (int i = 0; i < 3 && isElementVisible("id:CloseRoundBlack"); i++) {
            waitForElementAndClick("id:CloseRoundBlack", "Cannot close the interrupted mail flow", 5);
        }
        Assert.assertTrue("Anonymous mail fixture was not preserved", resumeAnonymousMailProfile());
    }

    public boolean resumeAnonymousRegistration(TestData.TestAccount account) {
        if (isElementVisible("id:Today") || isElementVisible("id:Get an access for your partner")) {
            CoachFlowPageObjectFactory.get(driver).openProfile();
        }
        String anonymousLogout = "xpath://XCUIElementTypeStaticText[contains(@name, 'Your account is currently anonymous')]";
        if (isElementVisible(anonymousLogout)) {
            waitForElementAndClick("id:CANCEL", "Cannot preserve pending anonymous registration", 5);
        }
        if (isElementVisible("xpath://XCUIElementTypeNavigationBar[contains(@name, 'UserProfileView')]")) {
            for (int i = 0; i < 4 && !isElementVisible("id:CONNECT"); i++) {
                ((JavascriptExecutor) driver).executeScript("mobile: swipe", Collections.singletonMap("direction", "down"));
            }
        }
        if (isElementVisible("id:CONNECT")) {
            linkAndVerify(account);
            return true;
        }
        return false;
    }

    public boolean loginIfRegistered(TestData.TestAccount account) {
        CoachFlowPageObject coach = CoachFlowPageObjectFactory.get(driver);
        coach.openLoginFlow();
        coach.typeLoginEmail(account.getEmail());
        waitForElementAndClick("id:CONTINUE", "Account lookup Continue is not enabled", 10);
        String missing = "xpath://XCUIElementTypeStaticText[contains(@name, 'Email not found')]";
        String lookupError = "xpath://XCUIElementTypeStaticText[@name='An error occured. Try again later.']";
        waitForFirstElementPresent(new String[]{"id:ENTER SECURITY CODE", missing, lookupError},
                "Account lookup returned neither OTP nor Email not found", 20);
        Assert.assertFalse("Preprod account lookup returned 'An error occured. Try again later.'; "
                + "account existence is unknown, provisioning was stopped", isElementVisible(lookupError));
        if (isElementVisible(missing)) {
            coach.returnFromLoginFlowToStartScreen();
            return false;
        }
        coach.typeSecurityCode(account.getOtp());
        coach.completeAuthorizationAfterSecurityCode();
        coach.openProfile();
        Assert.assertFalse("Existing test account is not linked", isElementVisible("id:CONNECT"));
        CoreTestCase.checkpointAuthenticatedAccount(driver, account.getEmail());
        return true;
    }

    // No @Step on credential-bearing methods: Allure records arguments.
    public void linkAndVerify(TestData.TestAccount account) {
        CoachFlowPageObject coach = CoachFlowPageObjectFactory.get(driver);
        if (!isElementVisible("id:CONNECT")) coach.openProfile();
        waitForElementAndClick("id:CONNECT", "New test profile must expose CONNECT", 10);
        WebElement email = waitForElementPresent("xpath://XCUIElementTypeTextField",
                "Connect email input is not visible", 10);
        email.clear();
        email.sendKeys(account.getEmail());
        coach.hideKeyboardIfPossible();
        waitForElementAndClick("id:CONTINUE", "Connect email Continue is not enabled", 10);
        waitForFirstElementPresent(new String[]{"id:ENTER SECURITY CODE", EXISTING_ACCOUNT_TITLE},
                "Email linking returned neither a new-account OTP nor an existing-account prompt", 20);
        Assert.assertFalse("The fixture email is already registered; preserve the anonymous profile and use a fresh mailbox",
                isElementVisible(EXISTING_ACCOUNT_TITLE));
        coach.assertOtpScreenIsDisplayedForEmail(account.getEmail());
        coach.typeSecurityCode(account.getOtp());
        waitForElementPresent("id:Your Email is confirmed!", "New email was not confirmed", 20);
        waitForElementAndClick("id:CLOSE", "Cannot close email confirmation", 5);
        waitForElementNotPresent("id:CONNECT", "Profile still asks to connect an email", 10);
        coach.logOut();
        coach.ensureExistingProgressUserIsLoggedIn(account.getEmail(), account.getOtp());
        coach.openProfile();
        Assert.assertFalse("Re-login did not restore the confirmed profile", isElementVisible("id:CONNECT"));
    }
}
