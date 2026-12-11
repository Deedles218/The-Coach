package tests;

import io.qameta.allure.Allure;
import io.qameta.allure.AllureLifecycle;
import lib.CoreTestCase;
import lib.SessionStateRecoveryException;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.Description;
import org.junit.runners.model.Statement;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.remote.RemoteWebDriver;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

public class FailureArtifactPreservationUnitTests {
    private static class Screen extends RemoteWebDriver implements TakesScreenshot {
        String state = "primary";
        Path expectedEarlyLog;
        @Override public String getPageSource() { return "<hierarchy state='" + state + "'/>"; }
        @Override public <X> X getScreenshotAs(OutputType<X> type) {
            if (expectedEarlyLog != null) Assert.assertTrue("Primary error must be persisted before taking a screenshot", Files.exists(expectedEarlyLog));
            return type.convertFromBase64Png("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aWQAAAABJRU5ErkJggg==");
        }
    }
    @Test public void primaryLogsAreSavedBeforePotentiallyBlockedUiDiagnostics() throws Exception {
        String name = "early-log-" + UUID.randomUUID();
        Harness harness = new Harness();
        harness.screen.expectedEarlyLog = Paths.get("target/appium-logs", name + ".log");
        harness.capture(name, "primary failure at qa@example.invalid code=7139");
        String log = new String(Files.readAllBytes(harness.screen.expectedEarlyLog), StandardCharsets.UTF_8);
        Assert.assertTrue(log.contains("primary failure"));
        Assert.assertFalse(log.contains("qa@example.invalid"));
        Assert.assertFalse(log.contains("7139"));
    }
    private static class Harness extends CoreTestCase {
        final Screen screen = new Screen();
        Harness() { driver = screen; }
        void cleanup() { cleanupSessionForNextTest(); }
        void capture(String name, String message) {
            captureFailureArtifacts(new AssertionError(message), Description.createTestDescription(getClass(), name));
        }
    }
    @Test public void fullResetSessionDoesNotTryToLogOutAnAnonymousProfile() {
        String[] keys = {"platform", "test.isolation.mode", "android.app", "android.fullReset", "android.noReset"};
        java.util.Map<String,String> previous = new java.util.HashMap<>();
        for (String key : keys) previous.put(key, System.getProperty(key));
        try {
            System.setProperty("platform", "android");
            System.setProperty("test.isolation.mode", "logout");
            System.setProperty("android.app", "/tmp/test-release.apk");
            System.setProperty("android.fullReset", "true");
            System.setProperty("android.noReset", "false");
            // This driver has no UI session. Any attempt to locate Profile/Logout would fail.
            new Harness().cleanup();
        } finally {
            for (String key : keys) {
                if (previous.get(key) == null) System.clearProperty(key);
                else System.setProperty(key, previous.get(key));
            }
        }
    }
    @Test public void cleanupCannotOverwriteThePrimaryFailureEvidence() throws Exception {
        String name = "artifact-preservation-" + UUID.randomUUID();
        Harness harness = new Harness();
        harness.capture(name, "primary failure");
        Path primary = Paths.get("target/page-source", name + ".xml");
        byte[] before = Files.readAllBytes(primary);
        harness.screen.state = "cleanup";
        harness.capture(name, "cleanup failure");
        Assert.assertArrayEquals(before, Files.readAllBytes(primary));
        Assert.assertTrue(new String(Files.readAllBytes(Paths.get("target/page-source", name + "-capture-2.xml")), StandardCharsets.UTF_8).contains("cleanup"));
        Assert.assertTrue(Files.exists(Paths.get("target/screenshots", name + ".png")));
        Assert.assertTrue(Files.exists(Paths.get("target/screenshots", name + "-capture-2.png")));
        Assert.assertTrue(new String(Files.readAllBytes(Paths.get("target/appium-logs", name + ".log")), StandardCharsets.UTF_8).contains("primary failure"));
    }

    @Test public void singleCaptureDoesNotDuplicateFailureContextAttachment() throws Exception {
        String name = "single-context-" + UUID.randomUUID();
        Harness harness = new Harness();
        String caseUuid = Allure.getLifecycle().getCurrentTestCase().orElse(null);
        Assert.assertNotNull(caseUuid);
        AtomicInteger beforeCount = new AtomicInteger();
        Allure.getLifecycle().updateTestCase(caseUuid, r -> beforeCount.set(countFailureContexts(r.getAttachments(), r.getSteps())));
        harness.capture(name, "single failure");
        AtomicInteger afterCount = new AtomicInteger();
        Allure.getLifecycle().updateTestCase(caseUuid, r -> afterCount.set(countFailureContexts(r.getAttachments(), r.getSteps())));
        Assert.assertEquals(1, afterCount.get() - beforeCount.get());
    }

    @Test public void cleanupFailureKeepsItsCategoryOnTheTestResult() throws Throwable {
        AllureLifecycle lifecycle = Allure.getLifecycle();
        String caseUuid = lifecycle.getCurrentTestCase().orElseThrow(AssertionError::new);
        SessionStateRecoveryException recoveryFailure =
                new SessionStateRecoveryException("Could not restore test account", null);
        CoreTestCase harness = new Harness() {
            @Override protected void cleanupSessionForNextTest() { throw recoveryFailure; }
        };
        Description description = Description.createTestDescription("tests.OfflineAllureRecovery", "failedCleanup");
        Statement successfulScenario = new Statement() {
            @Override public void evaluate() { }
        };
        try {
            harness.sessionLifecycle.apply(successfulScenario, description).evaluate();
            Assert.fail("The cleanup failure must still fail the test");
        } catch (SessionStateRecoveryException failure) {
            Assert.assertSame(recoveryFailure, failure);
        }
        lifecycle.updateTestCase(caseUuid, result -> Assert.assertTrue(result.getLabels().stream().anyMatch(
                label -> "failureType".equals(label.getName()) && "environment".equals(label.getValue()))));
    }

    private static int countFailureContexts(
            java.util.List<io.qameta.allure.model.Attachment> atts,
            java.util.List<io.qameta.allure.model.StepResult> steps
    ) {
        int count = 0;
        if (atts != null) {
            for (io.qameta.allure.model.Attachment a : atts) {
                if ("Failure context".equals(a.getName())) count++;
            }
        }
        if (steps != null) {
            for (io.qameta.allure.model.StepResult s : steps) {
                count += countFailureContexts(s.getAttachments(), s.getSteps());
            }
        }
        return count;
    }
}
