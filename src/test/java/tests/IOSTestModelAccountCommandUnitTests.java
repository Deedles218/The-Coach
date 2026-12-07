package tests;

import lib.TestModelFixtureSupport;
import lib.TestData;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

import java.util.LinkedHashMap;
import java.util.Map;

/** No device, process execution, account operations or evidence writes. */
public class IOSTestModelAccountCommandUnitTests {
    private static final String UID = "verifiedExistingAccount123456789";
    private final Map<String, String> original = new LinkedHashMap<>();

    @Before public void configure() {
        for (String key : new String[]{"coach.coa7949.email", "coach.coa7949.otp",
                "coach.existingProgress.email", "coach.existingProgress.otp"}) {
            original.put(key, System.getProperty(key));
            System.setProperty(key, "");
        }
        System.setProperty("coach.existingProgress.email", "fallback@example.invalid");
        System.setProperty("coach.existingProgress.otp", "123456");
    }

    @After public void restore() {
        for (Map.Entry<String, String> value : original.entrySet()) {
            if (value.getValue() == null) System.clearProperty(value.getKey());
            else System.setProperty(value.getKey(), value.getValue());
        }
    }

    private ProcessBuilder command(String device, String bundle) {
        return new TestModelFixtureSupport(null, "COA-7949")
                .existingAccountVerificationProcess(device, bundle, UID, TestData.existingProgressAccount());
    }

    @Test public void actualProductionAndPreprodBundlesAreForwardedForBothDeviceKinds() {
        for (String bundle : new String[]{"com.vamapps.The-Coach", "com.vamapps.The-Coach-for-her",
                "com.vamapps.preprod.The-Coach", "com.vamapps.preprod.The-Coach-for-her"}) {
            for (String device : new String[]{"00008030-000929442E01802E", "01234567-89AB-CDEF-0123-456789ABCDEF"}) {
                ProcessBuilder process = command(device, bundle);
                Assert.assertEquals(bundle, process.command().get(process.command().indexOf("--bundle") + 1));
                Assert.assertEquals(device, process.command().get(process.command().indexOf("--udid") + 1));
                Assert.assertEquals("COA-7949", process.command().get(process.command().indexOf("--case") + 1));
            }
        }
    }

    @Test public void requestedAccountEmailAndCurrentSdkAreBoundOnlyThroughEnvironment() {
        ProcessBuilder process = command("00008030-000929442E01802E", "com.vamapps.The-Coach-for-her");
        Assert.assertEquals("fallback@example.invalid", process.environment().get("COACH_COA7949_EMAIL"));
        Assert.assertEquals(UID, process.environment().get("COACH_COA7949_UID"));
        String args = process.command().toString();
        Assert.assertFalse(args.contains("fallback@example.invalid"));
        Assert.assertFalse(args.contains(UID));
        Assert.assertFalse(args.contains("123456"));
    }

    @Test public void explicitlySelectedDedicatedAccountCannotBeReplacedByFallback() {
        System.setProperty("coach.coa7949.email", "dedicated@example.invalid");
        System.setProperty("coach.coa7949.otp", "654321");
        Assert.assertEquals("dedicated@example.invalid", new TestModelFixtureSupport(null, "COA-7949")
                .existingAccountVerificationProcess("device", "bundle", UID, TestData.testModelAccount("COA-7949"))
                .environment().get("COACH_COA7949_EMAIL"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void missingRequestedAccountCannotVerifyAnySignedInUser() {
        new TestModelFixtureSupport(null, "COA-7949").existingAccountVerificationProcess("device", "bundle", UID, null);
    }

    @Test(expected = IllegalArgumentException.class)
    public void missingSdkCannotBuildAnUnboundAccountCheck() {
        new TestModelFixtureSupport(null, "COA-7949")
                .existingAccountVerificationProcess("device", "bundle", null, TestData.existingProgressAccount());
    }

    @Test(expected = IllegalStateException.class)
    public void accountVerificationCannotBeUsedForAnotherFixtureCase() {
        new TestModelFixtureSupport(null, "COA-8517")
                .existingAccountVerificationProcess("device", "bundle", UID, TestData.existingProgressAccount());
    }
}
