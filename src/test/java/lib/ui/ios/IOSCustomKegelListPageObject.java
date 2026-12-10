package lib.ui.ios;

import lib.ui.MainPageObject;
import org.junit.Assert;
import org.openqa.selenium.Rectangle;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import java.io.StringReader;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Collections;
import org.openqa.selenium.Dimension;
import java.util.function.Function;

/** Reads the recycled iOS exercise list without identifying rows by their titles alone. */
public class IOSCustomKegelListPageObject extends MainPageObject {
    private static final int MAX_SCROLLS = 120;
    private static final int FRAME_ROUNDING_TOLERANCE = 1;
    private final Function<String, String> selector;
    private final javax.xml.xpath.XPath xpath = XPathFactory.newInstance().newXPath();

    /** An operation-local proof, never a cache across mutations. */
    public static final class Snapshot {
        public final List<ExerciseRow> rows;
        public final String totalDuration;
        private final PlacedRow last;
        private final String viewportFingerprint;
        private Snapshot(List<ExerciseRow> rows, String totalDuration, PlacedRow last, String fingerprint) {
            this.rows = Collections.unmodifiableList(new ArrayList<>(rows));
            this.totalDuration = totalDuration; this.last = last; this.viewportFingerprint = fingerprint;
        }
    }

    private String observedDuration;
    private String observedViewport;

    public IOSCustomKegelListPageObject(RemoteWebDriver driver, Function<String, String> selector) {
        super(driver);
        this.selector = selector;
    }

    public static final class ExerciseRow {
        public final String title;
        public final String metadata;

        public ExerciseRow(String title, String metadata) {
            this.title = title.trim();
            this.metadata = metadata.trim().replaceAll("\\s+", " ");
            Assert.assertFalse("Exercise title is empty", this.title.isEmpty());
            Assert.assertFalse("Exercise metadata is empty", this.metadata.isEmpty());
        }

        @Override public boolean equals(Object other) {
            if (!(other instanceof ExerciseRow)) return false;
            ExerciseRow row = (ExerciseRow) other;
            return title.equals(row.title) && metadata.equals(row.metadata);
        }
        @Override public int hashCode() { return 31 * title.hashCode() + metadata.hashCode(); }
        @Override public String toString() { return title + " " + metadata; }
    }

    private static final class PlacedRow {
        final ExerciseRow data;
        final Rectangle bounds;
        final int ordinal;
        final int renderedCount;
        PlacedRow(ExerciseRow data, Rectangle bounds, int ordinal, int renderedCount) {
            this.data = data; this.bounds = bounds; this.ordinal = ordinal; this.renderedCount = renderedCount;
        }
    }

    private static final class Viewport {
        final Rectangle bounds;
        final List<PlacedRow> rows = new ArrayList<>();
        final List<PlacedRow> intersecting = new ArrayList<>();
        Rectangle add;
        boolean top;
        String duration;
        Viewport(Rectangle bounds) { this.bounds = bounds; }
        String fingerprint() {
            StringBuilder result = new StringBuilder();
            for (PlacedRow row : intersecting) result.append(row.data).append(row.bounds);
            return result.append(" add=").append(add).append(" duration=").append(duration).toString();
        }
    }

    public Rectangle viewport() {
        Rectangle collection = visible("custom.collection").getRect();
        List<Rectangle> footers = new ArrayList<>();
        for (String key : new String[]{"custom.start", "custom.save", "custom.footer"}) {
            String locator;
            try { locator = selector.apply(key); }
            catch (IllegalStateException absentOptionalKey) { continue; }
            for (WebElement footer : driver.findElements(getLocatorByString(locator))) {
                if (footer.isDisplayed()) footers.add(footer.getRect());
            }
        }
        return viewport(collection, footers, driver.manage().window().getSize());
    }

    private Rectangle viewport(Rectangle collection, List<Rectangle> footers, org.openqa.selenium.Dimension screen) {
        int top = Math.max(70, collection.y);
        int bottom = Math.min(screen.height, collection.y + collection.height);
        for (Rectangle footer : footers) bottom = Math.min(bottom, footer.y);
        int left = Math.max(0, collection.x), right = Math.min(screen.width, collection.x + collection.width);
        Assert.assertTrue("Custom Kegel has no unobstructed list viewport", bottom > top && right > left);
        return new Rectangle(left, top, bottom - top, right - left);
    }

    public boolean controlInViewport(String locator) {
        Rectangle viewport = viewport();
        for (WebElement element : driver.findElements(getLocatorByString(locator))) {
            if (element.isDisplayed() && contains(viewport, element.getRect())) return true;
        }
        return false;
    }

