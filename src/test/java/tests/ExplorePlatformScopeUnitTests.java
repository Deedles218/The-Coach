package tests;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.Description;
import org.junit.runner.Request;
import org.junit.runners.model.Statement;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Exercise the real JUnit descriptions and scope check without creating a mobile session. */
public class ExplorePlatformScopeUnitTests {
    private Set<String> supported(String platform) throws Throwable {
        String previous = System.getProperty("platform");
        Set<String> names = new HashSet<>();
        try {
            System.setProperty("platform", platform);
            for (Description method : Request.aClass(ExploreTests.class).getRunner().getDescription().getChildren()) {
                class Probe extends ExploreTests {
                    @Override protected boolean isAllureReportingEnabled() { return false; }
                    boolean supported() { return isPlatformSupported(); }
                }
                Probe probe = new Probe();
                probe.sessionLifecycle.apply(new Statement() {
                    @Override public void evaluate() {
                        if (probe.supported()) names.add(method.getMethodName());
                    }
                }, method).evaluate();
            }
        } finally {
            if (previous == null) System.clearProperty("platform");
            else System.setProperty("platform", previous);
        }
        return names;
    }

    @Test public void androidRunsEverySharedScenarioAndNoIosOnlySetup() throws Throwable {
        Assert.assertEquals(new HashSet<>(Arrays.asList("testCurrentExploreNavigationAcrossPlatforms",
                "testProgramCatalogContainsCards", "testRemovedCoursesAndPracticesStayAbsent",
                "testSwipeToLastProgramAndOpenIt", "testProgramCardOpensDetails")), supported("android"));
    }

    @Test public void iosRetainsTheSharedAndLegacyCatalogAssertions() throws Throwable {
        Set<String> ios = supported("ios");
        Assert.assertEquals(17, ios.size());
        Assert.assertTrue(ios.contains("testCourseCardsAreCompactAndOpenDetails"));
        Assert.assertTrue(ios.containsAll(supported("android")));
    }
}
