package lib;

import io.appium.java_client.ios.IOSDriver;
import org.junit.Assert;
import org.openqa.selenium.remote.DesiredCapabilities;
import org.openqa.selenium.remote.RemoteWebDriver;

import java.net.URL;
import java.util.Arrays;

/** Physical preprod runs attach to the installed app and preserve the test profile. */
public abstract class IOSPreprodTestCase extends CoreTestCase {
    @Override protected boolean accountUserDataEnabledByDefault() {
        return true;
    }

    @Override protected RemoteWebDriver createDriver() throws Exception {
        Platform platform = Platform.getInstance();
        requireIOSPlatform();
        PreparedMobileProfile.assertPreservationAllowed();
        Assert.assertTrue("Select the installed Him or Her iOS preprod app",
                platform.isTestFlightAttachConfigured() && Arrays.asList(
                        "com.vamapps.preprod.The-Coach", "com.vamapps.preprod.The-Coach-for-her"
                ).contains(platform.getIOSBundleId()));
        String device = System.getProperty("ios.udid", System.getenv("IOS_UDID"));
        Assert.assertTrue("Supply the leased physical iPhone UDID", device != null && !device.trim().isEmpty());
        DesiredCapabilities capabilities = new DesiredCapabilities();
        capabilities.setCapability("platformName", "iOS");
        capabilities.setCapability("appium:automationName", "XCUITest");
        capabilities.setCapability("appium:udid", device);
        capabilities.setCapability("appium:bundleId", platform.getIOSBundleId());
        capabilities.setCapability("appium:noReset", true);
        capabilities.setCapability("appium:fullReset", false);
        capabilities.setCapability("appium:autoLaunch", false);
        capabilities.setCapability("appium:usePreinstalledWDA", true);
        capabilities.setCapability("appium:wdaLocalPort", Integer.getInteger("ios.wdaLocalPort", 8100));
        capabilities.setCapability("appium:mjpegServerPort", Integer.getInteger("ios.mjpegServerPort", 9100));
        capabilities.setCapability("appium:newCommandTimeout", 1200);
        capabilities.setCapability("appium:skipLogCapture", true);
        String server = System.getProperty("appium.url", System.getenv("APPIUM_URL"));
        Assert.assertTrue("Supply the leased Appium URL", server != null && !server.trim().isEmpty());
        return new IOSDriver(new URL(server), capabilities);
    }
}
