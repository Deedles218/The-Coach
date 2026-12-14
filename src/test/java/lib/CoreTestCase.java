package lib;

import io.appium.java_client.InteractsWithApps;
import io.qameta.allure.Allure;
import io.appium.java_client.remote.SupportsRotation;
import io.qameta.allure.Step;
import io.qameta.allure.model.Label;
import lib.ui.CoachFlowPageObject;
import lib.ui.factories.CoachFlowPageObjectFactory;
import org.junit.Assert;
import org.junit.Assume;
import org.junit.AssumptionViolatedException;
import org.junit.Before;
import org.junit.Rule;
import org.junit.rules.TestRule;
import org.junit.runner.Description;
import org.junit.runners.model.Statement;
import org.openqa.selenium.ScreenOrientation;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.remote.RemoteWebDriver;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;


public class CoreTestCase {
    private static final ConcurrentMap<String, String> BLOCKED_TEST_CLASSES =
            new ConcurrentHashMap<String, String>();
    private static final ThreadLocal<CoreTestCase> ACTIVE_TEST = new ThreadLocal<>();
    protected RemoteWebDriver driver;
    private Description activeDescription;
    private String activeAllureTestUuid;
    private boolean appReinstalledDuringCleanup;
    private boolean accountDataRestored;
    private final Map<String, AccountUserDataSnapshot> accountSnapshots = new LinkedHashMap<>();
    private final Set<RemoteWebDriver> additionalAccountSessions =
            Collections.newSetFromMap(new IdentityHashMap<>());
    private Throwable lastCapturedFailure;
    private final Map<String, Integer> artifactCaptures = new HashMap<>();

    @Rule
    public TestRule sessionLifecycle = new TestRule() {
        @Override
        public Statement apply(final Statement base, final Description description) {
            return new Statement() {
                @Override
                public void evaluate() throws Throwable {
                    activeDescription = description;
                    activeAllureTestUuid = Allure.getLifecycle().getCurrentTestCase().orElse(null);
                    lastCapturedFailure = null;
                    String blockedReason = BLOCKED_TEST_CLASSES.get(description.getClassName());
                    Throwable primaryFailure = null;
                    boolean reportingEnabled = isAllureReportingEnabled();
                    String containerUuid = null;
                    if (reportingEnabled) {
                        AllureReportSupport.prepareTestCase(description);
                        containerUuid = AllureReportSupport.startTestContainerForCurrentTest();
                    }
                    String scenarioStep = reportingEnabled
                            ? AllureReportSupport.startScenario(description)
                            : null;
                    CoreTestCase previousTest = ACTIVE_TEST.get();
                    ACTIVE_TEST.set(CoreTestCase.this);
                    try {
                        Assume.assumeTrue(
                                "BLOCKED: Session state recovery failed earlier in this class: " + blockedReason,
                                blockedReason == null
                        );
                        base.evaluate();
                    } catch (Throwable failure) {
                        primaryFailure = failure;
                        blockClassAfterFailedRecovery(description, failure);
                        // Capture before teardown closes the Appium session. The
                        // previous TestWatcher ran after @After and saw driver=null.
                        if (reportingEnabled
                                && !(failure instanceof AssumptionViolatedException)
                                && lastCapturedFailure != failure) {
                            captureFailureArtifacts(failure, description);
                        }
                        addFailureTypeLabel(failure);
                        throw failure;
                    } finally {
                        if (reportingEnabled) {
                            AllureReportSupport.finishScenario(scenarioStep, primaryFailure);
                        }
                        String tearDownFixture = reportingEnabled
                                ? AllureReportSupport.startTearDown(containerUuid, "Remove driver and session")
                                : null;
                        Throwable recordedTeardownFailure = null;
                        try {
                            RestoringTestAction.run(CoreTestCase.this::tearDown,
                                    CoreTestCase.this::restoreAccountUserData);
                        } catch (Throwable teardownFailure) {
                            recordedTeardownFailure = teardownFailure;
                            blockClassAfterFailedRecovery(description, teardownFailure);
                            if (primaryFailure == null) {
                                if (reportingEnabled && lastCapturedFailure != teardownFailure) {
                                    AllureReportSupport.attachFailureContext(teardownFailure, description);
                                }
                                throw teardownFailure;
                            }
                            primaryFailure.addSuppressed(teardownFailure);
                            // Cleanup diagnostics must not replace the primary
                            // failure's diagnostic category.
                            addFailureTypeLabel(primaryFailure);
                        } finally {
                            if (reportingEnabled) {
                                AllureReportSupport.finishTearDown(containerUuid, tearDownFixture, recordedTeardownFailure);
                            }
                            activeDescription = null;
                            activeAllureTestUuid = null;
                            additionalAccountSessions.clear();
                            if (previousTest == null) ACTIVE_TEST.remove();
                            else ACTIVE_TEST.set(previousTest);
                        }
                    }
                }
            };
        }
    };

