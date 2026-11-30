package tests;

import io.appium.java_client.InteractsWithApps;
import io.qameta.allure.Feature;
import io.qameta.allure.Issue;
import io.qameta.allure.Issues;
import lib.AndroidDevice;
import lib.EmailEnforcementFixture.Stage;
import lib.Platform;
import lib.RestoringTestAction;
import lib.TestData;
import lib.UpdateEvidence;
import lib.ui.android.AndroidEmailEnforcementPageObject;
import lib.ui.android.AndroidOnboardingPageObject;
import lib.ui.android.AndroidProgramSelectionPageObject;
import org.junit.Assert;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.Description;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.openqa.selenium.support.ui.FluentWait;

/** Disposable anonymous installations; OTP cases may attach an explicitly prepared mandatory form. */
@Feature("COA-9619 Android email release regression")
public class AndroidEmailReleaseRegression extends EmailReleaseRegression {
    private static final String HIM = "com.vamapps.thecoach";
    private static final String HER = "com.vamapps.thecoach.forher";
    private static final String ACTIVITY = "com.vamapps.thecoach.MainActivity";
    private String app;
    private String serial;
    private String goal;
    private String previousLocale;
    private AndroidEmailEnforcementPageObject screen;
    private AndroidOnboardingPageObject onboarding;
    private boolean rebindAfterLaunch;
    private String screenLanguage = "en";
    private Stage preparedStage;

    @Before
    @Override
    public void setUp() throws Exception {
        Assume.assumeTrue(unsupportedPlatformMessage(), isPlatformSupported());
        app = Platform.getInstance().getAndroidAppPackage();
        serial = AndroidDevice.emailRegressionSerial();
        Assert.assertTrue("Use the Him or Her release package", HIM.equals(app) || HER.equals(app));
        Assert.assertEquals("Keep the test installation during Appium teardown", "logout", TestData.testIsolationMode());
        Assert.assertNull("Run the release scenario with a preinstalled APK", Platform.getInstance().getAndroidAppPath());
        Assert.assertFalse("The release scenario manages its own installation lifecycle",
                Boolean.parseBoolean(System.getProperty("android.fullReset", System.getenv("ANDROID_FULL_RESET")))
                        || !Boolean.parseBoolean(System.getProperty("android.noReset",
                                System.getenv("ANDROID_NO_RESET") == null ? "true" : System.getenv("ANDROID_NO_RESET"))));
        preparedStage = preparedStageFor(System.getProperty("coach.emailRelease.preparedStage", ""),
                testName.getMethodName());
        goal = lib.ui.OnboardingGoal.fromConfiguredValue(Platform.getInstance().getOnboardingGoal()).getDisplayName();
        validateLanguage(HER.equals(app) ? "en|es|fr" : "en|es|fr|de|it");
        Map<String, String> installed = installedBuild();
        Assert.assertEquals("Install the release APK requested by the regression scenario",
                requiredProperty("coach.emailRelease.version"), installed.get("version"));
        UpdateEvidence.attachBuild("Android email regression", installed.get("version"), installed.get("build"));
        previousLocale = currentAppLocale();
        try {
            // The release onboarding helpers use the verified English questionnaire.
            if (preparedStage == null) clearTestInstallation();
            setAppLocale("en-US");
            launch();
            super.setUp();
            onboarding = new AndroidOnboardingPageObject(driver);
            useScreen("en");
        } catch (Exception | AssertionError failure) {
            restoreAppLocale(failure);
            throw failure;
        }
    }

    @Override protected boolean isPlatformSupported() { return Platform.getInstance().isAndroid(); }

    @Override protected AndroidEmailEnforcementPageObject screen() { return screen; }

    @Override protected int defaultFirstRequestLaunch() { return 3; }

    /** Keep the historical selector; COA-9700 itself explicitly excludes Android. */
    @Test @Issues({@Issue("COA-9619"), @Issue("COA-9764")})
    @Override public void testCoa9700UpdatePreservesAnAlreadyDisplayedFirstRequest() throws Exception {
        super.testCoa9700UpdatePreservesAnAlreadyDisplayedFirstRequest();
    }

