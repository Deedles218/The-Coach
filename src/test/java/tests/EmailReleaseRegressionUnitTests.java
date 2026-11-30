package tests;

import lib.EmailTestMailbox;
import lib.ui.ios.IOSEmailReleasePageObject;
import org.junit.Assert;
import org.junit.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.remote.RemoteWebElement;

import java.lang.reflect.Method;
import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Offline checks for release-stage, delivery and restoration failure boundaries. */
public class EmailReleaseRegressionUnitTests {
    @Test public void androidUpdateRegressionDoesNotClaimTheIosOnlyXrayCase() throws Exception {
        String name = "testCoa9700UpdatePreservesAnAlreadyDisplayedFirstRequest";
        Method android = AndroidEmailReleaseRegression.class.getDeclaredMethod(name);
        Assert.assertNotNull("The original Android JUnit selector must remain executable", android.getAnnotation(Test.class));
        java.util.Set<String> issues = new java.util.HashSet<>();
        for (io.qameta.allure.Issue issue : android.getAnnotation(io.qameta.allure.Issues.class).value()) issues.add(issue.value());
        Assert.assertEquals(new java.util.HashSet<>(java.util.Arrays.asList("COA-9619", "COA-9764")), issues);
        Assert.assertEquals("iOS must retain its existing update scenario", EmailReleaseRegression.class,
                IOSEmailReleaseRegression.class.getMethod(name).getDeclaringClass());
    }

    @Test public void anUpdatedOldInstallationRetainsItsOriginalInstallTime() {
        Assert.assertEquals(13000, AndroidEmailReleaseRegression.previousInstallationUpdateAgeMillis(
                "  firstInstallTime=2026-11-29 12:33:31\n  lastUpdateTime=2026-11-29 12:33:44\n"));
    }

    @Test public void freshAndExactThresholdInstallationsDoNotSatisfyLegacyEligibility() {
        for (String time : new String[]{"12:33:31", "12:33:41"}) {
            Assert.assertFalse(AndroidEmailReleaseRegression.previousInstallationUpdateAgeMillis(
                    "firstInstallTime=2026-11-29 12:33:31\nlastUpdateTime=2026-11-29 " + time + "\n") > 10000);
        }
    }

    @Test public void installationAgePreservesMillisecondsAcrossMidnight() {
        Assert.assertEquals(10001, AndroidEmailReleaseRegression.previousInstallationUpdateAgeMillis(
                "firstInstallTime=2026-11-28 23:59:55.123\nlastUpdateTime=2026-11-29 00:00:05.124\n"));
    }

    @Test public void aClockReversalCannotQualifyAsAnOldInstallation() {
        Assert.assertTrue(AndroidEmailReleaseRegression.previousInstallationUpdateAgeMillis(
                "firstInstallTime=2026-11-29 12:33:44\nlastUpdateTime=2026-11-29 12:33:31\n") < 0);
    }

    @Test(expected=AssertionError.class) public void missingInstallTimeCannotProveLegacyEligibility() {
        AndroidEmailReleaseRegression.previousInstallationUpdateAgeMillis("lastUpdateTime=2026-11-29 12:33:44\n");
    }

    @Test(expected=AssertionError.class) public void ambiguousInstallTimeCannotProveLegacyEligibility() {
        AndroidEmailReleaseRegression.previousInstallationUpdateAgeMillis(
                "firstInstallTime=2026-11-29 12:33:31\nfirstInstallTime=2026-11-29 12:33:30\nlastUpdateTime=2026-11-29 12:33:44\n");
    }

    @Test public void absentPreparedStagePreservesFreshAndUpgradeDefaults() {
        Assert.assertNull(AndroidEmailReleaseRegression.preparedStageFor("", "testCoa9700UpdatePreservesAnAlreadyDisplayedFirstRequest"));
        Assert.assertNull(AndroidEmailReleaseRegression.preparedStageFor(" ", "testCoa9781PurchaseLoginStartsMandatoryEmail"));
    }

