package lib.ui.android;

import lib.AndroidDevice;
import lib.Platform;
import lib.ui.MainPageObject;
import lib.ui.OnboardingGoal;
import org.junit.Assert;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.remote.RemoteWebDriver;

/** Android 13+ notification authorization, including its actual OS grant state. */
public final class AndroidPermissionPageObject extends MainPageObject {
    private static final String P=Platform.getInstance().getAndroidAppPackage()+":id/";
    private static final String ALLOW="id:com.android.permissioncontroller:id/permission_allow_button";
    private static final String DENY="id:com.android.permissioncontroller:id/permission_deny_button";
    private static final String GOOGLE_ALLOW="id:com.google.android.permissioncontroller:id/permission_allow_button";
    private static final String PROMPT="xpath://*[@resource-id='"+P+"tvHeader' and contains(translate(@text,'ABCDEFGHIJKLMNOPQRSTUVWXYZ','abcdefghijklmnopqrstuvwxyz'),'notification')]";
    public AndroidPermissionPageObject(RemoteWebDriver driver) {super(driver);}
    public void completeFreshJourneyToPermission() {
        waitForFirstElementPresent(new String[]{ALLOW,GOOGLE_ALLOW,PROMPT,"id:"+P+"btnSignInAnonymous"},"Fresh install did not reach permission or Welcome",30);
        if(isElementVisible(ALLOW)||isElementVisible(GOOGLE_ALLOW)||isElementVisible(PROMPT)) return;
        AndroidOnboardingPageObject onboarding=new AndroidOnboardingPageObject(driver);
        onboarding.completeNewUserJourneyToPaywall(Platform.getInstance().getOnboardingGoal());
        for(int n=0;n<12;n++) {
            if(isElementVisible(PROMPT)||isElementVisible(ALLOW)||isElementVisible(GOOGLE_ALLOW))return;
            if(isElementVisible("id:"+P+"btnClose")) {
                waitForElementAndClick("id:"+P+"btnClose","Cannot close optional paywall before permission prompt",10);
                waitForElementNotVisible("id:"+P+"btnClose","Paywall did not close before permission prompt",12);
            } else if(isElementVisible("id:"+P+"btnGotIt")) {
                waitForElementAndClick("id:"+P+"btnGotIt","Cannot advance onboarding introduction",10);
            } else {
                waitForFirstElementPresent(new String[]{PROMPT,ALLOW,GOOGLE_ALLOW,"id:"+P+"btnClose","id:"+P+"btnGotIt"},"Onboarding did not reach notification authorization",20);
            }
        }
        Assert.fail("Notification prompt was never reached");
    }
    public void allowAndVerifySystemPermission() throws Exception {
        Assert.assertFalse("Notification permission must initially be denied",notificationGranted());
        if(isElementVisible(PROMPT))waitForElementAndClick("id:"+P+"btnMain","Cannot allow in-app notification prompt",10);
        String allow = "id:" + waitForFirstElementPresent(new String[]{ALLOW,GOOGLE_ALLOW},
                "Android notification dialog did not open",15).getAttribute("resource-id");
        String deny = allow.replace("permission_allow_button", "permission_deny_button");
        waitForElementVisible(deny,"Android notification deny control absent",10);
        String message=waitForElementVisible(allow.replace("permission_allow_button", "permission_message"),"System permission explanation absent",10).getText();
        Assert.assertTrue("Wrong Android permission dialog",message.toLowerCase(java.util.Locale.ROOT).contains("notification"));
        waitForElementAndClick(allow,"Cannot grant Android notification permission",10);
        waitForElementNotVisible(allow,"System permission dialog did not close",10);
        Assert.assertTrue("OS did not persist POST_NOTIFICATIONS grant",notificationGranted());
    }

    public void dismissSystemNotificationPromptIfPresent() {
        String message = "xpath://*[(starts-with(@resource-id,'com.android.permissioncontroller:id/')"
                + " or starts-with(@resource-id,'com.google.android.permissioncontroller:id/'))"
                + " and contains(@resource-id,':id/permission_message')"
                + " and contains(translate(@text,'ABCDEFGHIJKLMNOPQRSTUVWXYZ','abcdefghijklmnopqrstuvwxyz'),'notification')]";
        String deny;
        try {
            String id = waitForElementVisible(message, "Waiting for the Android notification permission dialog", 5)
                    .getAttribute("resource-id");
            deny = "id:" + id.replace("permission_message", "permission_deny_button");
        } catch (TimeoutException absent) {
            return;
        }
        org.openqa.selenium.WebElement action = waitForElementEnabled(deny,
                "Cannot dismiss the Android notification permission dialog", 10);
        driver.executeScript("mobile: clickGesture", java.util.Collections.singletonMap("elementId",
                ((org.openqa.selenium.remote.RemoteWebElement) action).getId()));
        waitForElementNotVisible(message, "Android notification permission dialog did not close", 10);
    }

    public void finishOnboardingToToday(Runnable afterAccountCreation) {
        waitForFirstElementPresent(new String[]{"id:"+P+"btnSignInAnonymous","id:"+P+"nav_graph_daily","id:"+P+"btnClose","id:"+P+"btnGotIt","id:"+P+"ivClose"},"App did not resume after the Android permission dialog",20);
        AndroidOnboardingPageObject onboarding=new AndroidOnboardingPageObject(driver);
        if(isElementVisible("id:"+P+"btnSignInAnonymous")) onboarding.completeNewUserJourneyToPaywall(Platform.getInstance().getOnboardingGoal());
        afterAccountCreation.run();
        onboarding.finishNewUserJourneyToToday();
        new AndroidDailyPlanPageObject(driver).openTodayTab();
    }
    public boolean notificationGranted() throws Exception {
        return AndroidDevice.adbForUiSettings(driver,"shell","dumpsys","package",Platform.getInstance().getAndroidAppPackage())
                .matches("(?s).*android\\.permission\\.POST_NOTIFICATIONS: granted=true.*");
    }
}