    /** COA-9701 is iOS-only; Android progression and dismissal use their own issues. */
    @Test @Issues({@Issue("COA-9619"), @Issue("COA-9782"), @Issue("COA-9764"),
            @Issue("COA-9765"), @Issue("COA-9766")})
    @Override public void testCoa9782FirstRequestAndProgressiveDismissal() throws Exception {
        super.testCoa9782FirstRequestAndProgressiveDismissal();
    }

    static Stage preparedStageFor(String value, String method) {
        if (value.trim().isEmpty()) return null;
        Assert.assertTrue("A prepared OTP fixture must be mandatory N or E3", "N".equals(value) || "E3".equals(value));
        Assert.assertTrue("Prepared mandatory fixtures are only for OTP/layout cases, never new-user or upgrade timing",
                java.util.Arrays.asList("testCoa9761ConfirmedEmailDoesNotReappearOnLaunchOrLogin",
                        "testCoa9762ResendKeepsOtpAndDeliversAnotherEmail", "testCoa9767ChangeEmailClearsInput",
                        "testCoa9768SupportDoesNotOverlapOtp", "testCoa9806BackFromExistingAccountAllowsAnotherEmail",
                        "testCoa9807ExistingAccountCopyInSpanish").contains(method));
        return Stage.valueOf(value);
    }

    @Override protected Stage prepareMandatoryStage() throws Exception {
        if (preparedStage == null) return super.prepareMandatoryStage();
        screen().assertStage(preparedStage);
        if (preparedStage == Stage.N) Assert.assertFalse("Prepared N fixture already has a later-stage warning",
                screen().isElementVisible("id:" + app + ":id/tvLoseAccessWarning"));
        screen().assertEmptyEmail();
        io.qameta.allure.Allure.addAttachment("Prepared mandatory fixture",
                "Existing " + preparedStage + " on the explicitly selected device and verified release; empty email confirmed in UI.");
        return preparedStage;
    }

    @Override protected boolean allowE3Preparation() {
        // OTP/layout cases use N by default and may explicitly prepare E3 by cold launches.
        // Genuine old-release accounts belong to the separate upgrade scenarios.
        return Boolean.parseBoolean(System.getProperty("coach.emailRelease.allowE3Preparation", "false"));
    }

    @Override protected void prepareFirstOptionalRequest() {
        int maximum = Integer.getInteger("coach.emailRelease.preparationMaxLaunches", 6);
        Assert.assertTrue("Supply 1..8 cold launches for OTP fixture preparation", maximum >= 1 && maximum <= 8);
        for (int launch = 1; launch <= maximum; launch++) {
            coldLaunch();
            screen().reachDailyWithoutDismissingRequest();
            if (screen().waitForOptionalRequestOrDaily()) return;
        }
        Assert.fail("No optional email request appeared after " + maximum
                + " cold launches; this anonymous profile is not an eligible OTP fixture");
    }

    @Override protected void startNewUserOnboarding() {
        screen.startFromPurchaseLogin();
        finishOnboarding(true);
    }

    @Override protected void installUpdate() throws Exception {
        installInPlace("coach.emailRelease.updateApk", "coach.emailRelease.version");
    }

    @Override protected void switchLanguage(String language) throws Exception {
        setAppLocale("es".equals(language) ? "es-ES" : language);
        useScreen(language);
        coldLaunch();
    }

    @Override protected void returnToWelcomeForLogin() throws Exception {
        clearTestInstallation();
        setAppLocale("en-US");
        launch();
        reattachUiAutomationToRunningRelease();
    }

