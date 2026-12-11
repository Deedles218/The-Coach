package tests;

import lib.TestData;
import org.junit.Assert;
import org.junit.Test;

import java.util.LinkedHashMap;
import java.util.Map;

/** Credential/link protection for failure XML and report attachments, without a device. */
public class KegelOctoberDataUnitTests {
    private static class KegelSnapshotMode extends KegelOctoberCasesTests {
        boolean snapshotEnabled() throws Exception {
            prepareKegelUi();
            return accountUserDataEnabled();
        }
    }

    @Test
    public void reviewedPreprodKegelFixtureEnablesBackendRestoration() throws Exception {
        Map<String, String> previous = new LinkedHashMap<>();
        for (String property : new String[]{"platform", "coach.fixture.environment",
                "coach.kegelUi.fixture", "coach.qa.userdata.enabled"}) {
            previous.put(property, System.getProperty(property));
        }
        try {
            System.setProperty("platform", "ios");
            System.setProperty("coach.fixture.environment", "prebuilt");
            System.clearProperty("coach.qa.userdata.enabled");
            KegelSnapshotMode mode = new KegelSnapshotMode();
            System.setProperty("coach.kegelUi.fixture", "src/test/resources/kegel/ios-prod-1.16.0.properties");
            Assert.assertFalse(mode.snapshotEnabled());
            System.setProperty("coach.kegelUi.fixture", "src/test/resources/kegel/ios-preprod-1.13.29.properties");
            Assert.assertTrue(mode.snapshotEnabled());
            System.setProperty("coach.qa.userdata.enabled", "false");
            Assert.assertFalse(mode.snapshotEnabled());
        } finally {
            for (Map.Entry<String, String> entry : previous.entrySet()) {
                if (entry.getValue() == null) System.clearProperty(entry.getKey());
                else System.setProperty(entry.getKey(), entry.getValue());
            }
        }
    }

    @Test
    public void octoberAccountsAndMarketingLinkAreRedactedFromArtifacts() throws Exception {
        for (String caseId : new String[]{"coa8094", "coa8096", "coa8170", "coa8171", "coa7937"}) {
            for (String field : new String[]{"email", "otp", "link"}) {
                String property = "coach." + caseId + "." + field;
                String original = System.getProperty(property);
                String secret = "private-" + caseId + "-" + field;
                try {
                    System.setProperty(property, secret);
                    String artifact = "<node value=\"" + secret + "\">" + secret + "</node>";
                    String redacted = TestData.sanitizeSensitiveData(artifact);
                    Assert.assertFalse("Secret leaked into failure artifact", redacted.contains(secret));
                    Assert.assertTrue("Sanitizer removed unrelated artifact content", redacted.contains("<node value="));
                    if ("link".equals(field)) {
                        javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(
                                new org.xml.sax.InputSource(new java.io.StringReader(redacted)));
                    }
                } finally {
                    if (original == null) System.clearProperty(property);
                    else System.setProperty(property, original);
                }
            }
        }
    }
}
