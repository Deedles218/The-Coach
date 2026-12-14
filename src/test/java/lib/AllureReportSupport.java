package lib;

import io.qameta.allure.Allure;
import io.qameta.allure.AllureLifecycle;
import io.qameta.allure.junit4.DisplayName;
import io.qameta.allure.model.Attachment;
import io.qameta.allure.model.FixtureResult;
import io.qameta.allure.model.Label;
import io.qameta.allure.model.Link;
import io.qameta.allure.model.Parameter;
import io.qameta.allure.model.Status;
import io.qameta.allure.model.StatusDetails;
import io.qameta.allure.model.StepResult;
import io.qameta.allure.model.TestResult;
import io.qameta.allure.model.TestResultContainer;
import org.junit.AssumptionViolatedException;
import org.junit.runner.Description;

import java.io.InputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Shared Allure conventions for readable scenarios and actionable failures. */
public final class AllureReportSupport {
    private static final String JIRA_BROWSE_URL = "https://the-coach.atlassian.net/browse/";
    private static final Pattern SELENIUM_ENV_TAIL = Pattern.compile(
            "(?s)\\r?\\n(?:Build info:|Driver info:|System info:|Capabilities \\{|Session ID:).*"
    );
    private static final Pattern REDUNDANT_START_TEST_STEP = Pattern.compile(
            "^Start test [A-Za-z0-9_]+$"
    );
    private static final Pattern COA_TICKET_PATTERN = Pattern.compile("\\bCOA[- ](\\d{3,6})\\b");
    private static final Map<String, String> EPIC_ALIASES = buildEpicAliases();

    private AllureReportSupport() {
    }

    private static Map<String, String> buildEpicAliases() {
        Map<String, String> aliases = new HashMap<>();
        aliases.put("Daily Plan", "The Coach Daily Plan");
        aliases.put("Today", "The Coach Daily Plan");
        aliases.put("Android Today", "The Coach Daily Plan");
        aliases.put("Lessons", "The Coach Daily Plan");
        aliases.put("The Coach Android Explore", "The Coach Explore");
        aliases.put("COA-9583 Program activation", "Program activation");
        aliases.put("The Coach authorization", "Authorization & Access");
        aliases.put("Account access", "Authorization & Access");
        aliases.put("The Coach Smoke", "Smoke");
        aliases.put("The Coach Android Smoke", "Smoke");
        aliases.put("The Coach iOS Smoke", "Smoke");
        aliases.put("The Coach Release Smoke", "Smoke");
        aliases.put("The Coach Profile", "Profile");
        aliases.put("The Coach Push permissions", "Push & Permissions");
        aliases.put("The Coach Push notifications", "Push & Permissions");
        aliases.put("Product onboarding", "Onboarding & Paywall");
        aliases.put("The Coach new-user onboarding", "Onboarding & Paywall");
        aliases.put("The Coach new-user onboarding paywall", "Onboarding & Paywall");
        aliases.put("The Coach male build", "The Coach for Him");
        aliases.put("The Coach PDF Guides", "Subscriptions & Purchases");
        aliases.put("The Coach StoreKit subscriptions", "Subscriptions & Purchases");
        aliases.put("The Coach Kegel exercises", "Kegel & Practices");
        return Collections.unmodifiableMap(aliases);
    }

    public static void prepareTestCase(Description description) {
        try {
            AllureLifecycle lifecycle = Allure.getLifecycle();
            if (!lifecycle.getCurrentTestCase().isPresent()) {
                return;
            }
            final String readableName = readableTestName(description);
            lifecycle.updateTestCase(result -> result.setName(readableName));
            addRunLabels(description);
        } catch (RuntimeException reportingFailure) {
            reportInfrastructureError("rename test", reportingFailure);
        }
    }

    private static void addRunLabels(Description description) {
        for (String key : new String[]{"runProfile", "appVersion", "appBuild", "testGitSha", "testGitDirty", "resetPolicy", "appVariant"}) {
            String value = System.getProperty("coach.run." + key);
            if (value != null && !value.trim().isEmpty()) {
                Allure.addLabels(new io.qameta.allure.model.Label()
                        .setName(key).setValue(DriverLogCollector.sanitize(value)));
            }
        }
        if (description != null && description.getClassName().startsWith("tests.HW.")) {
            Allure.addLabels(new io.qameta.allure.model.Label().setName("testScope").setValue("legacy"));
        }
    }