    @Before
    @Step("Run driver and session")
    public void setUp() throws Exception {
        Assume.assumeTrue(unsupportedPlatformMessage(), isPlatformSupported());
        TestData.validateTestIsolationMode();
        if (Platform.getInstance().isAndroid()) {
            TestData.validateAndroidRecoveryMode();
            TestData.validateAndroidAccountVariantIfConfigured();
        }
        if ("reinstall".equals(TestData.testIsolationMode())) {
            String appPath = Platform.getInstance().isIOS()
                    ? Platform.getInstance().getIOSAppPath()
                    : Platform.getInstance().getAndroidAppPath();
            Assert.assertTrue(
                    "TEST_ISOLATION_MODE=reinstall requires a platform app path",
                    appPath != null && !appPath.trim().isEmpty()
            );
        }
        driver = createDriver();
        createAllurePropertyFile();
        rotateScreenPortrait();
    }

    public void tearDown() {
        if (driver == null) return;
        appReinstalledDuringCleanup = false;
        try {
            RestoringTestAction.run(this::finishAccountSession, () -> {
                try {
                    driver.quit();
                } finally {
                    driver = null;
                }
            });
        } catch (RuntimeException failure) {
            throw failure;
        } catch (Exception failure) {
            throw new IllegalStateException("Account session cleanup failed", failure);
        }
    }

    private void finishAccountSession() throws Exception {
        try {
            RestoringTestAction.run(this::cleanupSessionForNextTest, () -> {
                restoreAccountUserData();
                reopenAfterAccountRestore();
            });
            reinstallApplicationIfConfigured();
        } catch (Exception | Error failure) {
            captureFailureArtifacts(failure, activeDescription);
            addFailureTypeLabel(failure);
            throw failure;
        }
    }

    /** Used by native auth and identity checks on the test's own driver. */
    public static void checkpointAuthenticatedAccount(RemoteWebDriver session, String verifiedEmail) {
        CoreTestCase test = ACTIVE_TEST.get();
        if (test != null && session != null
                && (test.driver == session || test.additionalAccountSessions.contains(session))) {
            test.saveAccountUserData(session, verifiedEmail, null);
        }
    }

    /** Register another Appium session after checking it is available for this test. */
    protected final void includeAdditionalAccountSession(RemoteWebDriver session) {
        additionalAccountSessions.add(java.util.Objects.requireNonNull(session));
    }

    /** Used after an API fixture has verified its attached preprod installation. */
    public static void checkpointPreparedAccount(String email, String uid) {
        CoreTestCase test = ACTIVE_TEST.get();
        if (test != null && test.driver != null
                && Boolean.parseBoolean(System.getProperty("coach.qa.userdata.enabled", "true"))) {
            test.saveVerifiedAccountUserData(test.driver, email, uid);
        }
    }

    /** Restore while the installation that owns the QA session is still available. */
    static void restoreBeforeTestFlightHandoff(RemoteWebDriver session) {
        CoreTestCase test = ACTIVE_TEST.get();
        if (test != null && test.driver == session) test.restoreAccountUserData();
    }

    /** Call after authentication and before the first scenario-specific mutation. */
    protected final void saveAccountUserData(String verifiedEmail) {
        saveAccountUserData(verifiedEmail, null);
    }

