package lib;

import org.openqa.selenium.Capabilities;
import org.openqa.selenium.logging.LogEntry;
import org.openqa.selenium.remote.RemoteWebDriver;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Real log records, with Android logcat scoped to the selected app's UID. */
public final class DriverLogCollector {
    private static final Pattern PRIVATE_FIELD = Pattern.compile(
            "(?i)((?:(?:access|refresh|id|auth|firebase)[_-]?token|\\btoken|api[_-]?key|otp|udid|deviceUDID|session[ _-]?id|password)"
            + "[\"']?\\s*[:=]\\s*)(\"(?:[^\"\\\\\\r\\n]++|\\\\.)*+\"|'[^'\\r\\n]*+'|[^\\s,\"'<>}&]+)");
    private static final int MAX_ENTRIES = 1500;
    private static final Map<RemoteWebDriver, Scope> SCOPES = Collections.synchronizedMap(new WeakHashMap<>());
    private DriverLogCollector() { }

    private static final class Scope {
        final String serial, pkg, uid, since;
        Scope(String serial, String pkg, String uid, String since) {
            this.serial = serial; this.pkg = pkg; this.uid = uid; this.since = since;
        }
    }

    /** Bind diagnostics while the APK is installed, before a fullReset session can remove it. */
    public static void bindAndroidSession(RemoteWebDriver driver) {
        try {
            String[] target = androidTarget(driver);
            String uid = installedUid(target[0], target[1]);
            String epoch = AndroidDevice.adbForDiagnostics(target[0], "shell", "date", "+%s").trim();
            if (!epoch.matches("[0-9]{10,}")) throw new IllegalStateException("Device clock is unavailable");
            SCOPES.put(driver, new Scope(target[0], target[1], uid, epoch + ".000"));
        } catch (Exception | AssertionError unavailable) {
            // Diagnostics never prevent the functional test from starting. Capture retries the binding.
        }
    }

    /** A replacement UiAutomator session belongs to the same test, including its launch gap. */
    public static void continueAndroidSession(RemoteWebDriver previous, RemoteWebDriver replacement) {
        Scope before = SCOPES.get(previous);
        Scope after = SCOPES.get(replacement);
        if (before == null || after == null || !before.serial.equals(after.serial)
                || !before.pkg.equals(after.pkg)) return;
        // APK replacement can change UID. Retain the new binding's UID while
        // including startup failures that precede the replacement driver.
        SCOPES.put(replacement, new Scope(after.serial, after.pkg, after.uid, before.since));
    }

    public static String collect(RemoteWebDriver driver) {
        StringBuilder result = new StringBuilder();
        boolean android = Platform.getInstance().isAndroid();
        if (android) {
            try {
                result.append("[app logcat]\n").append(androidLogcat(driver)).append('\n');
            } catch (Exception | AssertionError failure) {
                result.append("App logcat unavailable: ").append(failure.getClass().getSimpleName()).append('\n');
            }
            // UiAutomator/Chromedriver may be the failing component. Do not wait on its log proxy.
            return sanitize(result.toString());
        }
        try {
            for (String type : driver.manage().logs().getAvailableLogTypes()) {
                result.append("[log type: ").append(type).append("]\n");
                try {
                    result.append(formatRecords(driver.manage().logs().get(type)));
                } catch (Exception failure) {
                    result.append("Unavailable: ").append(failure.getClass().getSimpleName()).append('\n');
                }
            }
        } catch (Exception failure) {
            result.append("Driver log collection unavailable: ").append(failure.getClass().getSimpleName()).append('\n');
        }
        return sanitize(result.toString());
    }

    public static String format(Iterable<LogEntry> entries) {
        return sanitize(formatRecords(entries));
    }

    private static String formatRecords(Iterable<LogEntry> entries) {
        Deque<String> recent = new ArrayDeque<>();
        for (LogEntry entry : entries) {
            recent.addLast(entry.getTimestamp() + " " + entry.getLevel() + " " + entry.getMessage() + "\n");
            if (recent.size() > MAX_ENTRIES) recent.removeFirst();
        }
        StringBuilder result = new StringBuilder();
        for (String line : recent) result.append(line);
        return result.toString();
    }