    public List<ExerciseRow> snapshot() {
        return capture().rows;
    }

    public Snapshot capture() {
        List<ExerciseRow> result = new ArrayList<>();
        PlacedRow last = walk(result, -1, null);
        return new Snapshot(result, observedDuration, last, observedViewport);
    }

    /** Revalidate the unchanged tail in place instead of traversing the list a second time. */
    public void openLastRow(Snapshot proof) {
        Assert.assertNotNull("Cannot edit the last row of an empty snapshot", proof.last);
        Viewport current = settledViewport(driver.manage().window().getSize());
        Assert.assertEquals("Exercise viewport differs from the validated snapshot before editing its last row",
                proof.viewportFingerprint, current.fingerprint());
        WebElement row = nativeRow(proof.last);
        row.findElement(getLocatorByString(selector.apply("custom.row.title"))).click();
    }

    /** The top anchor proves that this is the first row, even when later rows are identical. */
    public void openFirstRow(ExerciseRow expected) {
        WebElement row = nativeRow(walk(new ArrayList<>(), 0, expected));
        row.findElement(getLocatorByString(selector.apply("custom.row.title"))).click();
    }

    /** Recheck the whole list before editing the last newly added row during restoration. */
    public void openLastRow(List<ExerciseRow> validatedSnapshot) {
        Assert.assertFalse("Cannot edit the last row of an empty snapshot", validatedSnapshot.isEmpty());
        List<ExerciseRow> current = new ArrayList<>();
        PlacedRow observed = walk(current, -1, null);
        Assert.assertEquals("Exercise list differs from the validated snapshot before editing its last row", validatedSnapshot, current);
        Assert.assertNotNull("The validated last exercise is not fully visible", observed);
        WebElement row = nativeRow(observed);
        row.findElement(getLocatorByString(selector.apply("custom.row.title"))).click();
    }

    private PlacedRow walk(List<ExerciseRow> result, int target, ExerciseRow expected) {
        Dimension screen = driver.manage().window().getSize();
        Viewport previous = rewind(screen);
        observedDuration = previous.duration;
        ExerciseRow first = previous.intersecting.isEmpty() ? null : previous.intersecting.get(0).data;
        List<PlacedRow> oldRows = new ArrayList<>();
        int oldStart = 0;
        int lastDistance = 0;
        for (int step = 0; step <= MAX_SCROLLS; step++) {
            Viewport current = previous;
            List<PlacedRow> rows = current.rows;
            int start = 0;
            if (!rows.isEmpty()) {
                if (oldRows.isEmpty()) {
                    if (first == null) first = current.intersecting.get(0).data;
                    Assert.assertEquals("The first exercise scrolled away before it could be read", first, rows.get(0).data);
                    Assert.assertEquals("The beginning of the exercise list is clipped", current.intersecting.get(0).bounds, rows.get(0).bounds);
                } else {
                    start = oldStart + overlapOffset(oldRows, rows, lastDistance);
                }
                for (int n = 0; n < rows.size(); n++) {
                    int index = start + n;
                    if (index < result.size()) Assert.assertEquals("Exercise data changed while reading the list", result.get(index), rows.get(n).data);
                    else {
                        Assert.assertEquals("Exercise list has an unobserved gap", result.size(), index);
                        result.add(rows.get(n).data);
                    }
                }
                if (target >= start && target < start + rows.size()) {
                    PlacedRow requested = rows.get(target - start);
                    Assert.assertEquals("Exercise at the requested ordinal differs from the validated snapshot", expected, requested.data);
                    return requested;
                }
                oldRows = rows;
                oldStart = start;
            } else Assert.assertTrue("The rendered list lost all overlapping exercise rows", oldRows.isEmpty());

            if (current.add != null) {
                if (!rows.isEmpty()) {
                    Rectangle last = rows.get(rows.size() - 1).bounds;
                    Assert.assertTrue("An exercise is clipped behind Add", last.y + last.height <= current.add.y);
                    Assert.assertEquals("The tail of the exercise list is clipped", rows.get(rows.size() - 1).bounds,
                            current.intersecting.get(current.intersecting.size() - 1).bounds);
                }
                Assert.assertTrue("Requested exercise is absent from the complete list", target < 0);
                observedViewport = current.fingerprint();
                return rows.isEmpty() ? null : rows.get(rows.size() - 1);
            }
            Assert.assertTrue("Custom exercise list did not reach Add", step < MAX_SCROLLS);
            // A short drag at rest retains overlapping rows, including identical repetitions.
            lastDistance = rows.isEmpty() ? 24 : Math.max(8, Math.min(80,
                    rows.stream().mapToInt(row -> row.bounds.height).min().getAsInt() * 2 / 3));
            // Larger drags are safe only with unique anchors; repetitions retain short steps.
            if (rows.size() >= 3 && rows.stream().map(row -> row.data).distinct().count() == rows.size()) {
                int span = rows.get(rows.size() - 1).bounds.y - rows.get(0).bounds.y;
                lastDistance = Math.max(lastDistance, Math.min(current.bounds.height / 2,
                        span - rows.stream().mapToInt(row -> row.bounds.height).max().getAsInt()));
            }
            // Add can intersect the viewport before it is fully visible. Starting at the
            // viewport bottom would press that button instead of scrolling the exercises.
            int from = rows.isEmpty() ? current.bounds.y + current.bounds.height / 2
                    : rows.get(rows.size() - 1).bounds.y + rows.get(rows.size() - 1).bounds.height - 8;
            drag(current.bounds, lastDistance, true, from);
            Viewport after = settledViewport(screen);
            Assert.assertFalse("Custom exercise list did not move and Add is not fully visible",
                    current.fingerprint().equals(after.fingerprint()));
            previous = after;
        }
        throw new AssertionError("Custom Kegel list traversal exceeded its bounded scroll budget");
    }