    public static void writeCategories(Path directory) throws java.io.IOException {
        Path categories = directory.resolve("categories.json");
        if (Files.exists(categories)) return;
        try (InputStream resource = AllureReportSupport.class.getResourceAsStream("/allure-categories.json")) {
            if (resource == null) throw new java.io.IOException("allure-categories.json resource is missing");
            Files.copy(resource, categories);
        }
    }

    public static String startScenario(Description description) {
        try {
            AllureLifecycle lifecycle = Allure.getLifecycle();
            if (!lifecycle.getCurrentTestCase().isPresent()) {
                return null;
            }

            String uuid = UUID.randomUUID().toString();
            lifecycle.startStep(uuid, new StepResult()
                    .setName("Scenario: " + readableTestName(description))
                    .setStart(System.currentTimeMillis()));
            return uuid;
        } catch (RuntimeException reportingFailure) {
            reportInfrastructureError("start scenario step", reportingFailure);
            return null;
        }
    }

    public static void addParameters(String... keyValues) {
        if (keyValues == null || keyValues.length < 2) {
            return;
        }
        try {
            AllureLifecycle lifecycle = Allure.getLifecycle();
            if (!lifecycle.getCurrentTestCase().isPresent()) {
                return;
            }
            Map<String, String> updates = new LinkedHashMap<>();
            for (int i = 0; i + 1 < keyValues.length; i += 2) {
                String key = keyValues[i];
                String value = keyValues[i + 1];
                if (key != null && !key.trim().isEmpty() && value != null) {
                    updates.put(key.trim(), DriverLogCollector.sanitize(value));
                }
            }
            if (updates.isEmpty()) {
                return;
            }
            lifecycle.updateTestCase(result -> {
                List<Parameter> params = result.getParameters();
                params.removeIf(p -> updates.containsKey(p.getName()));
                for (Map.Entry<String, String> entry : updates.entrySet()) {
                    params.add(new Parameter().setName(entry.getKey()).setValue(entry.getValue()));
                }
            });
        } catch (RuntimeException reportingFailure) {
            reportInfrastructureError("add parameters", reportingFailure);
        }
    }

    public static String startTestContainerForCurrentTest() {
        try {
            AllureLifecycle lifecycle = Allure.getLifecycle();
            if (!lifecycle.getCurrentTestCase().isPresent()) {
                return null;
            }
            String testCaseUuid = lifecycle.getCurrentTestCase().get();
            String containerUuid = UUID.randomUUID().toString();
            lifecycle.startTestContainer(new TestResultContainer()
                    .setUuid(containerUuid)
                    .setChildren(Collections.singletonList(testCaseUuid)));
            return containerUuid;
        } catch (RuntimeException reportingFailure) {
            reportInfrastructureError("start test container", reportingFailure);
            return null;
        }
    }

    public static String startTearDown(String containerUuid, String name) {
        if (containerUuid == null) {
            return null;
        }
        try {
            String fixtureUuid = UUID.randomUUID().toString();
            Allure.getLifecycle().startTearDownFixture(
                    containerUuid,
                    fixtureUuid,
                    new FixtureResult().setName(name).setStart(System.currentTimeMillis())
            );
            return fixtureUuid;
        } catch (RuntimeException reportingFailure) {
            reportInfrastructureError("start tear down fixture", reportingFailure);
            return null;
        }
    }

    public static void finishTearDown(String containerUuid, String fixtureUuid, Throwable failure) {
        AllureLifecycle lifecycle;
        try {
            lifecycle = Allure.getLifecycle();
        } catch (RuntimeException reportingFailure) {
            reportInfrastructureError("access lifecycle", reportingFailure);
            return;
        }
        if (fixtureUuid != null) {
            try {
                lifecycle.updateFixture(fixtureUuid, fixture -> {
                    fixture.setStatus(statusFor(failure));
                    sanitizeParameters(fixture.getParameters());
                    fixture.setSteps(unwrapAndNormalizeSteps(fixture.getSteps(), fixture.getAttachments()));
                    if (failure != null) {
                        fixture.setStatusDetails(new StatusDetails()
                                .setMessage(compactFailureMessage(failure))
                                .setTrace(sanitizedStackTrace(failure)));
                    }
                });
            } catch (RuntimeException reportingFailure) {
                reportInfrastructureError("update tear down fixture", reportingFailure);
            }
            try {
                lifecycle.stopFixture(fixtureUuid);
            } catch (RuntimeException reportingFailure) {
                reportInfrastructureError("stop tear down fixture", reportingFailure);
            }
        }
        if (containerUuid != null) {
            try {
                lifecycle.stopTestContainer(containerUuid);
                lifecycle.writeTestContainer(containerUuid);
            } catch (RuntimeException reportingFailure) {
                reportInfrastructureError("write test container", reportingFailure);
            }
        }
    }

