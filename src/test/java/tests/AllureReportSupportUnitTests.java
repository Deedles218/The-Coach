package tests;

import io.qameta.allure.junit4.DisplayName;
import io.qameta.allure.model.Attachment;
import io.qameta.allure.model.Label;
import io.qameta.allure.model.Link;
import io.qameta.allure.model.Parameter;
import io.qameta.allure.model.StatusDetails;
import io.qameta.allure.model.StepResult;
import io.qameta.allure.model.TestResult;
import lib.AllureReportSupport;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.Description;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;

public class AllureReportSupportUnitTests {
    @Test
    public void displayNameHasPriorityOverMethodName() throws Exception {
        Method method = NamedScenario.class.getDeclaredMethod("testTechnicalMethodName");
        Description description = Description.createTestDescription(
                NamedScenario.class,
                method.getName(),
                method.getAnnotations()
        );

        Assert.assertEquals(
                "User can open Today after login",
                AllureReportSupport.readableTestName(description)
        );
    }

    @Test
    public void camelCaseFallbackProducesReadableScenarioName() {
        Description description = Description.createTestDescription(
                AllureReportSupportUnitTests.class,
                "test03Coa7950InvalidEmailIsRejected"
        );

        Assert.assertEquals(
                "COA 7950 Invalid Email Is Rejected",
                AllureReportSupport.readableTestName(description)
        );
    }

    @Test
    public void failureContextContainsActionAndSourceLocations() {
        AssertionError failure = new AssertionError("Continue must stay disabled");
        failure.setStackTrace(new StackTraceElement[]{
                new StackTraceElement("lib.ui.CoachFlowPageObject", "assertContinueDisabled", "CoachFlowPageObject.java", 412),
                new StackTraceElement("tests.CoachAuthorizationTests", "testInvalidEmail", "CoachAuthorizationTests.java", 73)
        });
        Description description = Description.createTestDescription(
                "tests.CoachAuthorizationTests",
                "testInvalidEmail"
        );

        String context = AllureReportSupport.failureContext(failure, description);

        Assert.assertTrue(context.contains("Scenario: Invalid Email"));
        Assert.assertTrue(context.contains("Failed action: Assert Continue Disabled"));
        Assert.assertTrue(context.contains("CoachFlowPageObject.java:412"));
        Assert.assertTrue(context.contains("Called from test: tests.CoachAuthorizationTests#testInvalidEmail"));
        Assert.assertTrue(context.contains("Failure type: assertion-mismatch"));
        Assert.assertTrue(context.contains("Classification confidence: needs-investigation"));
    }

    @Test
    public void defaultCategoriesAreWrittenAndCallerCategoriesArePreserved() throws Exception {
        Path directory = Files.createTempDirectory("coach-allure-categories-");
        Path categories = directory.resolve("categories.json");
        try {
            AllureReportSupport.writeCategories(directory);
            String defaults = new String(Files.readAllBytes(categories), StandardCharsets.UTF_8);
            Assert.assertTrue(defaults.contains("Blocked by a failed precondition"));
            Assert.assertTrue(defaults.contains("Assertion mismatch"));
            Files.write(categories, "[]".getBytes(StandardCharsets.UTF_8));
            AllureReportSupport.writeCategories(directory);
            Assert.assertEquals("[]", new String(Files.readAllBytes(categories), StandardCharsets.UTF_8));
        } finally {
            Files.deleteIfExists(categories);
            Files.deleteIfExists(directory);
        }
    }

    @Test
    public void compactFailureMessageStripsSeleniumCapabilitiesBoilerplate() {
        String raw = "Expected condition failed: Profile screen did not open\n"
                + " (tried for 10 second(s) with 250 milliseconds interval)\n"
                + "Build info: version: '4.13.0', revision: 'ba948ece5b*'\n"
                + "System info: os.name: 'Mac OS X'\n"
                + "Driver info: io.appium.java_client.android.AndroidDriver\n"
                + "Capabilities {appium:udid: RF8RC1A0REN}\n"
                + "Session ID: b6adbc68-17d5-4c48-bc70-6c0d314c8803";

        String compacted = AllureReportSupport.compactFailureMessage(raw);

        Assert.assertTrue(compacted.contains("Profile screen did not open"));
        Assert.assertFalse(compacted.contains("Build info:"));
        Assert.assertFalse(compacted.contains("Capabilities"));
        Assert.assertFalse(compacted.contains("Session ID:"));
    }

