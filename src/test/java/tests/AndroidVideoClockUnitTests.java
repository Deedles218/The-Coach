package tests;

import lib.ui.VideoLessonPlayerPageObject;
import org.junit.Assert;
import org.junit.Test;

public class AndroidVideoClockUnitTests {
    private static final String PREFIX = "com.vamapps.thecoach.forher:id/";
    private String clock(String name, String value, boolean visible) {
        return "<node resource-id='" + PREFIX + name + "' text='" + value + "' displayed='" + visible + "'/>";
    }
    @Test public void readsBothClocksFromOneVisibleSnapshot() {
        Assert.assertArrayEquals(new int[]{176, 208}, VideoLessonPlayerPageObject.androidClockSnapshot(
                "<hierarchy>" + clock("exo_position", "02:56", true) + clock("exo_duration", "03:28", true) + "</hierarchy>", PREFIX));
    }
    @Test public void hiddenOrIncompleteControlsRequireAnotherSnapshot() {
        for (String xml : new String[]{"<hierarchy/>", "<hierarchy>" + clock("exo_position", "02:56", true) + "</hierarchy>",
                "<hierarchy>" + clock("exo_position", "02:56", true) + clock("exo_duration", "03:28", false) + "</hierarchy>"}) {
            Assert.assertNull(VideoLessonPlayerPageObject.androidClockSnapshot(xml, PREFIX));
        }
    }
    @Test public void anotherPackagesClockCannotCompleteTheSnapshot() {
        String xml = "<hierarchy>" + clock("exo_position", "02:56", true)
                + clock("exo_duration", "03:28", true).replace(PREFIX, "other.app:id/") + "</hierarchy>";
        Assert.assertNull(VideoLessonPlayerPageObject.androidClockSnapshot(xml, PREFIX));
    }
}
