package tests;

import lib.ui.KegelCasePageObject;
import lib.ui.ios.IOSCustomKegelListPageObject;
import lib.ui.ios.IOSCustomKegelListPageObject.ExerciseRow;
import lib.ui.ios.IOSCustomKegelWorkoutPageObject;
import org.junit.Assert;
import org.junit.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.Rectangle;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.remote.RemoteWebElement;
import org.openqa.selenium.remote.Response;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/** Recycled cells, clipped visible=true rows, repeated exercises and independent total-duration guard. */
public class IOSCustomKegelSnapshotUnitTests {
    private static class ListDriver extends RemoteWebDriver {
        final List<ExerciseRow> data = new ArrayList<>();
        int offset;
        int total;
        int drags;
        int movementDivisor = 1;
        int clickedRow = -1;
        int closeTaps;
        int hiddenRow = -1;
        boolean stuck;
        boolean editor;
        boolean confirmation;
        boolean open = true;
        boolean androidScrollable;
        boolean renderingSource;
        boolean atomicRowsOnly;
        boolean changeOnRowLookup;
        boolean closeScrollsWithContent;
        int statusBarHeight = 20;
        int sources;
        boolean mutable, picker, wheel, wrongDeletion;
        int selected = -1, removals, additions;
        String intensity;
        final List<ExerciseRow> catalog = new ArrayList<>();
        int screenWidth = 414, screenHeight = 896, closeY = 52;

        ListDriver(int count, boolean identical) {
            int[] seconds = {40, 35, 48, 40, 54, 30, 44, 36, 64}; // 391s, unlike the old 240s bottom-viewport subset.
            String[] titles = {"Clasp", "Waves", "Flicker", "Clasp", "Squeeze", "Flicker", "Waves", "Clasp", "Flicker"};
            for (int i = 0; i < count; i++) {
                int duration = identical ? 10 : seconds[i % seconds.length];
                data.add(new ExerciseRow(identical ? "Clasp" : titles[i % titles.length], "MAX " + duration + " SEC"));
                total += duration;
            }
        }

        @Override protected Response execute(String name, Map<String, ?> arguments) {
            Assert.assertEquals("getCurrentWindowSize", name);
            Response response = new Response();
            java.util.Map<String, Integer> size = new java.util.HashMap<>();
            size.put("width", screenWidth); size.put("height", screenHeight); response.setValue(size);
            return response;
        }

        Rectangle rowBounds(int index) { return new Rectangle(16, 200 + index * 84 - offset, 84, 382); }
        int addY() { return 208 + data.size() * 84 - offset; }
        int maximumOffset() { return Math.max(0, 208 + data.size() * 84 + 30 - 590); }

        @Override public Object executeScript(String script, Object... arguments) {
            if ("mobile: deviceScreenInfo".equals(script))
                return Collections.singletonMap("statusBarSize", Collections.singletonMap("height", statusBarHeight));
            Map<?, ?> args = (Map<?, ?>) arguments[0];
            if ("mobile: tap".equals(script)) {
                closeTaps++;
                if (((Number) args.get("y")).intValue() >= statusBarHeight) open = false;
                return null;
            }
            Assert.assertTrue("Unexpected gesture: " + script,
                    "mobile: dragFromToWithVelocity".equals(script) || "mobile: dragFromToForDuration".equals(script));
            drags++;
            int from = ((Number) args.get("fromY")).intValue(), to = ((Number) args.get("toY")).intValue();
            Assert.assertTrue("Gesture must remain above fixed Start", from > 70 && from < 600 && to > 70 && to < 600);
            if (!stuck) offset = Math.max(0, Math.min(maximumOffset(), offset + (from - to) / movementDivisor));
            return null;
        }

        @Override public WebElement findElement(By by) {
            List<WebElement> found = findElements(by);
            if (found.isEmpty()) throw new org.openqa.selenium.NoSuchElementException(by.toString());
            return found.get(0);
        }