    protected final void saveAccountUserData(String email, String uid) {
        saveAccountUserData(driver, email, uid);
    }

    protected final boolean accountUserDataEnabled() {
        String configured = System.getProperty("coach.qa.userdata.enabled");
        return configured == null ? accountUserDataEnabledByDefault() : Boolean.parseBoolean(configured);
    }

    /** A prebuilt profile describes fixture setup, not its backend. */
    protected String accountUserDataEnvironment() {
        String environment = TestData.configuredFixtureEnvironment();
        if (environment == null || "prebuilt".equalsIgnoreCase(environment)) return null;
        return environment.toLowerCase(Locale.ROOT);
    }

    protected boolean accountUserDataEnabledByDefault() {
        String environment = accountUserDataEnvironment();
        if (environment != null) {
            if (!"prod".equals(environment) && !"preprod".equals(environment)) return false;
            if (Platform.getInstance().isIOS()) {
                String installed = AccountUserDataSnapshot.iosEnvironment(driver);
                if (installed != null && !installed.equals(environment)) {
                    throw new IllegalStateException("QA environment differs from the installed iOS bundle");
                }
            }
            return true;
        }
        if (Platform.getInstance().isAndroid()) {
            String reviewedApk = System.getenv("COACH_ANDROID_EVIDENCE_APK_SHA256");
            return reviewedApk != null && !reviewedApk.isEmpty();
        }
        return Platform.getInstance().isIOS() && AccountUserDataSnapshot.iosEnvironment(driver) != null;
    }

    /** Call after a scenario starts from Welcome and creates its own anonymous profile. */
    protected final void saveNewOnboardingAccountUserData() {
        if (!accountUserDataEnabled()) return;
        if (Platform.getInstance().isAndroid()) {
            saveFreshAndroidAccountUserData();
            return;
        }
        requireIOSPlatform();
        String uid;
        try {
            uid = SimulatorTestIdentity.currentUid();
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while reading the new iOS QA profile", failure);
        } catch (Exception failure) {
            throw new IllegalStateException("Cannot identify the new iOS QA profile", failure);
        }
        saveAccountUserData(null, uid);
    }

    /** Call when a case has just created its own anonymous Android profile. */
    protected final void saveFreshAndroidAccountUserData() {
        if (!accountUserDataEnabled()) return;
        Assert.assertTrue("A freshly installed Android app must own this anonymous profile",
                Platform.getInstance().isFreshAndroidInstallConfigured());
        accountSnapshots.computeIfAbsent("fresh-android",
                ignored -> AccountUserDataSnapshot.saveFreshAndroid(driver, accountUserDataEnvironment()));
    }

    private void saveAccountUserData(RemoteWebDriver session, String email, String uid) {
        if (!accountUserDataEnabled()) return;
        saveVerifiedAccountUserData(session, email, uid);
    }

    private void saveVerifiedAccountUserData(RemoteWebDriver session, String email, String uid) {
        String expectedEmail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        String expectedUid = uid == null ? "" : uid.trim();
        if (expectedEmail.isEmpty() && expectedUid.isEmpty()) {
            throw new IllegalStateException("Bind the prepared QA account to its email or dedicated Firebase UID");
        }
        String account = expectedEmail.isEmpty() ? expectedUid : expectedEmail;
        if (!accountSnapshots.containsKey(account)) {
            accountSnapshots.put(account, AccountUserDataSnapshot.save(
                    session, expectedEmail, expectedUid, accountUserDataEnvironment()));
        }
    }

    protected final boolean hasAccountUserDataSnapshot() {
        return !accountSnapshots.isEmpty();
    }

    protected final void restoreAccountUserData() {
        if (accountSnapshots.isEmpty()) return;
        List<AccountUserDataSnapshot> snapshots = new ArrayList<>(accountSnapshots.values());
        accountSnapshots.clear();
        Collections.reverse(snapshots);
        SessionStateRecoveryException recovery = null;
        for (AccountUserDataSnapshot snapshot : snapshots) {
            try {
                snapshot.restore();
            } catch (RuntimeException failure) {
                if (recovery == null) {
                    recovery = new SessionStateRecoveryException("The QA account snapshot could not be restored", failure);
                } else {
                    recovery.addSuppressed(failure);
                }
            }
        }
        if (recovery != null) throw recovery;
        accountDataRestored = true;
    }