    private int overlapOffset(List<PlacedRow> oldRows, List<PlacedRow> rows, int distance) {
        List<Integer> candidates = new ArrayList<>();
        for (int offset = 0; offset < oldRows.size(); offset++) {
            int delta = rows.get(0).bounds.y - oldRows.get(offset).bounds.y;
            if (delta > 1 || delta < -distance - 4) continue;
            boolean matches = true;
            int shared = Math.min(oldRows.size() - offset, rows.size());
            for (int n = 0; n < shared; n++) {
                PlacedRow before = oldRows.get(offset + n), after = rows.get(n);
                if (!before.data.equals(after.data) || Math.abs(after.bounds.y - before.bounds.y - delta) > 2
                        || Math.abs(before.bounds.height - after.bounds.height) > FRAME_ROUNDING_TOLERANCE
                        || before.bounds.width != after.bounds.width
                        || Math.abs(before.bounds.x - after.bounds.x) > 2) { matches = false; break; }
            }
            if (matches) candidates.add(offset);
        }
        Assert.assertEquals("Exercise scroll has no unique ordered overlap; a complete snapshot cannot be proved", 1, candidates.size());
        return candidates.get(0);
    }

    private Viewport rewind(Dimension screen) {
        for (int step = 0; step < MAX_SCROLLS; step++) {
            Viewport current = settledViewport(screen);
            if (current.top) return current;
            Rectangle bounds = current.bounds;
            drag(bounds, Math.max(24, bounds.height / 2), false);
        }
        throw new AssertionError("Cannot establish the top of the Custom Kegel list");
    }

    private Viewport settledViewport(Dimension screen) {
        org.openqa.selenium.support.ui.WebDriverWait wait = createWait(10);
        wait.ignoring(StaleElementReferenceException.class)
                .withMessage("Custom Kegel rows did not settle after scrolling");
        // A complete WDA read can take longer than the stability polling budget.
        final String[] previous = {wait.until(ignored -> readViewport(screen)).fingerprint()};
        return wait.until(ignored -> {
                    Viewport current = readViewport(screen);
                    String fingerprint = current.fingerprint();
                    boolean stable = fingerprint.equals(previous[0]);
                    previous[0] = fingerprint;
                    return stable ? current : null;
                });
    }