    private void preparePreviousRelease() throws Exception {
        // This is the old installation's initial fixture, not an in-place downgrade of new app data.
        ((InteractsWithApps) driver).terminateApp(app);
        io.qameta.allure.Allure.addAttachment("App logs before previous APK installation", lib.DriverLogCollector.collect(driver));
        org.openqa.selenium.remote.RemoteWebDriver previous = driver;
        driver.quit();
        Assert.assertTrue("Could not remove the dedicated target installation", adb("uninstall", app).contains("Success"));
        Assert.assertTrue("Could not install the previous release fixture",
                adb("install", apk("coach.emailRelease.previousApk").toString()).contains("Success"));
        Assert.assertEquals("Unexpected previous release version",
                requiredProperty("coach.emailRelease.previousVersion"), installedVersion());
        clearTestInstallation();
        setAppLocale("en-US");
        preparePreviousInstallationHistory();
        // pm clear revokes this grant. Appium noReset does not re-grant it for
        // an already installed APK; notification UI is not part of this fixture.
        if (Integer.parseInt(adb("shell", "getprop", "ro.build.version.sdk").trim()) >= 33) {
            adb("shell", "pm", "grant", app, "android.permission.POST_NOTIFICATIONS");
            Assert.assertTrue("Legacy fixture notification permission was not prepared",
                    adb("shell", "dumpsys", "package", app)
                            .contains("android.permission.POST_NOTIFICATIONS: granted=true"));
        }
        // Let the replacement session launch the APK; do not tear down UI
        // automation while the previous release's Splash animation is running.
        // The obsolete fixture's Splash animation can finish after its view is
        // detached. Restore normal animations before the questionnaire and update.
        String animatorScale = adb("shell", "settings", "get", "global", "animator_duration_scale").trim();
        Assert.assertTrue("Cannot preserve the device animation setting", animatorScale.matches("[0-9]+(?:\\.[0-9]+)?"));
        RestoringTestAction.run(() -> {
            adb("shell", "settings", "put", "global", "animator_duration_scale", "0");
            bindUiAutomationToInstalledRelease(previous);
            // The old-account prerequisite needs ordinary anonymous onboarding;
            // Purchase Login / Please Start Here belongs to the separate COA-9781 case.
            screen.waitForWelcome();
            onboarding.openStartFlow();
        }, () -> {
            adb("shell", "settings", "put", "global", "animator_duration_scale", animatorScale);
            Assert.assertEquals("Legacy startup did not restore device animations", animatorScale,
                    adb("shell", "settings", "get", "global", "animator_duration_scale").trim());
        });
        finishOnboarding(true);
        screen.waitForDaily();
        screen.assertNoRequest();
    }

    private void preparePreviousInstallationHistory() throws Exception {
        // A fresh install of an already email-enabled old APK permanently marks
        // its account as new. Use the app's real legacy-install detection path,
        // never edit is_new_user, email counters, Firebase data or Remote Config.
        long installedAt = deviceEpochSeconds();
        new FluentWait<>(serial).withTimeout(Duration.ofSeconds(30)).pollingEvery(Duration.ofMillis(250))
                .withMessage("The device installation-age clock did not advance")
                .until(ignored -> {
                    try { return deviceEpochSeconds() - installedAt > 10; }
                    catch (Exception failure) { throw new IllegalStateException("Cannot read device installation age", failure); }
                });
        Assert.assertTrue("Could not establish previous installation update history",
                adb("install", "-r", apk("coach.emailRelease.previousApk").toString()).contains("Success"));
        String state = adb("shell", "dumpsys", "package", app);
        long age = previousInstallationUpdateAgeMillis(state);
        Assert.assertTrue("The old APK is still classified as a fresh installation", age > 10000);
        io.qameta.allure.Allure.addAttachment("Previous anonymous installation prerequisite",
                "source=Android PackageManager firstInstallTime/lastUpdateTime\n"
                        + "device=" + serial + "\npackage=" + app + "\nupdateAgeMs=" + age
                        + "\nold APK updated before first launch; anonymous account created through UI"
                        + "\nno preferences, email counters, Firebase credentials or Remote Config edited");
    }

    private long deviceEpochSeconds() throws Exception {
        return Long.parseLong(adb("shell", "date", "+%s").trim());
    }

