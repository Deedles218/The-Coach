package tests;

import lib.CoreTestCase;
import lib.SessionStateRecoveryException;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.Description;
import org.junit.runners.model.Statement;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.remote.RemoteWebDriver;

/** Offline regression checks: no driver, account, simulator or API requests. */
public class TestModelLifecycleUnitTests {
    @Test
    public void primaryFailureSurvivesTeardownFailure() {
        AssertionError primary = new AssertionError("fixture timeout");
        RuntimeException teardown = new IllegalStateException("session already gone");
        Throwable actual = evaluate(primary, teardown);
        Assert.assertSame(primary, actual);
        Assert.assertArrayEquals(new Throwable[]{teardown}, actual.getSuppressed());
    }

    @Test
    public void teardownFailureStillFailsSuccessfulScenario() {
        RuntimeException teardown = new IllegalStateException("cleanup failed");
        Assert.assertSame(teardown, evaluate(null, teardown));
    }

    @Test
    public void successfulLifecycleDoesNotInventFailure() {
        Assert.assertNull(evaluate(null, null));
    }

    @Test
    public void restoreFailureStillBlocksTheClassWhenCleanupAndQuitAlsoFail() throws Throwable {
        IllegalStateException cleanup = new IllegalStateException("Screen cleanup failed");
        SessionStateRecoveryException recovery = new SessionStateRecoveryException("QA restore unavailable", null);
        cleanup.addSuppressed(recovery);
        IllegalStateException quit = new IllegalStateException("Appium quit failed");
        CoreTestCase fixture = new CoreTestCase() {
            {
                driver = new RemoteWebDriver() {
                    @Override public String getPageSource() { return "<hierarchy/>"; }
                    @Override public <X> X getScreenshotAs(OutputType<X> target) { return null; }
                    @Override public void quit() { throw quit; }
                };
            }
            @Override protected boolean isAllureReportingEnabled() { return false; }
            @Override protected void cleanupSessionForNextTest() { throw cleanup; }
        };
        String className = "tests.OfflineRestoreAndQuitFixture";
        Statement body = new Statement() {
            @Override public void evaluate() { }
        };
        try {
            fixture.sessionLifecycle.apply(body, Description.createTestDescription(className, "failedRestoreAndQuit")).evaluate();
            Assert.fail("Cleanup must fail the first scenario");
        } catch (IllegalStateException failure) {
            Assert.assertSame(cleanup, failure);
            Assert.assertArrayEquals(new Throwable[]{recovery, quit}, failure.getSuppressed());
        }

        assertBlockedAfterRestore(className, "QA restore unavailable");
    }

    @Test
    public void failedRestoreInsideTheScenarioAlsoBlocksTheClass() throws Throwable {
        String className = "tests.OfflineExplicitRestoreFixture";
        CoreTestCase fixture = new CoreTestCase() {
            @Override protected boolean isAllureReportingEnabled() { return false; }
        };
        SessionStateRecoveryException recovery = new SessionStateRecoveryException("Restore before logout failed", null);
        Statement body = new Statement() {
            @Override public void evaluate() { throw recovery; }
        };
        try {
            fixture.sessionLifecycle.apply(body, Description.createTestDescription(className, "failedExplicitRestore")).evaluate();
            Assert.fail("Explicit restore must fail the first scenario");
        } catch (SessionStateRecoveryException failure) {
            Assert.assertSame(recovery, failure);
        }
        assertBlockedAfterRestore(className, "Restore before logout failed");
    }

    private static void assertBlockedAfterRestore(String className, String reason) throws Throwable {
        CoreTestCase next = new CoreTestCase() {
            @Override protected boolean isAllureReportingEnabled() { return false; }
        };
        Statement dependent = new Statement() {
            @Override public void evaluate() { Assert.fail("Dependent scenario must be blocked"); }
        };
        try {
            next.sessionLifecycle.apply(dependent, Description.createTestDescription(className, "next")).evaluate();
            Assert.fail("Dependent scenario must report an unmet precondition");
        } catch (org.junit.AssumptionViolatedException failure) {
            Assert.assertTrue(failure.getMessage().contains(reason));
        }
    }

    @Test
    public void failedRecoveryBlocksNextScenarioBeforeItsBody() throws Throwable {
        final boolean[] executed = {false};
        CoreTestCase fixture = new CoreTestCase() {
            @Override protected boolean isAllureReportingEnabled() { return false; }
            @Override public void tearDown() {
                throw new lib.SessionStateRecoveryException("Entry state could not be restored", null);
            }
        };
        Description description = Description.createTestDescription("tests.OfflineRecoveryFixture", "first");
        Statement successfulBody = new Statement() {
            @Override public void evaluate() { }
        };
        try {
            fixture.sessionLifecycle.apply(successfulBody, description).evaluate();
            Assert.fail("Recovery failure must fail the first scenario");
        } catch (lib.SessionStateRecoveryException expected) {
            // The recovery failure stays visible; only dependent scenarios are blocked.
        }
        CoreTestCase next = new CoreTestCase() {
            @Override protected boolean isAllureReportingEnabled() { return false; }
        };
        Statement nextBody = new Statement() {
            @Override public void evaluate() { executed[0] = true; }
        };
        try {
            next.sessionLifecycle.apply(nextBody,
                    Description.createTestDescription("tests.OfflineRecoveryFixture", "second")).evaluate();
            Assert.fail("Dependent scenario must be blocked");
        } catch (org.junit.AssumptionViolatedException expected) {
            Assert.assertTrue(expected.getMessage().contains("BLOCKED: Session state recovery"));
        }
        Assert.assertFalse("Blocked scenario must not create a driver or run its body", executed[0]);
    }

    private Throwable evaluate(final Throwable bodyFailure, final RuntimeException teardownFailure) {
        CoreTestCase fixture = new CoreTestCase() {
            @Override
            protected boolean isAllureReportingEnabled() {
                return false;
            }

            @Override
            public void tearDown() {
                if (teardownFailure != null) throw teardownFailure;
            }
        };
        Statement body = new Statement() {
            @Override
            public void evaluate() throws Throwable {
                if (bodyFailure != null) throw bodyFailure;
            }
        };
        try {
            fixture.sessionLifecycle.apply(body,
                    Description.createTestDescription(getClass(), "offline-fixture")).evaluate();
            return null;
        } catch (Throwable failure) {
            return failure;
        }
    }
}