    public static void finishScenario(String uuid, Throwable failure) {
        if (uuid == null) {
            return;
        }

        AllureLifecycle lifecycle;
        try {
            lifecycle = Allure.getLifecycle();
        } catch (RuntimeException reportingFailure) {
            reportInfrastructureError("access lifecycle", reportingFailure);
            return;
        }
        try {
            lifecycle.updateStep(uuid, step -> {
                step.setStatus(statusFor(failure));
                if (failure != null) {
                    step.setStatusDetails(new StatusDetails()
                            .setMessage(compactFailureMessage(failure))
                            .setTrace(sanitizedStackTrace(failure)));
                }
            });
        } catch (RuntimeException reportingFailure) {
            reportInfrastructureError("update scenario step", reportingFailure);
        }
        try {
            lifecycle.stopStep(uuid);
        } catch (RuntimeException reportingFailure) {
            reportInfrastructureError("stop scenario step", reportingFailure);
        }
    }

    public static String readableTestName(Description description) {
        if (description == null) {
            return "Unknown test";
        }

        DisplayName displayName = description.getAnnotation(DisplayName.class);
        if (displayName != null && !displayName.value().trim().isEmpty()) {
            return displayName.value().trim();
        }

        String methodName = description.getMethodName();
        if (methodName == null || methodName.trim().isEmpty()) {
            return humanizeIdentifier(description.getDisplayName());
        }
        return humanizeIdentifier(methodName);
    }

    public static String failureContext(Throwable failure, Description description) {
        StackTraceElement failureLocation = findFailureLocation(failure, null);
        StackTraceElement testLocation = findFailureLocation(
                failure,
                description == null ? null : description.getClassName()
        );

        StringBuilder context = new StringBuilder();
        context.append("Scenario: ").append(readableTestName(description)).append('\n');
        if (description != null) {
            context.append("Test: ").append(description.getClassName())
                    .append('#').append(description.getMethodName()).append('\n');
        }
        context.append("Failure: ")
                .append(failure == null ? "Unknown failure" : compactFailureMessage(failure))
                .append('\n');
        context.append("Failure type: ").append(FailureClassifier.type(failure)).append('\n');
        context.append("Classification confidence: ").append(FailureClassifier.confidence(failure)).append('\n');
        if (failureLocation != null) {
            context.append("Failed action: ")
                    .append(humanizeIdentifier(stripAspectJMethodSuffix(failureLocation.getMethodName())))
                    .append('\n');
            context.append("Failed at: ").append(formatLocation(failureLocation)).append('\n');
        }
        if (testLocation != null && !testLocation.equals(failureLocation)) {
            context.append("Called from test: ").append(formatLocation(testLocation)).append('\n');
        }
        context.append("See the red nested Allure step for the last reported user action.");
        return DriverLogCollector.sanitize(context.toString());
    }

    public static void attachFailureContext(Throwable failure, Description description) {
        try {
            byte[] context = failureContext(failure, description).getBytes(StandardCharsets.UTF_8);
            Allure.addAttachment(
                    "Failure context",
                    "text/plain",
                    new java.io.ByteArrayInputStream(context),
                    "txt"
            );
        } catch (RuntimeException reportingFailure) {
            reportInfrastructureError("attach failure context", reportingFailure);
        }
    }

    static String humanizeIdentifier(String value) {
        if (value == null || value.trim().isEmpty()) {
            return "Unknown test";
        }

        String readable = stripAspectJMethodSuffix(value.trim())
                .replaceFirst("^test(?=[A-Z0-9_])", "")
                .replaceFirst("^\\d+[_-]*", "")
                .replace('_', ' ')
                .replace('-', ' ')
                .replaceAll("([A-Z]+)([A-Z][a-z])", "$1 $2")
                .replaceAll("([a-z0-9])([A-Z])", "$1 $2")
                .replaceAll("([A-Za-z])([0-9])", "$1 $2")
                .replaceAll("([0-9])([A-Za-z])", "$1 $2")
                .replaceAll("\\s+", " ")
                .trim();

        if (!readable.isEmpty() && Character.isLowerCase(readable.charAt(0))) {
            readable = Character.toUpperCase(readable.charAt(0)) + readable.substring(1);
        }

        readable = readable
                .replaceAll("\\bCoa\\b", "COA")
                .replaceAll("\\bOtp\\b", "OTP")
                .replaceAll("\\bIos\\b", "iOS")
                .replaceAll("\\bPdf\\b", "PDF")
                .replaceAll("\\bFaq\\b", "FAQ")
                .replaceAll("\\bApi\\b", "API")
                .replaceAll("\\bUi\\b", "UI");
        return readable.isEmpty() ? "Unknown test" : readable;
    }