    private void reopenAfterAccountRestore() {
        if (!accountDataRestored) return;
        if (appReinstalledDuringCleanup || "reinstall".equals(TestData.testIsolationMode())
                || Platform.getInstance().isFreshAndroidInstallConfigured()) {
            accountDataRestored = false;
            return;
        }
        reopenRestoredAccount();
    }

    /** Restore and refresh the app before the scenario checks its original state. */
    protected final void restoreAccountUserDataAndReopen() {
        restoreAccountUserData();
        reopenRestoredAccount();
    }

    private void reopenRestoredAccount() {
        if (!accountDataRestored) return;
        accountDataRestored = false;
        try {
            closeAndReopenCoachApplication();
        } catch (RuntimeException failure) {
            throw new SessionStateRecoveryException("The app could not be reopened after restoring QA account data", failure);
        }
    }

    protected void cleanupSessionForNextTest() {
        if (driver == null
                || (!"logout".equals(TestData.testIsolationMode())
                && !"reinstall".equals(TestData.testIsolationMode()))) {
            return;
        }

        if ("logout".equals(TestData.testIsolationMode())
                && Platform.getInstance().isFreshAndroidInstallConfigured()) {
            // Appium fullReset removes this installation on quit. Anonymous profiles have no Logout action.
            return;
        }

        CoachFlowPageObject coachFlow = CoachFlowPageObjectFactory.get(driver);
        if (coachFlow == null) {
            return;
        }
        // Android recovery can reinstall the app. Both platforms may need
        // the current SDK session to refresh authorization for restoration.
        restoreAccountUserData();
        if (Platform.getInstance().isAndroid()) {
            appReinstalledDuringCleanup =
                    new AndroidSessionStateController(driver, coachFlow).restoreWelcome();
            return;
        }

        if (Platform.getInstance().isIOS()) {
            try {
                coachFlow.cleanupForNextTest();
            } catch (Throwable recoveryFailure) {
                throw new SessionStateRecoveryException(
                        "iOS session recovery could not restore the entry state; dependent class scenarios are blocked",
                        recoveryFailure
                );
            }
        }
    }

    protected void reinstallApplicationIfConfigured() {
        if (driver == null
                || !"reinstall".equals(TestData.testIsolationMode())
                || appReinstalledDuringCleanup
                || !(driver instanceof InteractsWithApps)) {
            return;
        }

        String bundleId = Platform.getInstance().isIOS()
                ? Platform.getInstance().getIOSBundleId()
                : Platform.getInstance().getAndroidAppPackage();
        String appPath = Platform.getInstance().isIOS()
                ? Platform.getInstance().getIOSAppPath()
                : Platform.getInstance().getAndroidAppPath();
        InteractsWithApps apps = (InteractsWithApps) driver;
        if (apps.isAppInstalled(bundleId) && !apps.removeApp(bundleId)) {
            throw new IllegalStateException("Could not remove app before reinstall: " + bundleId);
        }
        apps.installApp(appPath);
    }

    private static void blockClassAfterFailedRecovery(Description description, Throwable failure) {
        Deque<Throwable> pending = new ArrayDeque<>();
        Set<Throwable> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        pending.add(failure);
        while (!pending.isEmpty()) {
            Throwable current = pending.removeFirst();
            if (!visited.add(current)) continue;
            if (current instanceof SessionStateRecoveryException) {
                BLOCKED_TEST_CLASSES.putIfAbsent(description.getClassName(),
                        DriverLogCollector.sanitize(current.getMessage()));
                return;
            }
            if (current.getCause() != null) pending.add(current.getCause());
            Collections.addAll(pending, current.getSuppressed());
        }
    }