    @Test public void preparedStageCannotReplaceAnOptionalRequest() {
        for (String value : new String[]{"E1", "E2", "bypass"}) {
            try {
                AndroidEmailReleaseRegression.preparedStageFor(value, "testCoa9762ResendKeepsOtpAndDeliversAnotherEmail");
                Assert.fail("A non-mandatory fixture was accepted");
            } catch (AssertionError expected) { Assert.assertTrue(expected.getMessage().contains("mandatory N or E3")); }
        }
    }

    @Test public void preparedStageCannotBypassNewUserOrUpgradeScenarios() {
        for (String method : new String[]{"testCoa9781PurchaseLoginStartsMandatoryEmail",
                "testCoa9700UpdatePreservesAnAlreadyDisplayedFirstRequest", "testCoa9782DismissOptionalRequestsWithCross", null}) {
            try {
                AndroidEmailReleaseRegression.preparedStageFor("N", method);
                Assert.fail("A strict onboarding/upgrade scenario accepted prepared OTP data");
            } catch (AssertionError expected) { Assert.assertTrue(expected.getMessage().contains("only for OTP/layout")); }
        }
    }

    @Test public void onlyMandatoryStagesCanPrepareEachOtpScenario() {
        for (String method : new String[]{"testCoa9761ConfirmedEmailDoesNotReappearOnLaunchOrLogin",
                "testCoa9762ResendKeepsOtpAndDeliversAnotherEmail", "testCoa9767ChangeEmailClearsInput",
                "testCoa9768SupportDoesNotOverlapOtp", "testCoa9806BackFromExistingAccountAllowsAnotherEmail",
                "testCoa9807ExistingAccountCopyInSpanish"}) {
            Assert.assertEquals(lib.EmailEnforcementFixture.Stage.N, AndroidEmailReleaseRegression.preparedStageFor("N", method));
            Assert.assertEquals(lib.EmailEnforcementFixture.Stage.E3, AndroidEmailReleaseRegression.preparedStageFor("E3", method));
        }
    }

    @Test public void androidDailyBindingDoesNotDependOnTheIosPageClassLoadingOrder() {
        RemoteWebDriver nativeDriver = new RemoteWebDriver() {
            @Override public List<WebElement> findElements(By by) {
                Assert.assertTrue("Android Today needs its selected native tab", by.toString().contains("nav_graph_daily")
                        && by.toString().contains("@selected='true'"));
                return Collections.singletonList(new Element());
            }
        };
        lib.ui.android.AndroidEmailEnforcementPageObject android =
                lib.ui.android.AndroidEmailEnforcementPageObject.forRelease(nativeDriver, "en");
        new IOSEmailReleasePageObject(new RemoteWebDriver() { }, "en", null);
        Assert.assertTrue(android.isDailyVisible());
    }

    private static class OptionalPreparation extends AndroidEmailReleaseRegression {
        int launches;
        final int requestAt;
        OptionalPreparation(int requestAt) {
            this.requestAt = requestAt;
            driver = new RemoteWebDriver() {
                @Override public List<WebElement> findElements(By by) {
                    String locator = by.toString();
                    if (locator.contains("ENTER YOUR EMAIL TO SYNC")) {
                        return launches >= OptionalPreparation.this.requestAt
                                ? Collections.singletonList(new Element()) : Collections.emptyList();
                    }
                    return locator.contains("nav_graph_daily") || locator.contains("tvDaysNumber")
                            ? Collections.singletonList(new Element()) : Collections.emptyList();
                }
                @Override public WebElement findElement(By by) {
                    List<WebElement> found = findElements(by);
                    if (found.isEmpty()) throw new org.openqa.selenium.NoSuchElementException("Absent fixture control");
                    return found.get(0);
                }
            };
        }
        @Override protected void coldLaunch() { launches++; }
        @Override protected lib.ui.android.AndroidEmailEnforcementPageObject screen() {
            return lib.ui.android.AndroidEmailEnforcementPageObject.forRelease(driver, "en");
        }
    }

    @Test public void otpPreparationCanLocateARequestAfterTheStrictUpgradeLaunchCount() {
        OptionalPreparation fixture = new OptionalPreparation(4);
        fixture.prepareFirstOptionalRequest();
        Assert.assertEquals(4, fixture.launches);
    }

