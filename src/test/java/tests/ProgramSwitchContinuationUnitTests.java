package tests;

import org.junit.Assert;
import org.junit.Test;

public class ProgramSwitchContinuationUnitTests {
    @Test public void sameAccountContractIsExplicitAndAnonymousModeIsPreserved() {
        String key = "coach.program.reinstallContract", previous = System.getProperty(key);
        try {
            System.clearProperty(key); Assert.assertFalse(ProgramSwitchFeatureTests.sameAccountReinstallConfigured());
            System.setProperty(key, "same-account"); Assert.assertTrue(ProgramSwitchFeatureTests.sameAccountReinstallConfigured());
        } finally { if (previous == null) System.clearProperty(key); else System.setProperty(key, previous); }
    }
    @Test public void anUnknownReinstallContractCannotSilentlyRunAnotherScenario() {
        String key = "coach.program.reinstallContract", previous = System.getProperty(key);
        try {
            System.setProperty(key, "same-acount");
            try { ProgramSwitchFeatureTests.sameAccountReinstallConfigured(); Assert.fail("Unknown contract was accepted"); }
            catch (IllegalArgumentException expected) { Assert.assertTrue(expected.getMessage().contains("Unknown program reinstall contract")); }
        } finally { if (previous == null) System.clearProperty(key); else System.setProperty(key, previous); }
    }
    @Test public void incompleteOrKnownBugOnlyStateCannotPass() {
        ProgramSwitchFeatureTests.ContinuationState state = new ProgramSwitchFeatureTests.ContinuationState();
        Assert.assertFalse(state.passed()); state.add("initial", "KNOWN_BUG", "APP-07"); Assert.assertFalse(state.passed());
    }
    @Test public void missingRequiredCheckCannotPass() {
        ProgramSwitchFeatureTests.ContinuationState state = new ProgramSwitchFeatureTests.ContinuationState("confirm");
        state.add("cancel", "PASS", "A preserved"); Assert.assertFalse(state.passed());
    }
    @Test public void strictModeRemainsTheDefault() {
        String key = "coach.program.continueAfterKnownEarlyTooltip", previous = System.getProperty(key);
        try { System.clearProperty(key); Assert.assertFalse(new ProgramSwitchFeatureTests().continuationEnabled()); }
        finally { if (previous == null) System.clearProperty(key); else System.setProperty(key, previous); }
    }
    @Test public void knownEarlyTooltipIsSeparateFromDownstreamSuccess() {
        ProgramSwitchFeatureTests.ContinuationState state = new ProgramSwitchFeatureTests.ContinuationState();
        state.add("initial", "KNOWN_BUG", "APP-07"); state.add("cancel", "PASS", "A preserved");
        Assert.assertTrue(state.passed()); Assert.assertEquals(2, state.events.size());
    }
    @Test public void aNewFailureCannotBecomeASuccessfulContinuation() {
        ProgramSwitchFeatureTests.ContinuationState state = new ProgramSwitchFeatureTests.ContinuationState();
        state.add("initial", "KNOWN_BUG", "APP-07"); state.add("confirmation", "FAIL", "Absent");
        Assert.assertFalse(state.passed());
    }
    @Test public void anUnexecutedRequiredActionCannotCountAsPassed() {
        ProgramSwitchFeatureTests.ContinuationState state = new ProgramSwitchFeatureTests.ContinuationState();
        state.add("cancel", "BLOCKED", "No dialog"); Assert.assertFalse(state.passed());
    }
}
