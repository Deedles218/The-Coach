package lib;

import java.nio.charset.StandardCharsets;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import org.junit.Assert;
import io.qameta.allure.Allure;
import org.openqa.selenium.json.Json;
import java.nio.file.*;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.math.BigDecimal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.openqa.selenium.remote.RemoteWebDriver;

/** Native authentication evidence; app-private content still requires a rooted emulator. */
public final class AndroidModuleEvidence {
    private AndroidModuleEvidence() { }

    public static long authenticationBoundary(RemoteWebDriver driver) throws Exception {
        String serial = AndroidDevice.uiSettingsSerial(driver);
        String epoch = AndroidDevice.adbForDiagnostics(serial, "shell", "date", "+%s").trim();
        Assert.assertTrue("Device authentication clock is unavailable", epoch.matches("[0-9]{10,}"));
        return Math.multiplyExact(Long.parseLong(epoch), 1000L);
    }

    /** UID comes from the current app's SDK, never from the expected fixture or another login. */
    public static String currentUidAfterAuthentication(RemoteWebDriver driver, long boundary) throws Exception {
        Assert.assertTrue("An explicit authentication boundary is required", boundary > 0);
        String serial = AndroidDevice.uiSettingsSerial(driver);
        String pkg = Platform.getInstance().getAndroidAppPackage();
        Assert.assertTrue("Unsupported authentication package", "com.vamapps.thecoach".equals(pkg)
                || "com.vamapps.thecoach.forher".equals(pkg));
        Object actual = driver.getCapabilities().getCapability("appium:appPackage");
        if (actual == null) actual = driver.getCapabilities().getCapability("appPackage");
        Assert.assertEquals("Authentication evidence targets another app", pkg, actual);
        String pid = AndroidDevice.adbForDiagnostics(serial, "shell", "pidof", pkg).trim();
        Assert.assertTrue("Expected one running app process for authentication evidence", pid.matches("[0-9]+"));
        String records = AndroidDevice.adbForDiagnostics(serial, "logcat", "-d", "--pid=" + pid,
                "-T", (boundary / 1000) + ".000", "-v", "epoch", "-s", "FirebaseAuth:D", "*:S");
        String uid = firebaseAuthIdentity(records, pid, boundary);
        Assert.assertEquals("App process changed while reading authentication evidence", pid,
                AndroidDevice.adbForDiagnostics(serial, "shell", "pidof", pkg).trim());
        Allure.addAttachment("Native Android authentication identity",
                "source=FirebaseAuth SDK auth-state and id-token observations\n"
                        + "device=" + serial + "\npackage=" + pkg + "\npid=" + pid
                        + "\nnotBeforeDeviceEpochMs=" + boundary + "\nuid omitted from attachment");
        return uid;
    }

    private static String firebaseAuthIdentity(String records, String pid, long boundary) {
        if (boundary <= 0 || !pid.matches("[0-9]+")) throw new IllegalArgumentException("Invalid authentication scope");
        Pattern row = Pattern.compile("\\s*([0-9]+(?:\\.[0-9]+)?)\\s+([0-9]+)\\s+[0-9]+\\s+[VDIWEF]\\s+FirebaseAuth\\s*:\\s*(.*)");
        Pattern user = Pattern.compile("Notifying (id token|auth state) listeners about user \\(\\s*([A-Za-z0-9_-]{20,128})\\s*\\)\\.");
        Pattern signedOut = Pattern.compile("Notifying (id token|auth state) listeners about a sign-out event\\.");
        String auth = null, token = null;
        for (String line : records.split("\\R")) {
            Matcher record = row.matcher(line);
            if (!record.matches() || !pid.equals(record.group(2))) continue;
            if (new BigDecimal(record.group(1)).multiply(BigDecimal.valueOf(1000)).longValue() < boundary) continue;
            String event = record.group(3).trim();
            if (signedOut.matcher(event).matches()) { auth = null; token = null; continue; }
            Matcher identity = user.matcher(event);
            if (!identity.matches()) continue;
            if ("auth state".equals(identity.group(1))) auth = identity.group(2);
            else token = identity.group(2);
        }
        if (auth == null || !auth.equals(token)) {
            throw new IllegalStateException("Fresh matching FirebaseAuth auth-state/id-token UID evidence is unavailable");
        }
        return auth;
    }

    public static String currentUid() throws Exception {
        String serial = System.getProperty("android.udid", System.getenv("ANDROID_UDID"));
        Assert.assertNotNull("Android module evidence requires an explicit serial", serial);
        Process p = new ProcessBuilder("python3", "scripts/read_android_module_content.py",
                "--serial", serial, "--identity").redirectErrorStream(true).start();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (InputStream in = p.getInputStream()) {
            byte[] bytes = new byte[1024];
            int n;
            while ((n = in.read(bytes)) != -1) output.write(bytes, 0, n);
        }
        Assert.assertEquals("Android identity unavailable; use a rooted test emulator", 0, p.waitFor());
        String uid = new String(output.toByteArray(), StandardCharsets.UTF_8).trim();
        Assert.assertTrue("Invalid Android identity", uid.matches("[A-Za-z0-9_-]{20,128}"));
        return uid;
    }

    public static Map<String,Object> readIncompleteModule(String program, ModuleStage expected,
                                                         long boundary) throws Exception {
        Assert.assertEquals("Android fixture must stay in the first module", 1, expected.module);
        String serial = System.getProperty("android.udid", System.getenv("ANDROID_UDID"));
        Assert.assertNotNull("Android evidence requires an explicit serial", serial);
        String uid = System.getenv("COACH_COA9044_UID");
        Assert.assertNotNull("Android evidence requires approved UID", uid);
        Files.createDirectories(Paths.get("target"));
        Path folder = Files.createTempDirectory(Paths.get("target"), "android-module-content-");
        Path result = folder.resolve("content.json"), log = folder.resolve("reader.log");
        ProcessBuilder builder = new ProcessBuilder("python3", "scripts/read_android_module_content.py",
                "--serial", serial, "--program-id", program, "--day", Integer.toString(expected.stage),
                "--not-before-ms", Long.toString(boundary), "--output", result.toString());
        builder.environment().put("COACH_EXPECTED_PROGRAM_UID", uid);
        Process reader = builder.redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try {
            Assert.assertTrue("Android catalog evidence timed out", reader.waitFor(40, TimeUnit.SECONDS));
            Allure.addAttachment("Android module evidence reader", new String(Files.readAllBytes(log), StandardCharsets.UTF_8));
            Assert.assertEquals("Android evidence rejected; see " + log, 0, reader.exitValue());
            String json = new String(Files.readAllBytes(result), StandardCharsets.UTF_8);
            Allure.addAttachment("Android UID-verified catalog after UI transition", "application/json", json, "json");
            return new Json().toType(json, Map.class);
        } finally {
            if (reader.isAlive()) reader.destroyForcibly();
        }
    }
}