    private static Status statusFor(Throwable failure) {
        if (failure == null) {
            return Status.PASSED;
        }
        if (failure instanceof AssumptionViolatedException) {
            return Status.SKIPPED;
        }
        return failure instanceof AssertionError ? Status.FAILED : Status.BROKEN;
    }

    private static String sanitizedStackTrace(Throwable failure) {
        StringWriter trace = new StringWriter();
        failure.printStackTrace(new PrintWriter(trace));
        return DriverLogCollector.sanitize(trace.toString());
    }

    private static StackTraceElement findFailureLocation(Throwable failure, String requestedClass) {
        for (Throwable current = failure; current != null; current = current.getCause()) {
            for (StackTraceElement frame : current.getStackTrace()) {
                if (requestedClass != null) {
                    if (requestedClass.equals(frame.getClassName())) {
                        return frame;
                    }
                    continue;
                }
                if (isProjectFrame(frame)) {
                    return frame;
                }
            }
        }
        return failure == null || failure.getStackTrace().length == 0
                ? null
                : failure.getStackTrace()[0];
    }

    private static boolean isProjectFrame(StackTraceElement frame) {
        String className = frame.getClassName();
        return (className.startsWith("tests.") || className.startsWith("lib."))
                && !className.equals(CoreTestCase.class.getName())
                && !className.equals(AllureReportSupport.class.getName())
                && !className.contains("$AjcClosure");
    }

    private static String stripAspectJMethodSuffix(String methodName) {
        return methodName == null ? "unknown" : methodName.replaceFirst("_aroundBody\\d+$", "");
    }

    private static String formatLocation(StackTraceElement frame) {
        return frame.getClassName() + '#' + stripAspectJMethodSuffix(frame.getMethodName())
                + " (" + frame.getFileName() + ':' + frame.getLineNumber() + ')';
    }

    public static String compactFailureMessage(Throwable failure) {
        if (failure == null) {
            return "Unknown failure";
        }
        return compactFailureMessage(failure.toString());
    }

    public static String compactFailureMessage(String rawMessage) {
        if (rawMessage == null || rawMessage.trim().isEmpty()) {
            return "";
        }
        String sanitized = DriverLogCollector.sanitize(rawMessage);
        String compacted = SELENIUM_ENV_TAIL.matcher(sanitized).replaceFirst("").trim();
        return compacted.isEmpty() ? sanitized.trim() : compacted;
    }

    public static void normalizeTestResult(TestResult result) {
        if (result == null) {
            return;
        }
        if (result.getName() != null) result.setName(DriverLogCollector.sanitize(result.getName()));
        sanitizeParameters(result.getParameters());
        normalizeStatusDetails(result.getStatusDetails());
        result.setSteps(unwrapAndNormalizeSteps(result.getSteps(), result.getAttachments()));
        normalizeEpicsAndLinks(result);
    }

    private static void sanitizeParameters(List<Parameter> parameters) {
        if (parameters == null) return;
        for (Parameter parameter : parameters) {
            if (parameter == null || parameter.getValue() == null) continue;
            String name = parameter.getName();
            boolean secret = name != null && name.matches(
                    "(?i).*(password|secret|token|email|otp(?:code)?|api[_-]?key|uid|udid|authorization)$");
            parameter.setValue(secret ? "[redacted]" : DriverLogCollector.sanitize(parameter.getValue()));
        }
    }

    private static void normalizeStatusDetails(StatusDetails details) {
        if (details == null) {
            return;
        }
        if (details.getMessage() != null && !details.getMessage().isEmpty()) {
            details.setMessage(compactFailureMessage(details.getMessage()));
        }
        if (details.getTrace() != null) {
            details.setTrace(DriverLogCollector.sanitize(details.getTrace()));
        }
    }

