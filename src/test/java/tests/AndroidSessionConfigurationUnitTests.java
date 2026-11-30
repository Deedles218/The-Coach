package tests;

import lib.Platform;
import org.junit.Assert;
import org.junit.Test;
import org.openqa.selenium.remote.DesiredCapabilities;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

public class AndroidSessionConfigurationUnitTests {
    private boolean activationRequired(String requested, String current) throws Exception {
        Method method = Platform.class.getDeclaredMethod("shouldActivateAndroidApp", String.class, String.class);
        method.setAccessible(true);
        return (Boolean) method.invoke(Platform.getInstance(), requested, current);
    }
    @Test public void anAlreadyForegroundReleaseIsNotLaunchedAgain() throws Exception {
        for (String pkg : new String[]{"com.vamapps.thecoach", "com.vamapps.thecoach.forher"}) {
            Assert.assertFalse(activationRequired(pkg, pkg));
        }
    }
    @Test public void anotherCoachVariantOrBrowserRequiresActivation() throws Exception {
        Assert.assertTrue(activationRequired("com.vamapps.thecoach.forher", "com.vamapps.thecoach"));
        Assert.assertTrue(activationRequired("com.vamapps.thecoach", "com.android.chrome"));
    }
    @Test public void systemPermissionWindowsMustKeepTheirExistingActivity() throws Exception {
        for (String owner : new String[]{"com.android.permissioncontroller", "com.google.android.permissioncontroller", "com.android.systemui"}) {
            Assert.assertFalse(activationRequired("com.vamapps.thecoach", owner));
        }
    }
    private DesiredCapabilities capabilities(String configured) throws Exception {
        String previous = System.getProperty("android.newCommandTimeout");
        try {
            if (configured == null) System.clearProperty("android.newCommandTimeout");
            else System.setProperty("android.newCommandTimeout", configured);
            Method method = Platform.class.getDeclaredMethod("getAndroidDesiredCapabilities");
            method.setAccessible(true);
            return (DesiredCapabilities) method.invoke(Platform.getInstance());
        } finally {
            if (previous == null) System.clearProperty("android.newCommandTimeout");
            else System.setProperty("android.newCommandTimeout", previous);
        }
    }
    @Test public void animatedUiCanUseOnlyExplicitWaits() throws Exception {
        String previous = System.getProperty("android.waitForIdleTimeout");
        Method method = Platform.class.getDeclaredMethod("androidUiIdleTimeout");
        method.setAccessible(true);
        try {
            System.clearProperty("android.waitForIdleTimeout");
            Assert.assertEquals(1000, method.invoke(Platform.getInstance()));
            System.setProperty("android.waitForIdleTimeout", "0");
            Assert.assertEquals(0, method.invoke(Platform.getInstance()));
            System.setProperty("android.waitForIdleTimeout", "-1");
            try { method.invoke(Platform.getInstance()); Assert.fail("Invalid idle timeout accepted"); }
            catch (InvocationTargetException expected) { Assert.assertTrue(expected.getCause() instanceof IllegalArgumentException); }
        } finally {
            if (previous == null) System.clearProperty("android.waitForIdleTimeout"); else System.setProperty("android.waitForIdleTimeout", previous);
        }
    }
    @Test public void mailboxPollingFitsWithinTheDefaultIdleSessionBudget() throws Exception {
        Assert.assertEquals(300, capabilities(null).getCapability("newCommandTimeout"));
    }
    @Test public void aBrokenUiProxyHasABoundedConfigurableReadTimeout() throws Exception {
        String previous = System.getProperty("android.uiautomator2ServerReadTimeout");
        try {
            System.clearProperty("android.uiautomator2ServerReadTimeout");
            Assert.assertEquals(30000, capabilities(null).getCapability("uiautomator2ServerReadTimeout"));
            System.setProperty("android.uiautomator2ServerReadTimeout", "60000");
            Assert.assertEquals(60000, capabilities(null).getCapability("uiautomator2ServerReadTimeout"));
            System.setProperty("android.uiautomator2ServerReadTimeout", "0");
            try { capabilities(null); Assert.fail("An unbounded UI proxy timeout was accepted"); }
            catch (InvocationTargetException expected) { Assert.assertTrue(expected.getCause() instanceof IllegalArgumentException); }
        } finally {
            if (previous == null) System.clearProperty("android.uiautomator2ServerReadTimeout");
            else System.setProperty("android.uiautomator2ServerReadTimeout", previous);
        }
    }
    @Test public void anExplicitIdleTimeoutIsPropagatedToAppium() throws Exception {
        Assert.assertEquals(600, capabilities("600").getCapability("newCommandTimeout"));
    }
    @Test public void anUnboundedOrInvalidIdleTimeoutFailsBeforeSessionCreation() throws Exception {
        for (String value : new String[]{"0", "-1", "3601", "bad"}) {
            try { capabilities(value); Assert.fail("Invalid timeout accepted"); }
            catch (InvocationTargetException expected) { Assert.assertTrue(expected.getCause() instanceof IllegalArgumentException); }
        }
    }
}