    private void addFailureTypeLabel(Throwable failure) {
        // Allure 2.8 uses the teardown fixture as the root context during cleanup.
        String testUuid = activeAllureTestUuid != null
                ? activeAllureTestUuid : Allure.getLifecycle().getCurrentTestCase().orElse(null);
        if (testUuid == null) return;
        Allure.getLifecycle().updateTestCase(testUuid, result -> {
            result.getLabels().removeIf(label -> "failureType".equals(label.getName())
                    || "failureConfidence".equals(label.getName()));
            result.getLabels().add(new Label().setName("failureType").setValue(FailureClassifier.type(failure)));
            result.getLabels().add(new Label().setName("failureConfidence").setValue(FailureClassifier.confidence(failure)));
        });
    }

    private boolean isAndroidAccessibilityUnavailable(Throwable failure) {
        if (!Platform.getInstance().isAndroid() || failure == null) {
            return false;
        }
        if (String.valueOf(failure).contains("root AccessibilityNodeInfo")) {
            return true;
        }
        if (isAndroidAccessibilityUnavailable(failure.getCause())) {
            return true;
        }
        for (Throwable suppressed : failure.getSuppressed()) {
            if (isAndroidAccessibilityUnavailable(suppressed)) {
                return true;
            }
        }
        return false;
    }

    protected final boolean currentTestHasAnnotation(Class<? extends java.lang.annotation.Annotation> type) {
        return activeDescription != null && activeDescription.getAnnotation(type) != null;
    }

    protected boolean isPlatformSupported() {
        return true;
    }

    protected boolean isAllureReportingEnabled() {
        return true;
    }

    /** Opt in only for a scenario known not to display credential inputs. */
    protected boolean isFailureScreenshotSafeWithoutPageSource() {
        return false;
    }

    protected String unsupportedPlatformMessage() {
        return "Test does not support platform " + Platform.getInstance().getPlatformVar();
    }

    protected void requireMobilePlatform() {
        Assert.assertTrue("The Coach requires an iOS or Android driver",
                Platform.getInstance().isIOS() || Platform.getInstance().isAndroid());
    }

    protected void requireIOSPlatform() {
        Assert.assertTrue(
                "This The Coach mobile suite is iOS-only; run it with -Dplatform=ios",
                Platform.getInstance().isIOS()
        );
    }

    protected RemoteWebDriver createDriver() throws Exception {
        return Platform.getInstance().getDriver();
    }

    @Step("rotate Screen to Portrait mode")
    protected void rotateScreenPortrait() {
        if (driver instanceof SupportsRotation) {
            SupportsRotation driver = (SupportsRotation) this.driver;
            driver.rotate(ScreenOrientation.PORTRAIT);
        } else {
            System.out.println("Method rotateScreenPortrait() does nothing for platform " + Platform.getInstance().getPlatformVar());
        }

    }
    @Step("rotate Screen to Landscape mode")
    protected void rotateScreenLandscape() {
        if (driver instanceof SupportsRotation) {
            SupportsRotation driver = (SupportsRotation) this.driver;
            driver.rotate(ScreenOrientation.LANDSCAPE);
        } else {
            System.out.println("Method rotateScreenLandscape() does nothing for platform " + Platform.getInstance().getPlatformVar());
        }
    }

    @Step("Send mobile app to background")
    protected void backgroundApp(int seconds) {
        if (driver instanceof InteractsWithApps) {
            InteractsWithApps driver = (InteractsWithApps) this.driver;
            driver.runAppInBackground(Duration.ofSeconds(seconds));
        } else {
            System.out.println("Method backgroundApp() does nothing for platform " + Platform.getInstance().getPlatformVar());
        }
    }

    @Step("Close and reopen The Coach application")
    protected void closeAndReopenCoachApplication() {
        Assert.assertTrue(
                "Closing and reopening the application requires an Appium mobile driver",
                driver instanceof InteractsWithApps
        );

        String applicationId;
        if (Platform.getInstance().isIOS()) {
            applicationId = Platform.getInstance().getIOSBundleId();
        } else if (Platform.getInstance().isAndroid()) {
            applicationId = Platform.getInstance().getAndroidAppPackage();
        } else {
            Assert.fail("Close/reopen is only supported for a native mobile platform");
            return;
        }

        InteractsWithApps apps = (InteractsWithApps) driver;
        apps.terminateApp(applicationId);
        apps.activateApp(applicationId);
    }