    @Test public void anIneligibleProfileCannotSilentlySatisfyOtpPreparation() {
        String key = "coach.emailRelease.preparationMaxLaunches", previous = System.getProperty(key);
        try {
            System.setProperty(key, "1");
            OptionalPreparation fixture = new OptionalPreparation(Integer.MAX_VALUE);
            try { fixture.prepareFirstOptionalRequest(); Assert.fail("An absent form was accepted"); }
            catch (AssertionError expected) { Assert.assertTrue(expected.getMessage().contains("not an eligible OTP fixture")); }
            Assert.assertEquals(1, fixture.launches);
        } finally {
            if (previous == null) System.clearProperty(key); else System.setProperty(key, previous);
        }
    }

    @Test public void otpPreparationRejectsAnUnboundedLaunchBudgetBeforeAnyUi() {
        String key = "coach.emailRelease.preparationMaxLaunches", previous = System.getProperty(key);
        try {
            for (String value : new String[]{"0", "9"}) {
                System.setProperty(key, value);
                try { new AndroidEmailReleaseRegression().prepareFirstOptionalRequest(); Assert.fail("Invalid budget accepted"); }
                catch (AssertionError expected) { Assert.assertTrue(expected.getMessage().contains("1..8 cold launches")); }
            }
        } finally {
            if (previous == null) System.clearProperty(key); else System.setProperty(key, previous);
        }
    }

    private static class MandatoryFixture extends AndroidEmailReleaseRegression {
        final java.util.List<String> actions = new java.util.ArrayList<>();
        final boolean fallback;
        boolean dailyOpened = true;
        MandatoryFixture(boolean fallback) {
            this.fallback = fallback;
            driver = new RemoteWebDriver() {
                @Override public List<WebElement> findElements(By by) {
                    return dailyOpened ? Collections.singletonList(new Element()) : Collections.emptyList();
                }
            };
        }
        @Override protected boolean allowE3Preparation() { return fallback; }
        @Override protected lib.ui.android.AndroidEmailEnforcementPageObject screen() {
            return lib.ui.android.AndroidEmailEnforcementPageObject.forRelease(driver, "en");
        }
        @Override protected void withPreviousRelease(lib.RestoringTestAction.CheckedAction scenario) throws Exception {
            actions.add("previous-release-account");
            scenario.run();
        }
        @Override protected void installUpdate() { actions.add("update"); }
        @Override protected void startNewUserOnboarding() { actions.add("new-user"); }
        @Override protected void prepareProgressiveMandatory() { actions.add("progressive-enforcement"); }
    }

    @Test public void otpFallbackUsesFreshAnonymousColdLaunchesWithoutClaimingAnUpgrade() throws Exception {
        MandatoryFixture fixture = new MandatoryFixture(true);
        Assert.assertEquals(lib.EmailEnforcementFixture.Stage.E3, fixture.prepareMandatoryStage());
        Assert.assertEquals(java.util.Arrays.asList("new-user", "progressive-enforcement"), fixture.actions);
    }

    @Test public void theE3FallbackIsNotPreparedUnlessDailyOpened() throws Exception {
        MandatoryFixture fixture = new MandatoryFixture(true); fixture.dailyOpened = false;
        Assert.assertEquals(lib.EmailEnforcementFixture.Stage.N, fixture.prepareMandatoryStage());
        Assert.assertEquals(Collections.singletonList("new-user"), fixture.actions);
    }

    @Test public void invalidPreparationDismissalFailsBeforeOpeningAnyScreen() {
        String key = "coach.emailRelease.preparationDismissal", previous = System.getProperty(key);
        try {
            System.setProperty(key, "bypass");
            try {
                new AndroidEmailReleaseRegression().prepareProgressiveMandatory();
                Assert.fail("An unreviewed preparation action was accepted");
            } catch (AssertionError expected) {
                Assert.assertTrue(expected.getMessage().contains("Use cross or later"));
            }
        } finally {
            if (previous == null) System.clearProperty(key); else System.setProperty(key, previous);
        }
    }