    private static List<StepResult> unwrapAndNormalizeSteps(List<StepResult> steps, List<Attachment> parentAttachments) {
        if (steps == null || steps.isEmpty()) {
            return steps;
        }
        List<StepResult> normalized = new ArrayList<>();
        for (StepResult step : steps) {
            if (step == null) {
                continue;
            }
            if (step.getName() != null) step.setName(DriverLogCollector.sanitize(step.getName()));
            sanitizeParameters(step.getParameters());
            normalizeStatusDetails(step.getStatusDetails());
            List<StepResult> children = unwrapAndNormalizeSteps(step.getSteps(), step.getAttachments());
            step.setSteps(children);
            if (step.getName() != null
                    && REDUNDANT_START_TEST_STEP.matcher(step.getName()).matches()) {
                if (parentAttachments != null && step.getAttachments() != null && !step.getAttachments().isEmpty()) {
                    parentAttachments.addAll(step.getAttachments());
                }
                if (children != null && !children.isEmpty()) {
                    normalized.addAll(children);
                }
            } else {
                normalized.add(step);
            }
        }
        return normalized;
    }

    private static void normalizeEpicsAndLinks(TestResult result) {
        Set<String> discoveredTickets = new HashSet<>();
        collectTickets(result.getName(), discoveredTickets);

        List<Label> labels = result.getLabels();
        String testClass = null;
        boolean hasEpic = false;
        if (labels != null) {
            List<Label> deduplicated = new ArrayList<>();
            Set<String> seen = new HashSet<>();
            for (Label label : labels) {
                if (label == null) {
                    continue;
                }
                if ("testClass".equals(label.getName()) || "suite".equals(label.getName())) {
                    if (testClass == null) {
                        testClass = label.getValue();
                    }
                }
                if ("epic".equals(label.getName()) && label.getValue() != null) {
                    collectTickets(label.getValue(), discoveredTickets);
                    label.setValue(EPIC_ALIASES.getOrDefault(label.getValue(), label.getValue()));
                    hasEpic = true;
                }
                if ("feature".equals(label.getName()) && label.getValue() != null) {
                    collectTickets(label.getValue(), discoveredTickets);
                }
                String key = label.getName() + '\u0000' + label.getValue();
                if (seen.add(key)) {
                    deduplicated.add(label);
                }
            }
            if (!hasEpic) {
                String inferred = inferEpicFromTestClass(testClass);
                if (inferred != null) {
                    deduplicated.add(new Label().setName("epic").setValue(inferred));
                }
            }
            result.setLabels(deduplicated);
        }

        List<Link> links = result.getLinks();
        if (links == null) {
            links = new ArrayList<>();
            result.setLinks(links);
        }
        Set<String> existingIssueKeys = new HashSet<>();
        for (Link link : links) {
            if (link != null && "issue".equals(link.getType()) && link.getName() != null) {
                String normalizedKey = link.getName().trim().toUpperCase(java.util.Locale.ROOT).replace(' ', '-');
                link.setName(normalizedKey);
                if (link.getUrl() == null || link.getUrl().trim().isEmpty()) {
                    link.setUrl(JIRA_BROWSE_URL + normalizedKey);
                }
                existingIssueKeys.add(normalizedKey);
            }
        }
        for (String ticket : discoveredTickets) {
            if (existingIssueKeys.add(ticket)) {
                links.add(new Link()
                        .setName(ticket)
                        .setType("issue")
                        .setUrl(JIRA_BROWSE_URL + ticket));
            }
        }
    }

    private static void collectTickets(String text, Set<String> target) {
        if (text == null || text.isEmpty()) {
            return;
        }
        Matcher matcher = COA_TICKET_PATTERN.matcher(text);
        while (matcher.find()) {
            target.add("COA-" + matcher.group(1));
        }
    }

    private static String inferEpicFromTestClass(String testClass) {
        if (testClass == null || testClass.isEmpty()) {
            return null;
        }
        if (testClass.contains("Email")) {
            return "Authorization & Access";
        }
        if (testClass.contains("PushPermission") || testClass.contains("PushNotification")) {
            return "Push & Permissions";
        }
        if (testClass.contains("Release") || testClass.contains("Update")) {
            return "Release & Updates";
        }
        if (testClass.contains("Cart") || testClass.contains("Purchase")) {
            return "Subscriptions & Purchases";
        }
        if (testClass.contains("TestModel")) {
            return "Test Model";
        }
        if (testClass.contains("Program")) {
            return "Program activation";
        }
        if (testClass.contains("Bookmarks")) {
            return "The Coach Daily Plan";
        }
        return null;
    }

    private static void reportInfrastructureError(String action, RuntimeException failure) {
        System.err.println("Allure could not " + action + ": " + failure.getClass().getSimpleName());
    }
}
