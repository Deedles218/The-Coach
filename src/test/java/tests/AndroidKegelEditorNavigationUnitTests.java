package tests;

import lib.ui.KegelCasePageObject;
import org.junit.Assert;
import org.junit.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.Rectangle;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.remote.RemoteWebElement;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** An Android editor header can leave the viewport after scrolling to Remove. */
public class AndroidKegelEditorNavigationUnitTests {
    private static final class Driver extends RemoteWebDriver {
        boolean headerVisible;
        boolean editorOpen = true;
        boolean confirmOpen = true;
        int scrolls;
        final List<String> taps = new ArrayList<>();
        final boolean android;
        Driver(boolean android) { this.android = android; headerVisible = !android; }
        @Override public List<WebElement> findElements(By by) {
            String key = by.toString().replace("By.id: ", "");
            if (java.util.Arrays.asList("wheel", "picker", "list", "rows").contains(key)
                    || ("editor".equals(key) && !editorOpen)
                    || ("close".equals(key) && !editorOpen)
                    || ("confirm".equals(key) && !confirmOpen)) return Collections.emptyList();
            Assert.assertTrue("Unexpected UI lookup " + by,
                    java.util.Arrays.asList("collection", "close", "cancel", "confirm", "editor", "duration", "add", "screen").contains(key));
            return Collections.singletonList(new RemoteWebElement() {
                { setId("editor-scroll"); }
                @Override public boolean isDisplayed() { return true; }
                @Override public boolean isEnabled() { return true; }
                @Override public String getAttribute(String name) { return "true"; }
                @Override public String getText() { return "duration".equals(key) ? "0 sec" : key; }
                @Override public Rectangle getRect() {
                    if ("collection".equals(key)) return new Rectangle(0, 100, 300, 100);
                    return new Rectangle(10, "close".equals(key) && !headerVisible ? 450 : 110, 30, 60);
                }
                @Override public void click() {
                    if ("close".equals(key)) {
                        Assert.assertTrue("Editor close must be inside the viewport before tapping", headerVisible);
                        editorOpen = false;
                    }
                    if ("cancel".equals(key)) confirmOpen = false;
                    taps.add(key);
                }
            });
        }
        @Override public WebElement findElement(By by) {
            List<WebElement> found = findElements(by);
            if (found.isEmpty()) throw new org.openqa.selenium.NoSuchElementException(by.toString());
            return found.get(0);
        }
        @Override public Object executeScript(String script, Object... args) {
            Assert.assertTrue(android);
            Assert.assertEquals("mobile: scrollGesture", script);
            Map<?, ?> gesture = (Map<?, ?>) args[0];
            Assert.assertEquals("editor-scroll", gesture.get("elementId"));
            Assert.assertEquals("up", gesture.get("direction"));
            headerVisible = true;
            scrolls++;
            return true;
        }
    }

    private void verify(boolean android, boolean restoration) throws Exception {
        String oldPlatform = System.getProperty("platform");
        String oldFixture = System.getProperty("coach.kegelUi.fixture");
        Path fixture = Files.createTempFile("coach-editor-navigation-", ".properties");
        try {
            Files.write(fixture, ("platform=" + (android ? "android" : "ios")
                    + "\napp.version=unit\nenvironment=unit\ncustom.flow=" + (android ? "android-catalog" : "ios-catalog")
                    + "\ncustom.editor=id:editor\ncustom.editor.close=id:close\ncustom.collection=id:collection"
                    + "\ncustom.confirm=id:confirm\ncustom.cancel=id:cancel\ncustom.wheel=id:wheel"
                    + "\ncustom.picker=id:picker\ncustom.picker.close=id:pickerClose"
                    + "\ncustom.screen=id:screen\ncustom.fields=intensity,duration"
                    + "\ncustom.totalDuration=id:duration\ncustom.add=id:add\ncustom.list=id:list\ncustom.rows=id:rows\n").getBytes(StandardCharsets.UTF_8));
            System.setProperty("platform", android ? "android" : "ios");
            System.setProperty("coach.kegelUi.fixture", fixture.toString());
            Driver driver = new Driver(android);
            driver.confirmOpen = !restoration;
            KegelCasePageObject screen = new KegelCasePageObject(driver);
            if (restoration) screen.restore(Collections.emptyList()); else screen.cancelRemoval();
            Assert.assertFalse("Editor was left open", driver.editorOpen);
            Assert.assertEquals(android ? 1 : 0, driver.scrolls);
            Assert.assertEquals(restoration ? Collections.singletonList("close")
                    : java.util.Arrays.asList("cancel", "close"), driver.taps);
        } finally {
            if (oldPlatform == null) System.clearProperty("platform"); else System.setProperty("platform", oldPlatform);
            if (oldFixture == null) System.clearProperty("coach.kegelUi.fixture"); else System.setProperty("coach.kegelUi.fixture", oldFixture);
            Files.deleteIfExists(fixture);
        }
    }

    @Test public void androidCancelRevealsTheEditorCloseControl() throws Exception { verify(true, false); }
    @Test public void androidRestorationAlsoRevealsTheEditorCloseControl() throws Exception { verify(true, true); }
    @Test public void iosCancelKeepsItsFixedHeaderContract() throws Exception { verify(false, false); }
}