    private static String[] androidTarget(RemoteWebDriver driver) {
        Capabilities caps = driver.getCapabilities();
        String serial = capability(caps, "appium:udid", "udid", "appium:deviceUDID", "deviceUDID");
        String selected = System.getProperty("android.udid", System.getenv("ANDROID_UDID"));
        if (serial == null || !serial.matches("[A-Za-z0-9_.:-]+")
                || (selected != null && !selected.equals(serial))) {
            throw new IllegalStateException("Cannot bind logcat to the selected Appium device");
        }
        String pkg = Platform.getInstance().getAndroidAppPackage();
        String actual = capability(caps, "appium:appPackage", "appPackage");
        if (!pkg.matches("[A-Za-z0-9_.]+") || !pkg.equals(actual)) {
            throw new IllegalStateException("Cannot bind logcat to the selected app");
        }
        return new String[]{serial, pkg};
    }

    private static String installedUid(String serial, String pkg) throws Exception {
        String packages = AndroidDevice.adbForDiagnostics(serial, "shell", "cmd", "package", "list", "packages", "-U", pkg);
        Matcher uid = Pattern.compile("(?m)^package:" + Pattern.quote(pkg) + "\\s+uid:([0-9]+)\\s*$").matcher(packages);
        if (!uid.find()) throw new IllegalStateException("Installed test app UID is unavailable");
        return uid.group(1);
    }

    private static String androidLogcat(RemoteWebDriver driver) throws Exception {
        String[] target = androidTarget(driver);
        Scope scope = SCOPES.get(driver);
        if (scope != null && (!scope.serial.equals(target[0]) || !scope.pkg.equals(target[1]))) {
            throw new IllegalStateException("Logcat binding changed during the session");
        }
        String uid;
        try { uid = installedUid(target[0], target[1]); }
        catch (Exception | AssertionError removed) {
            if (scope == null) throw removed;
            uid = scope.uid;
        }
        String output = scope == null
                ? AndroidDevice.adbForDiagnostics(target[0], "logcat", "-d", "--uid=" + uid, "-t", "1500", "-v", "threadtime")
                : AndroidDevice.adbForDiagnostics(target[0], "logcat", "-d", "--uid=" + uid, "-T", scope.since, "-v", "threadtime");
        Deque<String> recent = new ArrayDeque<>();
        for (String line : output.split("\\R")) {
            recent.addLast(line);
            if (recent.size() > MAX_ENTRIES) recent.removeFirst();
        }
        return (scope == null ? "Session-start timestamp unavailable; recent app records follow.\n"
                : "Device session-start epoch=" + scope.since + "; app UID filter retained.\n")
                + String.join("\n", recent);
    }

    private static String capability(Capabilities caps, String... names) {
        if (caps != null) for (String name : names) {
            Object value = caps.getCapability(name);
            if (value != null && !value.toString().isEmpty()) return value.toString();
        }
        return null;
    }

    public static String sanitize(String text) {
        String sanitized = TestData.sanitizeSensitiveData(text);
        // Preserve XML/JSON quoting when a password contains spaces.
        Matcher fields = PRIVATE_FIELD.matcher(sanitized);
        StringBuffer output = new StringBuffer();
        while (fields.find()) {
            String value = fields.group(2);
            if (fields.group(1).matches("(?i)password.*") && value.matches("(?i)[\"']?(?:true|false)[\"']?")) {
                continue; // Android XML accessibility flags.
            }
            char first = value.charAt(0);
            String quote = first == '"' || first == '\'' ? String.valueOf(first) : "";
            fields.appendReplacement(output, "$1" + quote + "[redacted]" + quote);
        }
        fields.appendTail(output);
        return output.toString()
                .replaceAll("(?i)(Authorization[\"']?\\s*[:=]\\s*[\"']?Basic\\s+)[^\\s,\"'<>}]+", "$1[redacted-token]")
                .replaceAll("(?<![\\w.+%+-])[\\w.+%+-]++@[\\w.-]++", "<redacted-email>")
                .replaceAll("\\beyJ[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+", "[redacted-jwt]")
                .replaceAll("(?i)(Bearer|FirebaseToken)\\s+[^\\s\\\"'<>]+", "$1 [redacted-token]")
                .replaceAll("(?i)(about user\\s*\\()[^)]*(\\))", "$1[redacted-uid]$2")
                .replaceAll("(?i)((?:user[_-]?id|localId|firebase[_-]?uid|uid)[\\\"']?\\s*[:=]\\s*[\\\"']?)[A-Za-z0-9_-]{20,128}", "$1[redacted-uid]")
                .replaceAll("(?i)((?:security.?code|verification.?code|code|text)[\\\"']?\\s*[:=]\\s*[\\\"']?)[0-9]{4}(?![0-9])", "$1[redacted-otp]");
    }
}