    protected void openWikiWebPageForMobileWeb() {
        if (Platform.getInstance().isMw()) {
            driver.get("https://en.m.wikipedia.org");
        } else {
            System.out.println("Method openWikiWebPageForMobileWeb() does nothing for platform " + Platform.getInstance().getPlatformVar());
        }
    }

    protected final void captureFailureArtifacts(Throwable throwable, Description description) {
        lastCapturedFailure = throwable;
        String rawMethodName = description == null ? "unknown-test" : description.getMethodName();
        String baseName = safeArtifactName(rawMethodName);
        int capture = artifactCaptures.getOrDefault(baseName, 0) + 1;
        artifactCaptures.put(baseName, capture);
        String testName = capture == 1 ? baseName : baseName + "-capture-" + capture;
        String attachmentPrefix = isPreRestoreDescription(rawMethodName) ? "Pre-restore " : "";
        String attachmentSuffix = capture > 1 ? " (capture " + capture + ")" : "";
        Path screenshotsDirectory = Paths.get("target", "screenshots");
        Path pageSourceDirectory = Paths.get("target", "page-source");
        Path logsDirectory = Paths.get("target", "appium-logs");
        if (driver == null) {
            AllureReportSupport.attachFailureContext(throwable, description);
            addAllureAttachment(
                    attachmentPrefix + "Failure artifact capture note" + attachmentSuffix,
                    "text/plain",
                    "Appium session was not available; screenshot, page source and driver logs could not be captured."
                            .getBytes(StandardCharsets.UTF_8),
                    "txt"
            );
            return;
        }

        try {
            Files.createDirectories(screenshotsDirectory);
            Files.createDirectories(pageSourceDirectory);
            Files.createDirectories(logsDirectory);
        } catch (Exception directoryFailure) {
            attachArtifactCaptureError("artifact directories", directoryFailure);
        }

        // Persist the primary error and app logs before UI diagnostics can stall on a failed proxy.
        AllureReportSupport.attachFailureContext(throwable, description);
        try {
            String logs = collectDriverLogs();
            String failure = DriverLogCollector.sanitize(throwable == null ? "unknown failure" : throwable.toString());
            Path logPath = logsDirectory.resolve(testName + ".log");
            byte[] logBytes = (failure + "\n" + logs).getBytes(StandardCharsets.UTF_8);
            Files.write(logPath, logBytes);
            addAllureAttachment(
                    attachmentPrefix + "Failure Appium/driver log" + attachmentSuffix,
                    "text/plain",
                    logBytes,
                    "log"
            );
        } catch (Exception logFailure) {
            attachArtifactCaptureError("Appium/driver logs", logFailure);
        }

        String rawPageSource = null;
        String pageSource = null;
        String credentialPageSource = null;
        byte[] rawScreenshot = null;
        try {
            if (!(driver instanceof TakesScreenshot)) {
                throw new IllegalStateException("Driver does not support screenshots");
            }
            rawScreenshot = ((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES);
        } catch (Exception screenshotFailure) {
            attachArtifactCaptureError("failure screenshot", screenshotFailure);
        }

        try {
            if (isAndroidAccessibilityUnavailable(throwable)) {
                pageSource = "<hierarchy unavailable=\"UiAutomator2 could not read AccessibilityNodeInfo\"/>";
            } else {
                rawPageSource = driver.getPageSource();
                FailureClassifier.addPageEvidence(throwable, rawPageSource);
                pageSource = DriverLogCollector.sanitize(rawPageSource);
                if (isOtpScreenSource(rawPageSource)) {
                    // OTP may be exposed as four independent accessibility nodes.
                    pageSource = pageSource.replaceAll("((?:name|label|value|text)=\")[0-9](\")", "$1*$2");
                }
                pageSource = pageSource.replaceAll("<(redacted-[A-Za-z0-9_-]+)>", "&lt;$1&gt;");
                credentialPageSource = pageSource;
                if (Platform.getInstance().isAndroid()) {
                    pageSource = AndroidDiagnosticSource.sanitizeSystemWindows(pageSource);
                }
            }
            Path pageSourcePath = pageSourceDirectory.resolve(testName + ".xml");
            Files.write(pageSourcePath, pageSource.getBytes(StandardCharsets.UTF_8));
            addAllureAttachment(
                    attachmentPrefix + "Failure page source" + attachmentSuffix,
                    "text/xml",
                    pageSource.getBytes(StandardCharsets.UTF_8),
                    "xml"
            );
        } catch (Exception sourceFailure) {
            attachArtifactCaptureError("page source", sourceFailure);
        }

        if (rawScreenshot != null) {
            try {
                captureFailureScreenshot(
                        rawScreenshot,
                        rawPageSource,
                        credentialPageSource,
                        screenshotsDirectory,
                        testName,
                        attachmentPrefix,
                        attachmentSuffix
                );
            } catch (Exception screenshotFailure) {
                attachArtifactCaptureError("failure screenshot", screenshotFailure);
            }
        }

    }

    private void captureFailureScreenshot(
            byte[] rawScreenshot,
            String rawPageSource,
            String sanitizedPageSource,
            Path screenshotsDirectory,
            String testName,
            String attachmentPrefix,
            String attachmentSuffix
    ) throws Exception {
        if (rawPageSource == null || sanitizedPageSource == null) {
            if (isFailureScreenshotSafeWithoutPageSource()) {
                Files.write(screenshotsDirectory.resolve(testName + ".png"), rawScreenshot);
                addAllureAttachment(
                        attachmentPrefix + "Failure screenshot (page source unavailable)" + attachmentSuffix,
                        "image/png",
                        rawScreenshot,
                        "png"
                );
                return;
            }
            throw new IllegalStateException("Page source is unavailable for the credential safety check");
        }

        boolean credentialScreen = !rawPageSource.equals(sanitizedPageSource)
                || isOtpScreenSource(rawPageSource);
        byte[] screenshotBytes;
        String attachmentName;
        String fileName;
        if (!credentialScreen) {
            screenshotBytes = rawScreenshot;
            attachmentName = attachmentPrefix + "Failure screenshot" + attachmentSuffix;
            fileName = testName + ".png";
        } else if ((rawPageSource.contains("ENTER THE MAIL THAT IS LINKED TO YOUR ACCOUNT")
                || rawPageSource.contains("ENTER YOUR EMAIL TO SYNC YOUR PROGRESS AND SETTINGS"))
                && !isOtpScreenSource(rawPageSource)) {
            screenshotBytes = LoginFailureScreenshot.redact(
                    rawScreenshot,
                    rawPageSource
            );
            attachmentName = attachmentPrefix + "Failure screenshot (email and keyboard masked)" + attachmentSuffix;
            fileName = testName + "-redacted.png";
        } else {
            addAllureAttachment(
                    attachmentPrefix + "Failure screenshot security note" + attachmentSuffix,
                    "text/plain",
                    "Screenshot was intentionally omitted because the current screen contains credentials that cannot be safely masked."
                            .getBytes(StandardCharsets.UTF_8),
                    "txt"
            );
            return;
        }

        Path screenshotPath = screenshotsDirectory.resolve(fileName);
        Files.write(screenshotPath, screenshotBytes);
        addAllureAttachment(attachmentName, "image/png", screenshotBytes, "png");
    }

    private static boolean isPreRestoreDescription(String methodName) {
        if (methodName == null) {
            return false;
        }
        String lower = methodName.toLowerCase(java.util.Locale.ROOT);
        return lower.contains("beforerestore")
                || lower.contains("before-restore")
                || lower.contains("beforerecovery");
    }

    private static boolean isOtpScreenSource(String source) {
        return source.contains("ENTER SECURITY CODE")
                || source.contains("An email with a code has been sent to:")
                || source.toLowerCase(java.util.Locale.ROOT).contains("código de seguridad")
                || source.contains(":id/smsVerifyView");
    }

    private void attachArtifactCaptureError(String artifact, Exception failure) {
        String message = "Could not capture " + artifact + ": "
                + failure.getClass().getSimpleName() + ": "
                + DriverLogCollector.sanitize(failure.getMessage());
        System.err.println(message);
        addAllureAttachment(
                "Failure artifact capture note",
                "text/plain",
                message.getBytes(StandardCharsets.UTF_8),
                "txt"
        );
    }

    private void addAllureAttachment(
            String name,
            String contentType,
            byte[] content,
            String fileExtension
    ) {
        Allure.addAttachment(
                name,
                contentType,
                new ByteArrayInputStream(content),
                fileExtension
        );
    }

    private String collectDriverLogs() {
        return DriverLogCollector.collect(driver);
    }

    private String safeArtifactName(String value) {
        if (value == null || value.trim().isEmpty()) {
            return "unknown-test";
        }
        return value.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    private void createAllurePropertyFile() {
        String resultsDirectory = System.getProperty("allure.results.directory");
        if (resultsDirectory == null || resultsDirectory.trim().isEmpty()) {
            return;
        }

        File directory = new File(resultsDirectory);
        if (!directory.exists() && !directory.mkdirs()) {
            System.err.println("Cannot create Allure results directory: " + directory.getAbsolutePath());
            return;
        }

        Properties properties = new Properties();
        properties.setProperty("Platform", Platform.getInstance().getPlatformVar());
        properties.setProperty("Java", System.getProperty("java.version"));
        setEnvironmentCapability(properties, "Device", "appium:deviceName", "deviceName");
        setEnvironmentCapability(properties, "OS version", "appium:platformVersion", "platformVersion");
        setEnvironmentCapability(properties, "Automation driver", "appium:automationName", "automationName");
        if (Platform.getInstance().isIOS()) {
            properties.setProperty("Application", Platform.getInstance().getIOSBundleId());
        } else if (Platform.getInstance().isAndroid()) {
            properties.setProperty("Application", Platform.getInstance().getAndroidAppPackage());
        }
        String fixtureId = TestData.configuredFixtureId();
        if (fixtureId != null) {
            properties.setProperty("Smoke fixture", fixtureId);
        }
        String fixtureEnvironment = TestData.configuredFixtureEnvironment();
        if (fixtureEnvironment != null) {
            properties.setProperty("Fixture environment", fixtureEnvironment);
        }
        properties.setProperty("Test isolation", TestData.testIsolationMode());
        for (String key : new String[]{"runProfile", "appVersion", "appBuild", "testGitSha", "testGitDirty", "resetPolicy", "appVariant"}) {
            String value = System.getProperty("coach.run." + key);
            if (value != null) properties.setProperty(key, DriverLogCollector.sanitize(value));
        }
        setEnvironmentCapability(properties, "noReset", "appium:noReset", "noReset");
        setEnvironmentCapability(properties, "fullReset", "appium:fullReset", "fullReset");
        if (Platform.getInstance().isAndroid()) {
            properties.setProperty("App variant", TestData.androidAppVariant());
            properties.setProperty("Android recovery", TestData.androidRecoveryMode());
        }
        File environmentFile = new File(directory, "environment.properties");
        try (FileOutputStream output = new FileOutputStream(environmentFile)) {
            properties.store(output, "Test environment");
            AllureReportSupport.writeCategories(directory.toPath());
        } catch (IOException e) {
            System.err.println("Cannot write Allure environment file: " + e.getMessage());
        }
    }

    private void setEnvironmentCapability(Properties properties, String propertyName, String... capabilityNames) {
        if (driver == null) {
            return;
        }
        for (String capabilityName : capabilityNames) {
            Object value = driver.getCapabilities().getCapability(capabilityName);
            if (value != null && !value.toString().trim().isEmpty()) {
                properties.setProperty(propertyName, value.toString());
                return;
            }
        }
    }
}