        @Override public List<WebElement> findElements(By by) {
            Assert.assertTrue("Observed fixture uses explicit IDs", by.toString().startsWith("By.id: "));
            String key = by.toString().substring(7);
            if (!open) return Collections.emptyList();
            if (mutable) {
                if (key.startsWith("'") || key.startsWith("\"")) {
                    String title = key.substring(1, key.length() - 1);
                    for (int n = 0; n < catalog.size(); n++) if (catalog.get(n).title.equals(title))
                        return picker ? Collections.singletonList(new Element("pick:" + n,
                                new Rectangle(16, 200, 30, 200), title)) : Collections.emptyList();
                }
                if (("picker".equals(key) || "picked".equals(key) || "pickerSave".equals(key)) && picker
                        || ("intensity".equals(key) || "save".equals(key)) && editor
                        || ("wheel".equals(key) || "wheelSave".equals(key)) && wheel
                        || "delete".equals(key) && confirmation) {
                    return Collections.singletonList(new Element(key, new Rectangle(16, 200, 30, 200), key) {
                        @Override public void sendKeys(CharSequence... values) { intensity = values[0].toString(); }
                        @Override public String getAttribute(String name) {
                            return "wheel".equals(key) && "value".equals(name) ? intensity : super.getAttribute(name);
                        }
                    });
                }
            }
            if ("rows".equals(key)) {
                if (changeOnRowLookup && !renderingSource) {
                    data.set(0, new ExerciseRow("Changed after snapshot", "MAX 40 SEC"));
                    changeOnRowLookup = false;
                }
                List<WebElement> result = new ArrayList<>();
                for (int n = 0; n < data.size(); n++) {
                    Rectangle r = rowBounds(n);
                    // The app exposes only recycled cells and can report a footer-obscured cell as visible.
                    if (n != hiddenRow && r.y + r.height > -20 && r.y < 680) result.add(new RowElement(n));
                }
                return result;
            }
            Rectangle bounds;
            String text = key;
            if ("collection".equals(key) || "screen".equals(key)) bounds = new Rectangle(0, 70, 740, 414);
            else if ("total".equals(key)) { bounds = new Rectangle(100, 100 - offset, 20, 100); text = total + " sec"; }
            else if ("add".equals(key)) bounds = new Rectangle(16, addY(), 30, 382);
            else if ("start".equals(key)) bounds = new Rectangle(16, 600, 50, 382);
            else if ("close".equals(key)) bounds = new Rectangle(screenWidth - 48,
                    closeY - (closeScrollsWithContent ? offset : 0), 28, 28);
            else if ("list".equals(key)) bounds = new Rectangle(16, 200 - offset, data.size() * 84, 382);
            else if ("editor".equals(key) && editor) bounds = new Rectangle(16, 100, 30, 200);
            else if ("remove".equals(key) && editor) bounds = new Rectangle(16, 200, 30, 200);
            else if ("confirm".equals(key) && confirmation) bounds = new Rectangle(16, 200, 30, 200);
            else return Collections.emptyList();
            return Collections.singletonList(new Element(key, bounds, text));
        }

        private String xml(String value) {
            return value.replace("&", "&amp;").replace("'", "&apos;").replace("<", "&lt;").replace(">", "&gt;");
        }

        private String node(String type, String name, Rectangle bounds, String value, String children) {
            return "<XCUIElementType" + type + " name='" + xml(name) + "' label='" + xml(value)
                    + "' value='" + xml(value) + "' visible='true' enabled='true' x='" + bounds.x
                    + "' y='" + bounds.y + "' width='" + bounds.width + "' height='" + bounds.height
                    + "'>" + children + "</XCUIElementType" + type + ">";
        }

        private String control(String type, String key) {
            WebElement element = findElement(By.id(key));
            return node(type, key, element.getRect(), element.getText(), "");
        }

        @Override public String getPageSource() {
            sources++;
            if (!open) return "<XCUIElementTypeApplication/>";
            renderingSource = true;
            try {
                StringBuilder rows = new StringBuilder();
                for (WebElement row : findElements(By.id("rows"))) {
                    Rectangle bounds = row.getRect();
                    String title = row.findElement(By.id("title")).getText();
                    String metadata = row.findElement(By.id("metadata")).getText();
                    rows.append(node("Other", "rows", bounds, "",
                            node("StaticText", "title", bounds, title, "")
                                    + node("StaticText", "metadata", bounds, metadata, "")));
                }
                String collection = node("CollectionView", "collection", findElement(By.id("collection")).getRect(), "",
                        control("StaticText", "total") + rows + control("Button", "add"));
                return node("Application", "Coach", new Rectangle(0, 0, screenHeight, screenWidth), "",
                        collection + control("Button", "start"));
            } finally { renderingSource = false; }
        }

        private class Element extends RemoteWebElement {
            final String key, text;
            final Rectangle bounds;
            Element(String key, Rectangle bounds, String text) { this.key = key; this.bounds = bounds; this.text = text; setId(key); }
            @Override public String getText() { return text; }
            @Override public Rectangle getRect() { return bounds; }
            @Override public boolean isDisplayed() { return true; }
            @Override public boolean isEnabled() { return true; }
            @Override public String getAttribute(String name) {
                if ("scrollable".equals(name)) return String.valueOf(androidScrollable);
                if ("hittable".equals(name) || "enabled".equals(name)) return "true";
                return text;
            }
            @Override public void click() {
                if ("remove".equals(key)) confirmation = true;
                else if (mutable) {
                    if ("add".equals(key)) { picker = true; selected = -1; }
                    else if (key.startsWith("pick:")) selected = Integer.parseInt(key.substring(5));
                    else if ("pickerSave".equals(key)) {
                        Assert.assertTrue(selected >= 0);
                        data.add(new ExerciseRow(catalog.get(selected).title, "BEGINNER 5 SEC"));
                        additions++; picker = false; recalculate();
                    } else if ("delete".equals(key)) {
                        data.remove(wrongDeletion ? data.size() - 1 : clickedRow);
                        removals++; confirmation = false; editor = false; recalculate();
                    } else if ("intensity".equals(key)) wheel = true;
                    else if ("wheelSave".equals(key)) wheel = false;
                    else if ("save".equals(key)) {
                        Assert.assertEquals("Advanced", intensity);
                        ExerciseRow original = catalog.stream().filter(row -> row.title.equals(data.get(clickedRow).title)).findFirst().get();
                        data.set(clickedRow, original); editor = false; recalculate();
                    } else throw new AssertionError("Unexpected mutation: " + key);
                }
                else throw new AssertionError("Unexpected mutation: " + key);
            }
        }