    private Viewport readViewport(Dimension screen) {
        // Geometry, text and footer positions must belong to one accessibility snapshot.
        Document document = nativeDocument();
        Element collection = elements(document, selector.apply("custom.collection")).stream()
                .filter(this::visible).findFirst().orElseThrow(() ->
                        new org.openqa.selenium.NoSuchElementException("Native Custom Kegel collection is not visible"));
        List<Rectangle> footers = new ArrayList<>();
        for (String key : new String[]{"custom.start", "custom.save", "custom.footer"}) {
            String locator;
            try { locator = selector.apply(key); }
            catch (IllegalStateException absentOptionalKey) { continue; }
            for (Element footer : elements(document, locator)) if (visible(footer)) footers.add(rectangle(footer));
        }
        Viewport view = new Viewport(viewport(rectangle(collection), footers, screen));
        for (Element total : elements(document, selector.apply("custom.totalDuration"))) {
            if (visible(total) && contains(view.bounds, rectangle(total))) {
                view.top = true;
                view.duration = total.getAttribute("value");
                if (view.duration.trim().isEmpty()) view.duration = total.getAttribute("label");
                if (view.duration.trim().isEmpty()) view.duration = total.getAttribute("name");
                break;
            }
        }
        List<Element> nativeRows = elements(document, selector.apply("custom.rows"));
        for (int ordinal = 0; ordinal < nativeRows.size(); ordinal++) {
            Element element = nativeRows.get(ordinal);
            Rectangle r = rectangle(element);
            if (!visible(element) || r.width <= 0 || r.height <= 0
                    || r.y + r.height <= view.bounds.y || r.y >= view.bounds.y + view.bounds.height) continue;
            ExerciseRow data = new ExerciseRow(text(element, "custom.row.title"), text(element, "custom.row.metadata"));
            PlacedRow row = new PlacedRow(data, r, ordinal, nativeRows.size());
            view.intersecting.add(row);
            if (contains(view.bounds, r)) view.rows.add(row);
        }
        Comparator<PlacedRow> order = Comparator.comparingInt(row -> row.bounds.y);
        view.rows.sort(order); view.intersecting.sort(order);
        for (int n = 1; n < view.intersecting.size(); n++) {
            Rectangle before = view.intersecting.get(n - 1).bounds, after = view.intersecting.get(n).bounds;
            // WDA can round adjacent native frames outward by one point.
            int spacing = after.y - before.y - before.height;
            Assert.assertTrue("Exercise rows are clipped, overlapping or discontinuous (spacing " + spacing + "pt)",
                    Math.abs(spacing) <= FRAME_ROUNDING_TOLERANCE);
        }
        for (Element add : elements(document, selector.apply("custom.add")))
            if (visible(add) && contains(view.bounds, rectangle(add))) view.add = rectangle(add);
        return view;
    }