    @Test public void mandatoryNewUserPreparationRetainsItsSeparateNStage() throws Exception {
        MandatoryFixture fixture = new MandatoryFixture(false);
        Assert.assertEquals(lib.EmailEnforcementFixture.Stage.N, fixture.prepareMandatoryStage());
        Assert.assertEquals(Collections.singletonList("new-user"), fixture.actions);
    }

    @Test public void otpPreparationUsesNByDefaultAndCanExplicitlySelectE3() {
        String key = "coach.emailRelease.allowE3Preparation";
        String previous = System.getProperty(key);
        try {
            System.clearProperty(key);
            Assert.assertFalse(new AndroidEmailReleaseRegression().allowE3Preparation());
            Assert.assertFalse(new IOSEmailReleaseRegression().allowE3Preparation());
            System.setProperty(key, "true");
            Assert.assertTrue(new AndroidEmailReleaseRegression().allowE3Preparation());
            System.setProperty(key, "false");
            Assert.assertFalse(new AndroidEmailReleaseRegression().allowE3Preparation());
        } finally {
            if (previous == null) System.clearProperty(key); else System.setProperty(key, previous);
        }
    }
    private static class Element extends RemoteWebElement {
        @Override public boolean isDisplayed() { return true; }
        @Override public boolean isEnabled() { return true; }
        @Override public String getAttribute(String name) { return "enabled".equals(name) ? "true" : null; }
    }

    private static class StageDriver extends RemoteWebDriver {
        final boolean accessWarning;
        final boolean dismissalWarning;
        StageDriver(boolean accessWarning, boolean dismissalWarning) {
            this.accessWarning = accessWarning;
            this.dismissalWarning = dismissalWarning;
        }
        @Override public List<WebElement> findElements(By by) {
            String locator = by.toString();
            if (locator.contains("Without an email") && !accessWarning
                    || locator.contains("Keep your progress safe") && !dismissalWarning) {
                return Collections.emptyList();
            }
            return Collections.singletonList(new Element());
        }
        @Override public WebElement findElement(By by) { return findElements(by).get(0); }
    }

    private IOSEmailReleasePageObject stage(boolean accessWarning, boolean dismissalWarning) {
        return new IOSEmailReleasePageObject(new StageDriver(accessWarning, dismissalWarning), "en", null);
    }

    @Test public void firstRequestWithoutLaterStageWarningsIsAccepted() {
        stage(false, false).assertPreviouslyDisplayedFirstRequest();
    }
    @Test(expected = AssertionError.class) public void openE2FormCannotSatisfyFirstRequestPrecondition() {
        stage(true, false).assertPreviouslyDisplayedFirstRequest();
    }
    @Test(expected = AssertionError.class) public void dismissalWarningCannotSatisfyFirstRequestPrecondition() {
        stage(false, true).assertPreviouslyDisplayedFirstRequest();
    }

    private boolean receivedAfter(String createdAt, long boundary) throws Exception {
        Map<String, Object> message = new HashMap<>();
        if (createdAt != null) message.put("createdAt", createdAt);
        Method method = EmailTestMailbox.class.getDeclaredMethod("receivedAfterAction", Map.class, long.class);
        method.setAccessible(true);
        return (Boolean) method.invoke(null, message, boundary);
    }
    private long boundary() { return Instant.parse("2026-11-26T12:00:00.100Z").toEpochMilli(); }