    @Test
    public void normalizeTestResultUnwrapsStartTestStepsAndNormalizesEpicsAndLinks() {
        StepResult inner = new StepResult().setName("Open login flow");
        StepResult redundantWrapper = new StepResult()
                .setName("Start test test01Login")
                .setAttachments(new java.util.ArrayList<>(Collections.singletonList(
                        new Attachment().setName("Wrapper note"))))
                .setSteps(new java.util.ArrayList<>(Collections.singletonList(inner)));
        StepResult scenario = new StepResult()
                .setName("Scenario: COA-7954 Login")
                .setAttachments(new java.util.ArrayList<>())
                .setSteps(new java.util.ArrayList<>(Collections.singletonList(redundantWrapper)));

        TestResult result = new TestResult()
                .setName("COA-7954 Login")
                .setStatusDetails(new StatusDetails()
                        .setMessage("TimeoutException: wait failed\nBuild info: version: '4.13.0'")
                        .setTrace("org.openqa.selenium.TimeoutException: full trace"))
                .setLabels(new java.util.ArrayList<>(Arrays.asList(
                        new Label().setName("epic").setValue("Daily Plan"),
                        new Label().setName("epic").setValue("The Coach Daily Plan")
                )))
                .setLinks(new java.util.ArrayList<>(Collections.singletonList(
                        new Link().setName("COA-9633").setType("issue")
                )))
                .setSteps(new java.util.ArrayList<>(Collections.singletonList(scenario)));

        AllureReportSupport.normalizeTestResult(result);

        Assert.assertEquals("TimeoutException: wait failed", result.getStatusDetails().getMessage());
        Assert.assertEquals("org.openqa.selenium.TimeoutException: full trace", result.getStatusDetails().getTrace());
        Assert.assertEquals(1, scenario.getSteps().size());
        Assert.assertEquals("Open login flow", scenario.getSteps().get(0).getName());
        Assert.assertEquals(1, scenario.getAttachments().size());

        long epicCount = result.getLabels().stream().filter(l -> "epic".equals(l.getName())).count();
        Assert.assertEquals(1, epicCount);
        Assert.assertEquals("The Coach Daily Plan", result.getLabels().get(0).getValue());

        Assert.assertEquals(2, result.getLinks().size());
        Assert.assertEquals("https://the-coach.atlassian.net/browse/COA-9633", result.getLinks().get(0).getUrl());
        Assert.assertEquals("https://the-coach.atlassian.net/browse/COA-7954", result.getLinks().get(1).getUrl());
    }

    @Test public void nestedFailureEvidenceKeepsTheCauseAndRemovesSecrets() {
        for (String platform : Arrays.asList("Android", "iOS")) {
            String raw = platform + " HTTP 503 qa+fresh@example.invalid Authorization: Bearer private-token\n"
                    + "Caused by: IOException password=\"private phrase\"\n\tat tests.Login.run(Login.java:42)";
            StepResult inner = new StepResult().setName("Open qa+fresh@example.invalid")
                    .setStatusDetails(new StatusDetails().setTrace(raw).setMessage(raw))
                    .setParameters(Arrays.asList(new Parameter().setName("otpCode").setValue("913784"),
                            new Parameter().setName("attempt").setValue("2")));
            TestResult result = new TestResult().setName("Contact qa+fresh@example.invalid")
                    .setSteps(Collections.singletonList(new StepResult().setSteps(Collections.singletonList(inner))))
                    .setParameters(Collections.singletonList(new Parameter().setName("accessToken").setValue("opaque")))
                    .setStatusDetails(new StatusDetails().setTrace(raw).setMessage(raw));
            AllureReportSupport.normalizeTestResult(result);
            for (StatusDetails details : Arrays.asList(result.getStatusDetails(), inner.getStatusDetails())) {
                for (String value : Arrays.asList(details.getTrace(), details.getMessage())) {
                    Assert.assertTrue(value.contains(platform + " HTTP 503"));
                    Assert.assertTrue(value.contains("Login.java:42"));
                    for (String secret : Arrays.asList("example.invalid", "private-token", "private phrase", "phrase")) {
                        Assert.assertFalse(secret, value.contains(secret));
                    }
                }
            }
            Assert.assertFalse(result.getName().contains("example.invalid"));
            Assert.assertFalse(inner.getName().contains("example.invalid"));
            Assert.assertEquals("[redacted]", result.getParameters().get(0).getValue());
            Assert.assertEquals("[redacted]", inner.getParameters().get(0).getValue());
            Assert.assertEquals("2", inner.getParameters().get(1).getValue());
        }
    }

    @Test public void failureContextPreservesComparisonAndMasksUnconfiguredCredentials() {
        String context = AllureReportSupport.failureContext(
                new org.junit.ComparisonFailure("token=fixture-secret", "Welcome", "Introduction"), null);
        Assert.assertFalse(context.contains("fixture-secret"));
        Assert.assertTrue(context.contains("Welcome"));
        Assert.assertTrue(context.contains("Introduction"));
    }

    private static class NamedScenario {
        @DisplayName("User can open Today after login")
        public void testTechnicalMethodName() {
        }
    }
}
