package lib;

/** Driver isolation shared only by navigation-tour scenarios and explicit account preparation. */
public abstract class DailyPlanTourTestCase extends IOSPreprodTestCase {
    @Override protected boolean accountUserDataEnabledByDefault() {
        // The parent runner holds the tour snapshot across the Maven process.
        return false;
    }

    @Override protected org.openqa.selenium.remote.RemoteWebDriver createDriver() throws Exception {
        boolean android = Platform.getInstance().isAndroid();
        String wdaUrl = System.getProperty("coach.tour.wdaUrl");
        if (!android && wdaUrl == null) return super.createDriver();
        // Platform's general Android factory does not expose a systemPort or autoLaunch=false.
        // A prepared tour must attach without implicit onboarding/reset or consuming a fresh launch.
        org.openqa.selenium.remote.DesiredCapabilities caps = new org.openqa.selenium.remote.DesiredCapabilities();
        caps.setCapability("platformName", android ? "Android" : "iOS"); caps.setCapability("appium:automationName", android ? "UiAutomator2" : "XCUITest");
        caps.setCapability("appium:udid", System.getProperty(android ? "android.udid" : "ios.udid"));
        caps.setCapability(android ? "appium:appPackage" : "appium:bundleId", android
                ? Platform.getInstance().getAndroidAppPackage() : Platform.getInstance().getIOSBundleId());
        caps.setCapability("appium:noReset", true); caps.setCapability("appium:fullReset", false);
        caps.setCapability("appium:autoLaunch", false); caps.setCapability("appium:shouldTerminateApp", false);
        caps.setCapability("appium:newCommandTimeout", 600);
        java.net.URL server = new java.net.URL(System.getProperty("appium.url"));
        if (android) {
            caps.setCapability("appium:systemPort", Integer.getInteger("coach.tour.driverPort", 8233));
            return new io.appium.java_client.android.AndroidDriver(server, caps);
        }
        // The general preprod helper hardcodes usePreinstalledWDA=true, which kills an externally
        // launched XCTest runner in this driver version. Scope external-WDA attach to this suite.
        caps.setCapability("appium:webDriverAgentUrl", wdaUrl); caps.setCapability("appium:usePreinstalledWDA", false);
        caps.setCapability("appium:wdaLocalPort", Integer.getInteger("ios.wdaLocalPort", 8134));
        caps.setCapability("appium:mjpegServerPort", Integer.getInteger("ios.mjpegServerPort", 9134));
        io.appium.java_client.ios.IOSDriver result = new io.appium.java_client.ios.IOSDriver(server, caps);
        result.setSetting("defaultActiveApplication", Platform.getInstance().getIOSBundleId());
        return result;
    }

    @Override protected void closeAndReopenCoachApplication() {
        if (!Platform.getInstance().isIOS()) {
            super.closeAndReopenCoachApplication();
            return;
        }
        String bundle = Platform.getInstance().getIOSBundleId();
        ((io.appium.java_client.InteractsWithApps)driver).terminateApp(bundle);
        java.util.Map<String,Object> options = new java.util.HashMap<>();
        options.put("bundleId", bundle);
        // Explicit empty arguments also clear a preceding test's first-visit launch override.
        // Individual hints retain their mutable stored flags.
        options.put("arguments", Boolean.getBoolean("coach.tour.iosFirstVisit")
                ? java.util.Arrays.asList("-dailyPlanOnboardingShownKey", "NO") : java.util.Collections.emptyList());
        driver.executeScript("mobile: launchApp", options);
    }

    @Override protected void cleanupSessionForNextTest() { }
}