        private void recalculate() {
            total = data.stream().mapToInt(row -> Integer.parseInt(row.metadata.replaceAll(".* (\\d+) SEC", "$1"))).sum();
            offset = Math.min(offset, maximumOffset());
        }

        private class RowElement extends Element {
            final int ordinal;
            RowElement(int ordinal) { super("row", rowBounds(ordinal), data.get(ordinal).title); this.ordinal = ordinal; }
            @Override public Rectangle getRect() {
                Assert.assertFalse("Individual row calls cannot assemble an atomic native frame", atomicRowsOnly && !renderingSource);
                return super.getRect();
            }
            @Override public WebElement findElement(By by) {
                final boolean title = by.equals(By.id("title"))
                        || by.equals(By.xpath("(.//XCUIElementTypeStaticText)[1]"));
                Assert.assertTrue(title || by.equals(By.id("metadata"))
                        || by.equals(By.xpath("(.//XCUIElementTypeStaticText)[2]")));
                return new Element(title ? "title" : "metadata", bounds, title ? data.get(ordinal).title : data.get(ordinal).metadata) {
                    @Override public void click() {
                        Rectangle current = rowBounds(ordinal);
                        Assert.assertTrue("Cannot edit an obscured or offscreen row", current.y >= 70 && current.y + current.height <= 600);
                        clickedRow = ordinal; editor = true;
                    }
                };
            }
        }
    }

    private static class Fixture implements AutoCloseable {
        final Properties values = new Properties();
        final Path path;
        final String oldPlatform = System.getProperty("platform"), oldFixture = System.getProperty("coach.kegelUi.fixture");
        Fixture(boolean android) throws Exception {
            values.setProperty("platform", android ? "android" : "ios"); values.setProperty("app.version", "fixture");
            values.setProperty("environment", "test"); values.setProperty("custom.flow", android ? "android-catalog" : "ios-catalog");
            for (String key : Arrays.asList("collection", "rows", "totalDuration", "add", "start", "close", "screen", "editor", "remove", "confirm", "list"))
                values.setProperty("custom." + key, "id:" + (key.equals("totalDuration") ? "total" : key));
            values.setProperty("custom.row.title", "id:title"); values.setProperty("custom.row.metadata", "id:metadata");
            path = Files.createTempFile("custom-kegel-list-", ".properties");
            try (java.io.Writer out = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) { values.store(out, "Observed structure replay"); }
            System.setProperty("platform", android ? "android" : "ios"); System.setProperty("coach.kegelUi.fixture", path.toString());
        }
        String selector(String key) {
            String value = values.getProperty(key);
            if (value == null) throw new IllegalStateException("Absent optional selector");
            return value;
        }
        IOSCustomKegelListPageObject list(ListDriver driver) {
            return list(driver, null);
        }
        IOSCustomKegelListPageObject list(ListDriver driver, Clock clock) {
            return new IOSCustomKegelListPageObject(driver, this::selector) {
                @Override public WebDriverWait createWait(long seconds) {
                    if (clock != null) return new WebDriverWait(driver, Duration.ofSeconds(seconds),
                            Duration.ZERO, clock, ignored -> { });
                    WebDriverWait wait = new WebDriverWait(driver, Duration.ofMillis(20));
                    wait.pollingEvery(Duration.ZERO);
                    return wait;
                }
            };
        }
        @Override public void close() throws Exception {
            if (oldPlatform == null) System.clearProperty("platform"); else System.setProperty("platform", oldPlatform);
            if (oldFixture == null) System.clearProperty("coach.kegelUi.fixture"); else System.setProperty("coach.kegelUi.fixture", oldFixture);
            Files.deleteIfExists(path);
        }
    }