    @Test public void deliveryBeforeResendCannotProveAnotherCodeWasSent() throws Exception {
        Assert.assertFalse(receivedAfter("2026-11-26T12:00:00.099Z", boundary()));
    }
    @Test public void deliveryAfterResendIsEligible() throws Exception {
        Assert.assertTrue(receivedAfter("2026-11-26T12:00:01.000Z", boundary()));
    }
    @Test public void anUnseenSecondPrecisionMessageCanBelongToTheActionSecond() throws Exception {
        Assert.assertTrue(receivedAfter("2026-11-26T12:00:00Z", boundary()));
    }
    @Test public void aWholeProviderBucketBeforeTheActionIsStillRejected() throws Exception {
        Assert.assertFalse(receivedAfter("2026-11-26T11:59:59Z", boundary()));
    }
    @Test public void explicitMillisecondsRetainTheirStrictBoundary() throws Exception {
        Assert.assertFalse(receivedAfter("2026-11-26T12:00:00.000Z", boundary()));
    }
    @Test public void providerUtcOffsetUsesTheSameWholeSecondActionBoundary() throws Exception {
        Assert.assertTrue(receivedAfter("2026-11-26T12:00:00+00:00", boundary()));
        Assert.assertFalse(receivedAfter("2026-11-26T11:59:59+00:00", boundary()));
    }
    @Test public void providerPositiveOffsetIsConvertedToTheActualInstant() throws Exception {
        Assert.assertTrue(receivedAfter("2026-11-26T14:00:00+02:00", boundary()));
        Assert.assertFalse(receivedAfter("2026-11-26T13:59:59+02:00", boundary()));
    }
    @Test public void providerNegativeOffsetRetainsFractionalPrecision() throws Exception {
        Assert.assertFalse(receivedAfter("2026-11-26T07:00:00.099-05:00", boundary()));
        Assert.assertTrue(receivedAfter("2026-11-26T07:00:00.100-05:00", boundary()));
    }
    @Test public void anInvalidProviderOffsetCannotProveResend() throws Exception {
        Assert.assertFalse(receivedAfter("2026-11-26T12:00:01+25:00", boundary()));
    }
    @Test public void deliveryAtTheActionBoundaryIsEligible() throws Exception {
        Assert.assertTrue(receivedAfter("2026-11-26T12:00:00.100Z", boundary()));
    }
    @Test public void missingDeliveryTimestampCannotProveResend() throws Exception {
        Assert.assertFalse(receivedAfter(null, boundary()));
    }
    @Test public void malformedDeliveryTimestampCannotProveResend() throws Exception {
        Assert.assertFalse(receivedAfter("not-a-timestamp", boundary()));
    }
    @Test public void initialDeliveryRetainsTheUntimedMailboxContract() throws Exception {
        Assert.assertTrue(receivedAfter(null, 0));
    }

    private static class Lifecycle extends AndroidEmailReleaseRegression {
        final RuntimeException localeFailure;
        int restorations;
        Lifecycle(RuntimeException quitFailure, RuntimeException localeFailure) {
            this.localeFailure = localeFailure;
            driver = new RemoteWebDriver() {
                @Override public void quit() { if (quitFailure != null) throw quitFailure; }
            };
        }
        @Override protected void cleanupSessionForNextTest() { }
        @Override protected void restoreAppLocale(Throwable failure) {
            restorations++;
            if (localeFailure != null) throw localeFailure;
        }
    }

    @Test public void localeRestorationFailureDoesNotReplaceDriverTeardownFailure() {
        RuntimeException quit = new IllegalStateException("driver quit failed");
        RuntimeException locale = new IllegalStateException("locale restore failed");
        Lifecycle test = new Lifecycle(quit, locale);
        try {
            test.tearDown();
            Assert.fail("Both cleanup failures were ignored");
        } catch (RuntimeException failure) {
            Assert.assertSame(quit, failure);
            Assert.assertArrayEquals(new Throwable[]{locale}, failure.getSuppressed());
        }
        Assert.assertEquals(1, test.restorations);
    }
    @Test public void localeRestorationFailureAloneStillFailsTheTest() {
        RuntimeException locale = new IllegalStateException("locale restore failed");
        Lifecycle test = new Lifecycle(null, locale);
        try {
            test.tearDown();
            Assert.fail("Locale restoration failure was ignored");
        } catch (RuntimeException failure) {
            Assert.assertSame(locale, failure);
        }
        Assert.assertEquals(1, test.restorations);
    }
    @Test public void successfulTeardownRestoresLocaleExactlyOnce() {
        Lifecycle test = new Lifecycle(null, null);
        test.tearDown();
        Assert.assertEquals(1, test.restorations);
    }
}