    private Document nativeDocument() {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setExpandEntityReferences(false);
            javax.xml.parsers.DocumentBuilder builder = factory.newDocumentBuilder();
            builder.setErrorHandler(new org.xml.sax.helpers.DefaultHandler());
            return builder.parse(new InputSource(new StringReader(driver.getPageSource())));
        } catch (javax.xml.parsers.ParserConfigurationException | org.xml.sax.SAXException | java.io.IOException failure) {
            throw new IllegalStateException("Cannot parse native Custom Kegel accessibility tree", failure);
        }
    }

    private List<Element> elements(Node context, String locator) {
        String expression;
        if (locator.startsWith("xpath:")) expression = locator.substring(6);
        else if (locator.startsWith("id:")) expression = ".//*[@name="
                + org.openqa.selenium.support.ui.Quotes.escape(locator.substring(3)) + "]";
        else throw new IllegalArgumentException("Native Custom Kegel source requires an observed XPath or accessibility id");
        try {
            NodeList nodes = (NodeList) xpath.evaluate(expression, context, XPathConstants.NODESET);
            List<Element> result = new ArrayList<>();
            for (int n = 0; n < nodes.getLength(); n++) {
                Assert.assertTrue("Native Custom Kegel selector must identify elements", nodes.item(n) instanceof Element);
                result.add((Element) nodes.item(n));
            }
            return result;
        } catch (javax.xml.xpath.XPathExpressionException invalid) {
            throw new IllegalArgumentException("Invalid observed Custom Kegel XPath", invalid);
        }
    }

    private String text(Element context, String key) {
        List<Element> matches = elements(context, selector.apply(key));
        Assert.assertFalse("Native exercise data is missing: " + key, matches.isEmpty());
        for (String attribute : new String[]{"value", "label", "name"}) {
            String value = matches.get(0).getAttribute(attribute);
            if (!value.trim().isEmpty()) return value;
        }
        throw new AssertionError("Native exercise text is empty: " + key);
    }

    private boolean visible(Element element) { return "true".equalsIgnoreCase(element.getAttribute("visible")); }

    private Rectangle rectangle(Element element) {
        return new Rectangle((int) Double.parseDouble(element.getAttribute("x")),
                (int) Double.parseDouble(element.getAttribute("y")),
                (int) Double.parseDouble(element.getAttribute("height")),
                (int) Double.parseDouble(element.getAttribute("width")));
    }

    /** Rebind only for a tap, proving the live ordinal still matches the atomic snapshot. */
    private WebElement nativeRow(PlacedRow observed) {
        List<WebElement> rows = driver.findElements(getLocatorByString(selector.apply("custom.rows")));
        Assert.assertEquals("Native exercise count differs before opening its editor", observed.renderedCount, rows.size());
        WebElement row = rows.get(observed.ordinal);
        Rectangle bounds = row.getRect();
        Assert.assertTrue("Native exercise bounds differ before opening its editor",
                Math.abs(bounds.x - observed.bounds.x) <= FRAME_ROUNDING_TOLERANCE
                        && Math.abs(bounds.y - observed.bounds.y) <= FRAME_ROUNDING_TOLERANCE
                        && Math.abs(bounds.width - observed.bounds.width) <= FRAME_ROUNDING_TOLERANCE
                        && Math.abs(bounds.height - observed.bounds.height) <= FRAME_ROUNDING_TOLERANCE);
        Assert.assertTrue("Native exercise is obscured or disabled before opening its editor",
                row.isDisplayed() && isElementEnabled(row) && contains(viewport(), bounds));
        ExerciseRow current = new ExerciseRow(row.findElement(getLocatorByString(selector.apply("custom.row.title"))).getText(),
                row.findElement(getLocatorByString(selector.apply("custom.row.metadata"))).getText());
        Assert.assertEquals("Native exercise differs from the verified snapshot before opening its editor", observed.data, current);
        return row;
    }

    public void closeWorkout() {
        int contentTop = screenContentTop();
        for (int step = 0; step < MAX_SCROLLS; step++) {
            org.openqa.selenium.Dimension screen = driver.manage().window().getSize();
            for (WebElement close : driver.findElements(getLocatorByString(selector.apply("custom.close")))) {
                Rectangle r = close.getRect();
                if (close.isDisplayed() && isElementEnabled(close) && r.width > 0 && r.height > 0 && r.y >= contentTop && r.x >= 0
                        && r.x + r.width <= screen.width && r.y + r.height <= screen.height
                        && "true".equalsIgnoreCase(close.getAttribute("hittable"))) {
                    new iOSCoachFlowPageObject(driver).tapHittableControl(new String[]{selector.apply("custom.close")},
                            "Custom Kegel header close is not hittable", 10);
                    return;
                }
            }
            Rectangle bounds = viewport();
            drag(bounds, Math.max(24, bounds.height / 2), false);
        }
        throw new AssertionError("Custom Kegel close control did not return to the physical viewport");
    }

    private int screenContentTop() {
        // XCTest can call a partly covered control hittable while its center is in the status bar.
        // deviceScreenInfo reports the system bar in the same logical points as native element bounds.
        Object info = driver.executeScript("mobile: deviceScreenInfo");
        Assert.assertTrue("iOS screen info has no status bar geometry", info instanceof Map);
        Object size = ((Map<?, ?>) info).get("statusBarSize");
        Assert.assertTrue("iOS screen info has no status bar geometry", size instanceof Map);
        Object height = ((Map<?, ?>) size).get("height");
        Assert.assertTrue("iOS screen info has no status bar height", height instanceof Number);
        double top = ((Number) height).doubleValue();
        Assert.assertTrue("Invalid iOS status bar height", Double.isFinite(top)
                && top >= 0 && top < driver.manage().window().getSize().height);
        return (int) Math.ceil(top);
    }

    private void drag(Rectangle bounds, int distance, boolean down) {
        int from = down ? bounds.y + bounds.height - 16 : bounds.y + 16;
        drag(bounds, distance, down, from);
    }

    private void drag(Rectangle bounds, int distance, boolean down, int from) {
        Assert.assertTrue("Custom Kegel has no room for an overlapping gesture", bounds.height > distance + 32);
        int to = from + (down ? -distance : distance);
        Assert.assertTrue("Custom Kegel gesture must stay inside the unobstructed list",
                from > bounds.y && from < bounds.y + bounds.height && to > bounds.y && to < bounds.y + bounds.height);
        Map<String, Object> args = new HashMap<>();
        args.put("pressDuration", .15); args.put("holdDuration", .35); args.put("velocity", 180);
        args.put("fromX", bounds.x + bounds.width / 2); args.put("toX", bounds.x + bounds.width / 2);
        args.put("fromY", from); args.put("toY", to);
        driver.executeScript("mobile: dragFromToWithVelocity", args);
    }

    private WebElement visible(String key) { return waitForElementVisible(selector.apply(key), "UI state absent: " + key, 10); }
    private static boolean contains(Rectangle outer, Rectangle inner) {
        return inner.width > 0 && inner.height > 0 && inner.x >= outer.x && inner.y >= outer.y
                && inner.x + inner.width <= outer.x + outer.width && inner.y + inner.height <= outer.y + outer.height;
    }
}
