package lib;

import io.qameta.allure.Step;
import org.openqa.selenium.remote.RemoteWebDriver;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

/** One lease and server snapshot for the authenticated QA profile. */
final class AccountUserDataSnapshot {
    private final Process process;
    private final BufferedReader replies;

    private AccountUserDataSnapshot(Process process) {
        this.process = process;
        this.replies = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8));
    }

    @Step("Save QA account data (COA-9950)")
    private void waitForSave() {
        expect("SAVED");
    }

    static AccountUserDataSnapshot save(RemoteWebDriver session, String email, String uid, String environment) {
        return save(session, email, uid, environment, false);
    }

    static AccountUserDataSnapshot saveFreshAndroid(RemoteWebDriver session, String environment) {
        return save(session, "", "", environment, true);
    }

    private static AccountUserDataSnapshot save(RemoteWebDriver session, String email, String uid,
                                                String environment, boolean freshAndroid) {
        Platform platform = Platform.getInstance();
        String device = capability(session, "udid");
        if ((!platform.isIOS() && !platform.isAndroid()) || device == null) {
            throw new IllegalStateException("QA userdata requires an explicit mobile device");
        }
        String app;
        if (platform.isIOS()) {
            app = iosAccountBundle(session);
            if (app == null) throw new IllegalStateException("QA userdata requires a matching iOS app bundle");
        } else {
            app = capability(session, "appPackage");
            if (app == null) app = platform.getAndroidAppPackage();
        }
        ProcessBuilder builder = new ProcessBuilder("python3", "scripts/qa_userdata_snapshot.py",
                "--platform", platform.isIOS() ? "ios" : "android", "--device", device, "--app", app);
        if (environment != null) {
            builder.command().add("--environment");
            builder.command().add(environment);
        }
        if (freshAndroid) builder.command().add("--fresh-android");
        builder.environment().put("COACH_SNAPSHOT_EMAIL", email);
        builder.environment().put("COACH_SNAPSHOT_UID", uid);
        AccountUserDataSnapshot snapshot;
        try {
            snapshot = new AccountUserDataSnapshot(builder.start());
        } catch (IOException failure) {
            throw new IllegalStateException("Could not start QA userdata snapshot helper", failure);
        }
        try {
            snapshot.waitForSave();
            return snapshot;
        } catch (RuntimeException failure) {
            snapshot.finish();
            throw failure;
        }
    }

    static String iosEnvironment(RemoteWebDriver session) {
        String bundle = iosAccountBundle(session);
        if ("com.vamapps.preprod.The-Coach".equals(bundle) || "com.vamapps.preprod.The-Coach-for-her".equals(bundle)) {
            return "preprod";
        }
        if ("com.vamapps.The-Coach".equals(bundle) || "com.vamapps.The-Coach-for-her".equals(bundle)) {
            return "prod";
        }
        return null;
    }

    private static String iosAccountBundle(RemoteWebDriver session) {
        String configured = System.getProperty("ios.bundleId", System.getenv("IOS_BUNDLE_ID"));
        String observed = capability(session, "bundleId");
        if (observed == null || ("com.apple.TestFlight".equals(observed) && TestFlightHandoff.enabled())) {
            return configured;
        }
        return configured == null || configured.equals(observed) ? observed : null;
    }

    private static String capability(RemoteWebDriver session, String name) {
        if (session == null) return null;
        Object value = session.getCapabilities().getCapability("appium:" + name);
        if (value == null) value = session.getCapabilities().getCapability(name);
        return value == null || value.toString().trim().isEmpty() ? null : value.toString();
    }

    @Step("Restore QA account data (COA-9950)")
    void restore() {
        try {
            process.getOutputStream().close();
            expect("RESTORED");
        } catch (IOException failure) {
            throw new IllegalStateException("Could not release QA userdata snapshot", failure);
        } finally {
            finish();
        }
    }

    private void expect(String expected) {
        FutureTask<String> reply = new FutureTask<>(replies::readLine);
        Thread reader = new Thread(reply, "coach-userdata-snapshot-reply");
        reader.setDaemon(true);
        reader.start();
        String actual;
        try {
            actual = reply.get(90, TimeUnit.SECONDS);
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted waiting for QA userdata " + expected, failure);
        } catch (Exception failure) {
            throw new IllegalStateException("QA userdata helper did not acknowledge " + expected, failure);
        }
        if (!expected.equals(actual)) {
            String detail = actual != null && actual.matches("FAILED (HTTP [0-9]{3}|[A-Za-z]+)")
                    ? ": " + actual : "";
            throw new IllegalStateException("QA userdata " + expected + " was not acknowledged" + detail);
        }
    }

    private void finish() {
        try {
            process.getOutputStream().close();
            if (!process.waitFor(20, TimeUnit.SECONDS)) process.destroyForcibly();
            replies.close();
        } catch (InterruptedException failure) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
        } catch (IOException failure) {
            process.destroyForcibly();
        }
    }
}