    private static class ReadClock extends Clock {
        long millis;
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return Instant.ofEpochMilli(millis); }
    }

    private static class SlowListDriver extends ListDriver {
        final ReadClock clock = new ReadClock();
        int viewportReads;
        boolean changes;
        SlowListDriver() { super(1, false); }
        @Override public List<WebElement> findElements(By by) {
            if (by.equals(By.id("rows"))) {
                clock.millis += 13000;
                viewportReads++;
                if (changes) data.set(0, new ExerciseRow("Clasp", "MAX " + (40 + viewportReads) + " SEC"));
            }
            return super.findElements(by);
        }
    }

    @Test public void aSlowStableReadStillRequiresTwoMatchingViewports() throws Exception {
        try (Fixture fixture = new Fixture(false)) {
            SlowListDriver driver = new SlowListDriver();
            Assert.assertEquals(driver.data, fixture.list(driver, driver.clock).snapshot());
            Assert.assertTrue("Stability requires an independent second observation", driver.viewportReads >= 2);
            Assert.assertEquals(-1, driver.clickedRow);
        }
    }

    @Test public void slowChangingViewportsCannotSatisfyStability() throws Exception {
        try (Fixture fixture = new Fixture(false)) {
            SlowListDriver driver = new SlowListDriver(); driver.changes = true;
            try {
                fixture.list(driver, driver.clock).snapshot();
                Assert.fail("Changing rows must not be accepted because their read is slow");
            } catch (org.openqa.selenium.TimeoutException expected) {
                Assert.assertTrue(expected.getMessage().contains("did not settle"));
            }
            Assert.assertEquals(-1, driver.clickedRow);
            Assert.assertFalse(driver.confirmation);
        }
    }

    @Test public void capturesTheEntireRecycledListInOrderWithEveryParameter() throws Exception {
        try (Fixture fixture = new Fixture(false)) {
            ListDriver driver = new ListDriver(9, false);
            Assert.assertEquals(driver.data, fixture.list(driver).snapshot());
            Assert.assertTrue(driver.drags > 0);
            Assert.assertEquals(-1, driver.clickedRow);
        }
    }

    @Test public void aCompleteSnapshotUsesAtomicNativeFrames() throws Exception {
        try (Fixture fixture = new Fixture(false)) {
            ListDriver driver = new ListDriver(9, false); driver.atomicRowsOnly = true;
            Assert.assertEquals(driver.data, fixture.list(driver).snapshot());
            Assert.assertTrue(driver.sources > 1);
            Assert.assertTrue(driver.drags > 0);
            Assert.assertEquals(-1, driver.clickedRow);
        }
    }

    @Test public void aRowChangedAfterTheNativeFrameIsRejectedBeforeEditing() throws Exception {
        try (Fixture fixture = new Fixture(false)) {
            ListDriver driver = new ListDriver(9, false); driver.changeOnRowLookup = true;
            ExerciseRow expected = driver.data.get(0);
            try { fixture.list(driver).openFirstRow(expected); Assert.fail("A changed native row must not be edited"); }
            catch (AssertionError rejected) { Assert.assertTrue(rejected.getMessage().contains("differs")); }
            Assert.assertEquals(-1, driver.clickedRow);
            Assert.assertFalse(driver.editor);
        }
    }

    @Test public void malformedNativeSourceCannotBecomeAnEmptyWorkout() throws Exception {
        try (Fixture fixture = new Fixture(false)) {
            ListDriver driver = new ListDriver(0, false) {
                @Override public String getPageSource() { return "<broken"; }
            };
            try { fixture.list(driver).snapshot(); Assert.fail("Unreadable native source must not pass as an empty workout"); }
            catch (IllegalStateException rejected) { Assert.assertTrue(rejected.getMessage().contains("native")); }
        }
    }

    @Test public void observedRelativeTextSelectorsPreserveTitlesAndSettings() throws Exception {
        try (Fixture fixture = new Fixture(false)) {
            fixture.values.setProperty("custom.row.title", "xpath:(.//XCUIElementTypeStaticText)[1]");
            fixture.values.setProperty("custom.row.metadata", "xpath:(.//XCUIElementTypeStaticText)[2]");
            ListDriver driver = new ListDriver(9, false);
            Assert.assertEquals(driver.data, fixture.list(driver).snapshot());
            Assert.assertEquals(-1, driver.clickedRow);
        }
    }

    private int currentEditorMatches(String source) throws Exception {
        Properties observed = new Properties();
        try (java.io.Reader reader = Files.newBufferedReader(java.nio.file.Paths.get(
                "src/test/resources/kegel/ios-prod-1.16.0.properties"), StandardCharsets.UTF_8)) {
            observed.load(reader);
        }
        String locator = observed.getProperty("custom.editor");
        Assert.assertTrue(locator.startsWith("xpath:"));
        javax.xml.parsers.DocumentBuilderFactory factory = javax.xml.parsers.DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        org.w3c.dom.Document document = factory.newDocumentBuilder().parse(
                new org.xml.sax.InputSource(new java.io.StringReader(source)));
        return ((org.w3c.dom.NodeList) javax.xml.xpath.XPathFactory.newInstance().newXPath().evaluate(
                locator.substring(6), document, javax.xml.xpath.XPathConstants.NODESET)).getLength();
    }

    private String editorPane(String visible) {
        return "<XCUIElementTypeOther visible='" + visible + "'>"
                + "<XCUIElementTypeButton name='GreyBackButton' visible='" + visible + "'/>"
                + "<XCUIElementTypeCollectionView visible='" + visible + "'>"
                + "<XCUIElementTypeStaticText name='TitleBlock.Title' label='ADJUST:' visible='false' y='807'/>"
                + "</XCUIElementTypeCollectionView><XCUIElementTypeButton name='SAVE' visible='" + visible + "' y='800'/>"
                + "</XCUIElementTypeOther>";
    }

    @Test public void currentEditorIsRecognizableWithAdjustBehindFixedSave() throws Exception {
        Assert.assertEquals(1, currentEditorMatches("<XCUIElementTypeApplication>" + editorPane("true") + "</XCUIElementTypeApplication>"));
    }

    @Test public void currentPickerCannotBeMistakenForItsHiddenEditor() throws Exception {
        String picker = "<XCUIElementTypeOther visible='true'><XCUIElementTypeButton name='GreyBackButton' visible='true'/>"
                + "<XCUIElementTypeCollectionView visible='true'><XCUIElementTypeStaticText name='Add exercises' visible='true'/>"
                + "</XCUIElementTypeCollectionView><XCUIElementTypeButton name='SAVE' visible='true'/></XCUIElementTypeOther>";
        Assert.assertEquals(0, currentEditorMatches("<XCUIElementTypeApplication><XCUIElementTypeOther visible='true'>"
                + editorPane("false") + picker + "</XCUIElementTypeOther></XCUIElementTypeApplication>"));
    }

    @Test public void currentWorkoutCannotBeMistakenForTheEditor() throws Exception {
        Assert.assertEquals(0, currentEditorMatches("<XCUIElementTypeApplication><XCUIElementTypeOther visible='true'>"
                + "<XCUIElementTypeButton name='ProgramCloseButtonIcon' visible='true'/>"
                + "<XCUIElementTypeCollectionView visible='true'/><XCUIElementTypeButton name='START WORKOUT' visible='true'/>"
                + "</XCUIElementTypeOther></XCUIElementTypeApplication>"));
    }

    private ListDriver rowsWithNativeRounding(int heightDelta) {
        return new ListDriver(9, false) {
            @Override Rectangle rowBounds(int index) {
                Rectangle bounds = super.rowBounds(index);
                return new Rectangle(bounds.x, bounds.y, bounds.height + heightDelta, bounds.width);
            }
        };
    }

    private ListDriver rowsWithScrollRounding(boolean identical, int heightDelta) {
        ListDriver driver = new ListDriver(9, identical) {
            @Override Rectangle rowBounds(int index) {
                Rectangle bounds = super.rowBounds(index);
                return new Rectangle(bounds.x, bounds.y, bounds.height + (offset == 0 ? 0 : heightDelta), bounds.width);
            }
        };
        driver.movementDivisor = 2;
        return driver;
    }

    @Test public void nativeHeightRoundingAfterShortDragsPreservesEveryRow() throws Exception {
        try (Fixture fixture = new Fixture(false)) {
            ListDriver driver = rowsWithScrollRounding(false, 1);
            Assert.assertEquals(driver.data, fixture.list(driver).snapshot());
            Assert.assertTrue(driver.drags > 0);
            Assert.assertEquals(-1, driver.clickedRow);
        }
    }

    @Test public void nativeHeightRoundingNeverDeduplicatesRepeatedRows() throws Exception {
        try (Fixture fixture = new Fixture(false)) {
            ListDriver driver = rowsWithScrollRounding(true, 1);
            Assert.assertEquals(driver.data, fixture.list(driver).snapshot());
            Assert.assertEquals(9, driver.data.size());
            Assert.assertTrue(driver.drags > 0);
            Assert.assertEquals(-1, driver.clickedRow);
        }
    }

    @Test public void largerHeightChangesAfterScrollingRemainRejected() throws Exception {
        try (Fixture fixture = new Fixture(false)) {
            ListDriver driver = rowsWithScrollRounding(false, 2);
            try { fixture.list(driver).snapshot(); Assert.fail("A larger structural change must fail before editing"); }
            catch (AssertionError expected) { Assert.assertTrue(expected.getMessage().contains("discontinuous")); }
            Assert.assertTrue(driver.drags > 0);
            Assert.assertEquals(-1, driver.clickedRow);
            Assert.assertFalse(driver.confirmation);
        }
    }

    @Test public void onePointNativeOverlapPreservesTheCompleteOrderedList() throws Exception {
        try (Fixture fixture = new Fixture(false)) {
            ListDriver driver = rowsWithNativeRounding(1);
            Assert.assertEquals(driver.data, fixture.list(driver).snapshot());
            Assert.assertEquals(-1, driver.clickedRow);
        }
    }

    @Test public void onePointNativeGapPreservesTheCompleteOrderedList() throws Exception {
        try (Fixture fixture = new Fixture(false)) {
            ListDriver driver = rowsWithNativeRounding(-1);
            Assert.assertEquals(driver.data, fixture.list(driver).snapshot());
            Assert.assertEquals(-1, driver.clickedRow);
        }
    }

    private void assertInvalidSpacingRejected(int heightDelta) throws Exception {
        try (Fixture fixture = new Fixture(false)) {
            ListDriver driver = rowsWithNativeRounding(heightDelta);
            try { fixture.list(driver).snapshot(); Assert.fail("A real row gap or overlap must be rejected"); }
            catch (AssertionError expected) { Assert.assertTrue(expected.getMessage().contains("discontinuous")); }
            Assert.assertEquals(-1, driver.clickedRow);
            Assert.assertFalse(driver.confirmation);
        }
    }

    @Test public void aTwoPointGapStillFailsBeforeEditing() throws Exception {
        assertInvalidSpacingRejected(-2);
    }

    @Test public void aTwoPointOverlapStillFailsBeforeEditing() throws Exception {
        assertInvalidSpacingRejected(2);
    }

    @Test public void identicalRepeatedExercisesAreNeverDeduplicated() throws Exception {
        try (Fixture fixture = new Fixture(false)) {
            ListDriver driver = new ListDriver(9, true);
            Assert.assertEquals(driver.data, fixture.list(driver).snapshot());
            Assert.assertEquals(9, fixture.list(driver).snapshot().size());
        }
    }

    @Test public void anEmptyWorkoutRequiresNoInventedExercise() throws Exception {
        try (Fixture fixture = new Fixture(false)) {
            Assert.assertTrue(fixture.list(new ListDriver(0, false)).snapshot().isEmpty());
        }
    }

    @Test public void collectionCanBeRewoundFromTheBottomAndReadAgain() throws Exception {
        try (Fixture fixture = new Fixture(false)) {
            ListDriver driver = new ListDriver(9, false); driver.offset = driver.maximumOffset();
            Assert.assertEquals(driver.data, fixture.list(driver).snapshot());
        }
    }

    @Test public void scrollingNeverPressesAPartlyVisibleAddButton() throws Exception {
        try (Fixture fixture = new Fixture(false)) {
            ListDriver driver = new ListDriver(9, false) {
                @Override public Object executeScript(String script, Object... arguments) {
                    Map<?, ?> args = (Map<?, ?>) arguments[0];
                    int from = ((Number) args.get("fromY")).intValue();
                    int to = ((Number) args.get("toY")).intValue();
                    if (from > to) Assert.assertFalse("Scroll started on Add exercise instead of the list",
                            from >= addY() && from < addY() + 30);
                    return super.executeScript(script, arguments);
                }
            };
            Assert.assertEquals(driver.data, fixture.list(driver).snapshot());
            Assert.assertEquals(driver.data, fixture.list(driver).snapshot());
            Assert.assertEquals(-1, driver.clickedRow);
            Assert.assertFalse(driver.editor);
        }
    }

    @Test public void aMissingRenderedRowCannotSatisfyCompleteness() throws Exception {
        try (Fixture fixture = new Fixture(false)) {
            ListDriver driver = new ListDriver(9, false); driver.hiddenRow = 2;
            try { fixture.list(driver).snapshot(); Assert.fail("A gap must fail before editing"); }
            catch (AssertionError expected) { Assert.assertTrue(expected.getMessage().contains("discontinuous")); }
            Assert.assertEquals(-1, driver.clickedRow);
        }
    }

    @Test public void aNonmovingListCannotBeMistakenForItsEnd() throws Exception {
        try (Fixture fixture = new Fixture(false)) {
            ListDriver driver = new ListDriver(9, false); driver.stuck = true;
            try { fixture.list(driver).snapshot(); Assert.fail("Add was not reached"); }
            catch (AssertionError expected) { Assert.assertTrue(expected.getMessage().contains("did not move")); }
        }
    }

    @Test public void openingTheLastDuplicateRequiresTheEntireValidatedSnapshot() throws Exception {
        try (Fixture fixture = new Fixture(false)) {
            ListDriver driver = new ListDriver(9, true);
            fixture.list(driver).openLastRow(driver.data);
            Assert.assertEquals(8, driver.clickedRow);
        }
    }

    @Test public void aChangedExerciseFailsBeforeOpeningItsEditor() throws Exception {
        try (Fixture fixture = new Fixture(false)) {
            ListDriver driver = new ListDriver(9, false);
            List<ExerciseRow> before = new ArrayList<>(driver.data);
            before.set(7, new ExerciseRow("Another exercise", "MAX 36 SEC"));
            try { fixture.list(driver).openLastRow(before); Assert.fail("Settings changed"); }
            catch (AssertionError expected) { Assert.assertTrue(expected.getMessage().contains("validated snapshot")); }
            Assert.assertEquals(-1, driver.clickedRow);
        }
    }

    @Test public void sharedIosSnapshotRetainsTheIndependent391SecondGuard() throws Exception {
        try (Fixture fixture = new Fixture(false)) {
            ListDriver driver = new ListDriver(9, false);
            List<KegelCasePageObject.Exercise> result = new KegelCasePageObject(driver).snapshot();
            Assert.assertEquals(9, result.size());
            Assert.assertEquals("Clasp {intensity=MAX, duration=40}", result.get(0).toString());
            Assert.assertEquals("Flicker {intensity=MAX, duration=64}", result.get(8).toString());
        }
    }

    @Test public void aWrongTotalStillFailsBeforeAnyRemoval() throws Exception {
        try (Fixture fixture = new Fixture(false)) {
            ListDriver driver = new ListDriver(3, false); driver.total++;
            try { new KegelCasePageObject(driver).requestFirstRemoval(); Assert.fail("Wrong total accepted"); }
            catch (AssertionError expected) { Assert.assertTrue(expected.getMessage().contains("total duration differs")); }
            Assert.assertEquals(-1, driver.clickedRow);
            Assert.assertFalse(driver.confirmation);
        }
    }

    @Test public void removalPreparationRevealsTheFirstRowRatherThanTheBottomViewport() throws Exception {
        try (Fixture fixture = new Fixture(false)) {
            ListDriver driver = new ListDriver(9, false);
            new KegelCasePageObject(driver).requestFirstRemoval();
            Assert.assertEquals(0, driver.clickedRow);
            Assert.assertTrue(driver.confirmation);
        }
    }

    @Test public void fixedHeaderCloseIsUsableAboveTheCollectionContentViewport() throws Exception {
        try (Fixture fixture = new Fixture(false)) {
            ListDriver driver = new ListDriver(9, false); driver.offset = driver.maximumOffset();
            new KegelCasePageObject(driver).closeCustomWorkoutIfOpen();
            Assert.assertFalse(driver.open);
            Assert.assertEquals(1, driver.closeTaps);
        }
    }

    @Test public void androidDurationStillIncludesRestAndUsesItsExpandedListContract() throws Exception {
        try (Fixture fixture = new Fixture(true)) {
            ListDriver driver = new ListDriver(3, false); driver.total = 500;
            Assert.assertEquals(3, new KegelCasePageObject(driver).snapshot().size());
            Assert.assertEquals(0, driver.drags);
        }
    }

    @Test public void compactPhoneHeaderUsesNativeHittabilityInsteadOfANotchedPhoneInset() throws Exception {
        try (Fixture fixture = new Fixture(false)) {
            ListDriver driver = new ListDriver(9, false);
            driver.screenWidth = 375; driver.screenHeight = 667; driver.closeY = 28;
            new KegelCasePageObject(driver).closeCustomWorkoutIfOpen();
            Assert.assertFalse(driver.open);
            Assert.assertEquals(1, driver.closeTaps);
            Assert.assertEquals("A compact phone header below its own status bar must stay usable", 0, driver.drags);
        }
    }

    @Test public void aHittableCloseBehindTheStatusBarMustBeRevealedBeforeTapping() throws Exception {
        try (Fixture fixture = new Fixture(false)) {
            ListDriver driver = new ListDriver(9, false);
            driver.statusBarHeight = 48; driver.closeY = 56;
            driver.closeScrollsWithContent = true; driver.offset = 40;
            fixture.list(driver).closeWorkout();
            Assert.assertFalse("A tap in the system status bar must not stand in for closing the workout", driver.open);
            Assert.assertEquals(1, driver.closeTaps);
            Assert.assertTrue("The partly obscured header must be scrolled into the usable screen", driver.drags > 0);
        }
    }

    @Test public void missingSystemBarGeometryFailsBeforeAnyCloseTap() throws Exception {
        try (Fixture fixture = new Fixture(false)) {
            ListDriver driver = new ListDriver(9, false) {
                @Override public Object executeScript(String script, Object... arguments) {
                    if ("mobile: deviceScreenInfo".equals(script)) return Collections.emptyMap();
                    return super.executeScript(script, arguments);
                }
            };
            boolean rejected = false;
            try { fixture.list(driver).closeWorkout(); }
            catch (AssertionError expected) {
                Assert.assertTrue(expected.getMessage().contains("status bar"));
                rejected = true;
            }
            Assert.assertTrue("Unknown system obstruction must not be replaced by a guessed inset", rejected);
            Assert.assertEquals(0, driver.closeTaps);
            Assert.assertEquals(0, driver.drags);
        }
    }

    @Test public void androidScrollableListsRemainRejectedBeforeMutation() throws Exception {
        try (Fixture fixture = new Fixture(true)) {
            ListDriver driver = new ListDriver(3, false); driver.androidScrollable = true;
            try { new KegelCasePageObject(driver).snapshot(); Assert.fail("Scrollable Android list accepted"); }
            catch (AssertionError expected) { Assert.assertTrue(expected.getMessage().contains("non-scrollable")); }
            Assert.assertEquals(-1, driver.clickedRow);
        }
    }

    @Test public void tenUniqueRowsUseFewerAtomicReadsWithoutLosingAnAnchor() throws Exception {
        try (Fixture fixture = new Fixture(false)) {
            ListDriver driver = tenExerciseDriver();
            Assert.assertEquals(driver.data, fixture.list(driver).snapshot());
            Assert.assertTrue("The old ten-row traversal needed 20 source reads", driver.sources < 20);
            Assert.assertTrue("The old ten-row traversal needed nine downward drags", driver.drags < 9);
        }
    }

    @Test public void tailProofAvoidsASecondTraversalButRejectsAChangedViewport() throws Exception {
        try (Fixture fixture = new Fixture(false)) {
            ListDriver driver = tenExerciseDriver();
            IOSCustomKegelListPageObject list = fixture.list(driver);
            IOSCustomKegelListPageObject.Snapshot proof = list.capture();
            int drags = driver.drags;
            list.openLastRow(proof);
            Assert.assertEquals(9, driver.clickedRow);
            Assert.assertEquals("Opening an unchanged validated tail must not scroll again", drags, driver.drags);
            driver.clickedRow = -1; driver.data.set(9, new ExerciseRow("Changed", "ADVANCED 25 SEC"));
            try { list.openLastRow(proof); Assert.fail("An old proof cannot authorize editing changed content"); }
            catch (AssertionError expected) { Assert.assertTrue(expected.getMessage().contains("validated snapshot")); }
            Assert.assertEquals(-1, driver.clickedRow);
        }
    }

    private ListDriver tenExerciseDriver() {
        ListDriver driver = new ListDriver(0, false);
        int[] durations = {32, 39, 48, 32, 48, 40, 54, 49, 24, 25};
        String[] titles = {"Stairway", "Slow Ladder", "Kick", "Ladder", "Slow Clasp", "Max Waves", "Clasp", "Inverted Clasp", "Flicker", "Squeeze"};
        for (int n = 0; n < titles.length; n++) driver.data.add(new ExerciseRow(titles[n], "ADVANCED " + durations[n] + " SEC"));
        driver.recalculate(); driver.catalog.addAll(driver.data);
        return driver;
    }

    private IOSCustomKegelWorkoutPageObject workout(Fixture fixture, ListDriver driver) {
        driver.mutable = true;
        for (String key : Arrays.asList("delete", "picker", "picked", "wheel", "save"))
            fixture.values.setProperty("custom." + key, "id:" + key);
        fixture.values.setProperty("custom.pick", "id:{value}");
        fixture.values.setProperty("custom.picker.save", "id:pickerSave");
        fixture.values.setProperty("custom.edit.intensity", "id:intensity");
        fixture.values.setProperty("custom.wheel.save", "id:wheelSave");
        return new IOSCustomKegelWorkoutPageObject(driver, fixture::selector, ignored -> { });
    }

    @Test public void removalAndPrefixRestorationRetainAllTenExercisesAnd391Seconds() throws Exception {
        try (Fixture fixture = new Fixture(false)) {
            ListDriver driver = tenExerciseDriver(); List<ExerciseRow> baseline = new ArrayList<>(driver.data);
            IOSCustomKegelWorkoutPageObject workout = workout(fixture, driver);
            workout.removeAll(); Assert.assertTrue(driver.data.isEmpty()); Assert.assertEquals(0, driver.total);
            workout.add(baseline.get(0)); Assert.assertEquals(baseline.subList(0, 1), driver.data);
            workout.restore(baseline);
            Assert.assertEquals(baseline, driver.data); Assert.assertEquals(391, driver.total);
            Assert.assertEquals("The correctly restored first exercise must not be deleted again", 10, driver.removals);
            Assert.assertEquals(10, driver.additions);
        }
    }

    @Test public void aWrongDeletionFailsBeforeTheNextMutation() throws Exception {
        try (Fixture fixture = new Fixture(false)) {
            ListDriver driver = tenExerciseDriver(); driver.wrongDeletion = true;
            try { workout(fixture, driver).removeAll(); Assert.fail("Deleting the wrong row must not pass on count alone"); }
            catch (AssertionError expected) { Assert.assertTrue(expected.getMessage().contains("order or settings")); }
            Assert.assertEquals(1, driver.removals); Assert.assertEquals(0, driver.additions);
        }
    }

    @Test public void aNonPrefixRestorationStillRebuildsTheWholeOriginalWorkout() throws Exception {
        try (Fixture fixture = new Fixture(false)) {
            ListDriver driver = tenExerciseDriver(); List<ExerciseRow> baseline = new ArrayList<>(driver.data);
            driver.data.remove(0); driver.recalculate();
            workout(fixture, driver).restore(baseline);
            Assert.assertEquals(baseline, driver.data); Assert.assertEquals(391, driver.total);
            Assert.assertEquals(9, driver.removals); Assert.assertEquals(10, driver.additions);
        }
    }
}
