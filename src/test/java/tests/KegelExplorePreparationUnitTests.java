package tests;

import lib.ui.DailyPlanPageObject;
import lib.ui.KegelCasePageObject;
import org.junit.Assert;
import org.junit.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.remote.RemoteWebDriver;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Explore uses the existing workout without selecting or replacing a programme. */
public class KegelExplorePreparationUnitTests {
    private static final class NoNavigationDriver extends RemoteWebDriver {
        @Override public List<WebElement> findElements(By by) {
            throw new AssertionError("Explore preparation must not navigate programme selectors: " + by);
        }
        @Override public WebElement findElement(By by) {
            throw new AssertionError("Explore preparation must not look up programme controls: " + by);
        }
    }

    private static final class Daily extends DailyPlanPageObject {
        int reads;
        Daily(RemoteWebDriver driver) { super(driver); }
        @Override public String getActiveProgramName() { reads++; return "Last Longer"; }
        @Override public String getCurrentDayLabel() { reads++; return "Stage 2 of 7"; }
        @Override public String getProgramProgressValue() { reads++; return "2 %"; }
    }

    private void prepare(String platform, boolean explore, boolean custom, String expectedMissing) throws Exception {
        String oldPlatform = System.getProperty("platform");
        String oldFixture = System.getProperty("coach.kegelUi.fixture");
        Path fixture = Files.createTempFile("coach-explore-kegel-", ".properties");
        try {
            Files.write(fixture, ("platform=" + platform + "\napp.version=unit\nenvironment=unit\n"
                    + (explore ? "custom.entry=explore\n" : "")).getBytes(StandardCharsets.UTF_8));
            System.setProperty("platform", platform);
            System.setProperty("coach.kegelUi.fixture", fixture.toString());
            NoNavigationDriver driver = new NoNavigationDriver();
            Daily daily = new Daily(driver);
            try {
                new KegelCasePageObject(driver).prepareProgram(daily, custom);
                Assert.assertNull("The legacy programme requirement was bypassed", expectedMissing);
                Assert.assertEquals("Both original and workout state must be captured", 6, daily.reads);
            } catch (IllegalStateException missing) {
                Assert.assertNotNull("Unexpected missing data", expectedMissing);
                Assert.assertTrue(missing.getMessage().contains(expectedMissing));
            }
        } finally {
            if (oldPlatform == null) System.clearProperty("platform"); else System.setProperty("platform", oldPlatform);
            if (oldFixture == null) System.clearProperty("coach.kegelUi.fixture"); else System.setProperty("coach.kegelUi.fixture", oldFixture);
            Files.deleteIfExists(fixture);
        }
    }

    @Test public void androidExploreKeepsProgrammeAndProgressWithoutRetainSelection() throws Exception {
        prepare("android", true, true, null);
    }
    @Test public void iosExploreKeepsItsExistingProgrammeAndProgressContract() throws Exception {
        prepare("ios", true, true, null);
    }
    @Test public void legacyAndroidCustomStillRequiresItsProgrammeFixture() throws Exception {
        prepare("android", false, true, "custom.program");
    }
    @Test public void exploreCustomDoesNotBypassRegularWorkoutPreparation() throws Exception {
        prepare("android", true, false, "regular.program");
    }
    @Test(expected = AssertionError.class) public void browserCannotUseNativeExplorePreparation() throws Exception {
        prepare("mw", true, true, null);
    }
}