    static long previousInstallationUpdateAgeMillis(String packageState) {
        LocalDateTime[] values = new LocalDateTime[2];
        String[] keys = {"firstInstallTime", "lastUpdateTime"};
        for (int index = 0; index < keys.length; index++) {
            Matcher match = Pattern.compile("(?m)^\\s*" + keys[index] + "=([^\\r\\n]+)$").matcher(packageState);
            Assert.assertTrue("Missing Android installation timestamp: " + keys[index], match.find());
            String value = match.group(1).trim();
            Assert.assertFalse("Ambiguous Android installation timestamp: " + keys[index], match.find());
            values[index] = LocalDateTime.parse(value.replace(' ', 'T'));
        }
        return Duration.between(values[0], values[1]).toMillis();
    }

    @Override protected void withPreviousRelease(RestoringTestAction.CheckedAction scenario) throws Exception {
        Assert.assertNotEquals("Use distinct previous and target versions",
                requiredProperty("coach.emailRelease.version"), requiredProperty("coach.emailRelease.previousVersion"));
        Assert.assertNotEquals("Use distinct previous and target APKs",
                apk("coach.emailRelease.previousApk"), apk("coach.emailRelease.updateApk"));
        RestoringTestAction.run(() -> {
            try {
                preparePreviousRelease();
                scenario.run();
            } catch (Exception | AssertionError failure) {
                captureFailureArtifacts(failure, Description.createTestDescription(getClass(),
                        testName.getMethodName() + "BeforeRestore"));
                throw failure;
            }
        }, () -> {
            if (!requiredProperty("coach.emailRelease.version").equals(installedVersion())) {
                installInPlace("coach.emailRelease.updateApk", "coach.emailRelease.version");
            }
        });
    }

    @Override protected void finishOnboarding(boolean requirePaywall) {
        onboarding.selectGoal(goal);
        String reader = System.getProperty("coach.emailRelease.questionnaireReader", "").trim();
        onboarding.completeReleaseQuestionnaire(reader.isEmpty() ? null : Paths.get(reader).toAbsolutePath());
        int closed = onboarding.closePaywallsAndPopupsUntil(() -> onboarding.isJourneySelectionVisible()
                || onboarding.isRequiredEmailVisible() || onboarding.isElementVisible("id:" + app + ":id/nav_graph_daily"));
        if (onboarding.isJourneySelectionVisible()) {
            AndroidProgramSelectionPageObject selection = new AndroidProgramSelectionPageObject(driver);
            String main = selection.showMyJourney();
            selection.acceptRecommendation(main);
            selection.skipAdditionalPrograms(main);
            selection.beginDailyPlan();
        }
        closed += screen.closeOffersBeforeEmailOrDaily();
        if (requirePaywall) Assert.assertTrue("The regression did not pass through a paywall", closed > 0);
    }

    private void useScreen(String language) {
        screenLanguage = language;
        screen = AndroidEmailEnforcementPageObject.forRelease(driver, language);
    }

    @Override protected void coldLaunch() {
        super.coldLaunch();
        if (rebindAfterLaunch) {
            try { reattachUiAutomationToRunningRelease(); }
            catch (Exception failure) { throw new IllegalStateException("Cannot rebind UI automation after APK replacement", failure); }
        }
    }

    private void reattachUiAutomationToRunningRelease() throws Exception {
        // pm clear / APK replacement invalidates the old accessibility connection.
        // Bind the new connection before touching the new process's system dialog.
        io.qameta.allure.Allure.addAttachment("App logs before UI automation reattach", lib.DriverLogCollector.collect(driver));
        org.openqa.selenium.remote.RemoteWebDriver previous = driver;
        driver.quit();
        bindUiAutomationToInstalledRelease(previous);
    }

