package tests;

import lib.DriverLogCollector;
import org.junit.Assert;
import org.junit.Test;
import org.openqa.selenium.logging.LogEntries;
import org.openqa.selenium.logging.LogEntry;
import org.openqa.selenium.remote.RemoteWebDriver;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

public class DriverLogCollectorUnitTests {
    @Test(timeout = 2000) public void largeDiagnosticTokensDoNotDelayEmailRedaction() {
        char[] token = new char[250000];
        Arrays.fill(token, 'a');
        String prefix = new String(token);
        String source = prefix + " qa+fresh@example.invalid tail@example.invalid";
        Assert.assertEquals(prefix + " <redacted-email> <redacted-email>", DriverLogCollector.sanitize(source));
    }

    @Test public void booleanAccessibilityPasswordFlagsAreNotCredentials() {
        String source = "<node password=\"false\" text=\"Today\"/><node password='true' text=''/ >";
        Assert.assertEquals(source, DriverLogCollector.sanitize(source));
        Assert.assertFalse(DriverLogCollector.sanitize("password=private-mail-secret").contains("private-mail-secret"));
    }
    @Test public void androidLogCaptureDoesNotDependOnTheFailedAppiumProxy() {
        String previous = System.getProperty("platform");
        try {
            System.setProperty("platform", "android");
            org.openqa.selenium.remote.RemoteWebDriver brokenProxy = new org.openqa.selenium.remote.RemoteWebDriver() {
                @Override public org.openqa.selenium.WebDriver.Options manage() {
                    throw new AssertionError("Android diagnostics must not call the Appium log proxy");
                }
            };
            Assert.assertTrue(DriverLogCollector.collect(brokenProxy).contains("App logcat unavailable"));
        } finally {
            if (previous == null) System.clearProperty("platform"); else System.setProperty("platform", previous);
        }
    }
    @Test public void serializesRecordsInsteadOfTheLogEntriesObjectIdentity() {
        String text = DriverLogCollector.format(new LogEntries(Arrays.asList(
                new LogEntry(Level.WARNING, 17L, "Firebase network unavailable"),
                new LogEntry(Level.SEVERE, 23L, "Connection timed out"))));
        Assert.assertTrue(text.contains("17 WARNING Firebase network unavailable"));
        Assert.assertTrue(text.contains("23 SEVERE Connection timed out"));
        Assert.assertFalse(text.contains("LogEntries@"));
    }

    @Test public void masksNewMailboxCredentialsAndUnconfiguredAuthTokens() {
        String text = DriverLogCollector.sanitize("qa+fresh@example.invalid code=7139 text=7391 "
                + "Authorization: FirebaseToken opaque-secret refresh_token=refresh-secret "
                + "password=mailbox-secret eyJheader.eyJpayload.signature HTTP 503");
        for (String secret : new String[]{"example.invalid", "7139", "7391", "opaque-secret", "refresh-secret",
                "mailbox-secret", "eyJheader"}) Assert.assertFalse(secret, text.contains(secret));
        Assert.assertTrue("Network status must remain useful", text.contains("HTTP 503"));
    }

    @Test public void handlesAuthHeadersQuerySecretsAndDriverIdentifiers() {
        String text = DriverLogCollector.sanitize("Authorization: Basic YXBwOnBhc3M=\n"
                + "GET /status?token=opaque&stage=3 api_key=qwerty\n"
                + "appium:udid: phone-serial, Session ID: private-session\n"
                + "password='several words' HTTP 401");
        for (String secret : new String[]{"YXBw", "opaque", "qwerty", "phone-serial", "private-session", "words"}) {
            Assert.assertFalse(secret, text.contains(secret));
        }
        Assert.assertTrue(text.contains("&stage=3"));
        Assert.assertTrue(text.contains("HTTP 401"));
    }

    @Test public void boundedOutputRetainsTheMostRecentFailure() {
        List<LogEntry> entries = new ArrayList<>();
        for (int n = 0; n < 1600; n++) entries.add(new LogEntry(Level.INFO, n, "event-" + n));
        String text = DriverLogCollector.format(new LogEntries(entries));
        Assert.assertFalse(text.contains(" event-0\n"));
        Assert.assertTrue(text.contains("event-1599\n"));
        Assert.assertEquals(1500, text.split("\n").length);
    }

    @Test public void anonymousFirebaseIdsAreMaskedWhileAndroidProcessIdsRemainUseful() {
        String text = DriverLogCollector.sanitize("uid=AnonymousFirebaseUser0007 user_id=NewFirebaseIdentity0008 uid=10123 pid=4567");
        Assert.assertFalse(text.contains("AnonymousFirebaseUser0007"));
        Assert.assertFalse(text.contains("NewFirebaseIdentity0008"));
        Assert.assertTrue(text.contains("uid=10123 pid=4567"));
    }

    @SuppressWarnings("unchecked")
    private String[] continuedBinding(String firstSerial,String firstPackage,boolean firstBound) throws Exception {
        Field field=DriverLogCollector.class.getDeclaredField("SCOPES");field.setAccessible(true);
        Map<RemoteWebDriver,Object> scopes=(Map<RemoteWebDriver,Object>)field.get(null);
        Class<?> type=Class.forName("lib.DriverLogCollector$Scope");
        Constructor<?> constructor=type.getDeclaredConstructor(String.class,String.class,String.class,String.class);
        constructor.setAccessible(true);
        RemoteWebDriver previous=new RemoteWebDriver(){},replacement=new RemoteWebDriver(){};
        try {
            if(firstBound)scopes.put(previous,constructor.newInstance(firstSerial,firstPackage,"10101","1000.000"));
            scopes.put(replacement,constructor.newInstance("approved-phone","com.vamapps.thecoach","20202","2000.000"));
            DriverLogCollector.continueAndroidSession(previous,replacement);
            Object result=scopes.get(replacement);
            Field uid=type.getDeclaredField("uid"),since=type.getDeclaredField("since");
            uid.setAccessible(true);since.setAccessible(true);
            return new String[]{(String)uid.get(result),(String)since.get(result)};
        } finally {scopes.remove(previous);scopes.remove(replacement);}
    }
    @Test public void reattachIncludesTheLaunchGapWithTheReplacementApkUid() throws Exception {
        Assert.assertArrayEquals(new String[]{"20202","1000.000"},
                continuedBinding("approved-phone","com.vamapps.thecoach",true));
    }
    @Test public void anotherDeviceCannotWidenTheLogcatInterval() throws Exception {
        Assert.assertArrayEquals(new String[]{"20202","2000.000"},
                continuedBinding("another-phone","com.vamapps.thecoach",true));
    }
    @Test public void theOtherAppVariantCannotWidenTheLogcatInterval() throws Exception {
        Assert.assertArrayEquals(new String[]{"20202","2000.000"},
                continuedBinding("approved-phone","com.vamapps.thecoach.forher",true));
    }
    @Test public void missingOldDiagnosticsKeepTheNewSessionBinding() throws Exception {
        Assert.assertArrayEquals(new String[]{"20202","2000.000"},
                continuedBinding("approved-phone","com.vamapps.thecoach",false));
    }
}
