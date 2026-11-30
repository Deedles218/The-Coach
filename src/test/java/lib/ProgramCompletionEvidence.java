package lib;

import org.junit.Assert;
import org.openqa.selenium.json.Json;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Collect preprod fixture observations; native UI completes the activity. */
public final class ProgramCompletionEvidence {
    private final Path folder;
    public ProgramCompletionEvidence(Path folder) throws Exception {
        this.folder = folder;
        Files.createDirectories(folder);
    }
    @SuppressWarnings("unchecked")
    public Map<String,Object> call(String operation, String name, String... options) throws Exception {
        Path result = folder.resolve(name + ".json"), log = folder.resolve(name + ".log");
        List<String> command = new ArrayList<>(Arrays.asList("python3", "scripts/program_completion_fixture.py",
                operation, "--device", System.getProperty("ios.udid", System.getenv("IOS_UDID")), "--bundle",
                Platform.getInstance().getIOSBundleId(), "--output", result.toString()));
        command.addAll(Arrays.asList(options));
        Process process = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try {
            Assert.assertTrue("Completion API helper timed out; see " + log, process.waitFor(120, TimeUnit.SECONDS));
            Assert.assertTrue("Completion helper produced no result; see " + log, Files.isRegularFile(result));
            Map<String,Object> data = new Json().toType(new String(Files.readAllBytes(result), StandardCharsets.UTF_8), Map.class);
            Assert.assertEquals("Completion API helper: " + data.get("error"), "OK", data.get("result"));
            Assert.assertEquals("Completion API helper failed; see " + log, 0, process.exitValue());
            return data;
        } finally {
            if (process.isAlive()) process.destroyForcibly();
        }
    }
}