    private void bindUiAutomationToInstalledRelease(org.openqa.selenium.remote.RemoteWebDriver previous) throws Exception {
        driver = createDriver(); // noReset=true; Platform preserves an app or its foreground permission dialog.
        lib.DriverLogCollector.continueAndroidSession(previous, driver);
        onboarding = new AndroidOnboardingPageObject(driver);
        useScreen(screenLanguage);
        onboarding.createWait(30).withMessage("The launched release did not reach its activity or notification dialog")
                .until(d -> {
                    String current = ((io.appium.java_client.android.AndroidDriver) driver).getCurrentPackage();
                    return app.equals(current) || "com.android.permissioncontroller".equals(current)
                            || "com.google.android.permissioncontroller".equals(current);
                });
        new lib.ui.android.AndroidPermissionPageObject(driver).dismissSystemNotificationPromptIfPresent();
        onboarding.createWait(15).withMessage("The release did not regain focus after its permission dialog")
                .until(d -> app.equals(((io.appium.java_client.android.AndroidDriver) driver).getCurrentPackage()));
        rebindAfterLaunch = false;
    }

    private void clearTestInstallation() throws Exception {
        Assert.assertEquals("Could not reset the test application", "Success",
                adb("shell", "pm", "clear", app).trim());
    }

    private void launch() throws Exception {
        String result = adb("shell", "am", "start", "-n", app + "/" + ACTIVITY);
        Assert.assertFalse("Could not launch the selected Coach application", result.contains("Error"));
    }

    private void installInPlace(String apkProperty, String versionProperty) throws Exception {
        ((InteractsWithApps) driver).terminateApp(app);
        Path file = apk(apkProperty);
        String result = adb("install", "-r", file.toString());
        Assert.assertTrue("The Android replacement installation failed", result.contains("Success"));
        Assert.assertEquals("Unexpected Android APK version after installation",
                requiredProperty(versionProperty), installedVersion());
        rebindAfterLaunch = true;
    }

    private String installedVersion() throws Exception {
        return installedBuild().get("version");
    }

    private Map<String, String> installedBuild() throws Exception {
        return UpdateEvidence.androidInstalledBuild(adb("shell", "dumpsys", "package", app));
    }

    private String adb(String... arguments) throws Exception {
        return AndroidDevice.adbForEmailRegression(serial, arguments);
    }

    private static Path apk(String property) {
        Path path = Paths.get(requiredProperty(property)).toAbsolutePath().normalize();
        Assert.assertTrue("APK missing for " + property, Files.isRegularFile(path));
        return path;
    }

    private static String requiredProperty(String key) {
        String value = System.getProperty(key, "").trim();
        Assert.assertFalse("Supply -D" + key, value.isEmpty());
        return value;
    }

    private String currentAppLocale() throws Exception {
        String output = adb("shell", "cmd", "locale", "get-app-locales", app).trim();
        int begin = output.lastIndexOf('[');
        Assert.assertTrue("Android did not report the app locale", begin >= 0 && output.endsWith("]"));
        return output.substring(begin + 1, output.length() - 1).replace(" ", "");
    }

    private void setAppLocale(String locale) throws Exception {
        if (locale.equals(currentAppLocale())) return;
        if (locale.isEmpty()) adb("shell", "cmd", "locale", "set-app-locales", app);
        else adb("shell", "cmd", "locale", "set-app-locales", app, "--locales", locale);
        Assert.assertEquals("Android app locale was not applied", locale, currentAppLocale());
    }

    protected void restoreAppLocale(Throwable failure) throws Exception {
        if (previousLocale == null) return;
        try {
            setAppLocale(previousLocale);
        } catch (Exception | AssertionError cleanup) {
            if (failure == null) throw cleanup;
            failure.addSuppressed(cleanup);
        } finally {
            previousLocale = null;
        }
    }

    @Override public void tearDown() {
        try {
            RestoringTestAction.run(super::tearDown, () -> restoreAppLocale(null));
        } catch (RuntimeException | Error failure) {
            throw failure;
        } catch (Exception cleanup) {
            throw new IllegalStateException("Could not restore the Android app locale", cleanup);
        }
    }

}
