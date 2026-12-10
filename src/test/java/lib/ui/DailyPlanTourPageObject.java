package lib.ui;

import io.appium.java_client.HasSettings;
import io.qameta.allure.Step;
import lib.MobileCaseFixture;
import lib.Platform;
import lib.TourScreenText;
import org.junit.Assert;
import org.openqa.selenium.*;
import org.openqa.selenium.interactions.PointerInput;
import org.openqa.selenium.interactions.Sequence;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.support.ui.Quotes;
import java.time.Duration;
import java.util.*;

/** COA-9830/9784 navigation tour; deliberately separate from the legacy COA-9549 tour. */
public class DailyPlanTourPageObject extends MainPageObject {
    public enum Stage { FIRST, PROGRAMS, MODULE, DAYS, COMPLETION }
    private final boolean android;
    private final String ids;
    private final MobileCaseFixture fixture;
    private final Map<Stage, String[]> copy = new EnumMap<>(Stage.class);

    public DailyPlanTourPageObject(RemoteWebDriver driver, MobileCaseFixture fixture) {
        super(driver); this.fixture = fixture;
        android = Platform.getInstance().isAndroid();
        ids = Platform.getInstance().getAndroidAppPackage() + ":id/";
        if (android && driver instanceof HasSettings) ((HasSettings)driver).setSetting("enableMultiWindows", true);
        copy.put(Stage.FIRST, new String[]{"Tap your program", "You can switch between your programs anytime.", "1 of 3", "OPEN"});
        copy.put(Stage.PROGRAMS, new String[]{"Your programs live here", "Your main journey comes first. Add or change programs anytime.", "1 of 3", "GOT IT"});
        copy.put(Stage.MODULE, new String[]{"Your program is divided into modules", "Each module focuses on a key topic. Complete the current module to unlock the next one.", "2 of 3", "GOT IT"});
        copy.put(Stage.DAYS, new String[]{"One day at a time", "If you miss a day, you can always pick up where you left off.", "3 of 3", "FINISH"});
        copy.put(Stage.COMPLETION, new String[]{"You're all set", "Now that you know your way around, let's take the first step toward your goal.", "", "START TODAY'S LESSON"});
    }

    public String text(Stage stage, int part) {
        String override = fixture.optional("text." + stage.name().toLowerCase(Locale.ROOT) + "." + part);
        return override == null ? copy.get(stage)[part] : override;
    }

    private String nativeText(String text) {
        return "xpath://XCUIElementTypeStaticText[@visible='true' and contains(@label," + Quotes.escape(text) + ")]"
                + " | //XCUIElementTypeButton[@visible='true' and @label=" + Quotes.escape(text) + "]";
    }

    private TourScreenText screen() {
        try { return TourScreenText.read(((TakesScreenshot)driver).getScreenshotAs(OutputType.BYTES)); }
        catch (Exception failure) { throw new IllegalStateException("Cannot read Android tour screenshot", failure); }
    }

    public boolean shown(Stage stage) {
        return android ? screen().contains(text(stage, 0)) : isElementVisible(nativeText(text(stage, 0)));
    }

    /** Free iOS QA profiles show a startup offer; tour actions are stop markers, never dismissed. */
    public void closeIOSStartupOffersKeepingTour() {
        if (android) return;
        new lib.ui.ios.iOSOnboardingPageObject(driver).closePaywallsWithoutConsumingSlides(new String[]{
                text(Stage.FIRST, 3), text(Stage.PROGRAMS, 3), text(Stage.DAYS, 3), text(Stage.COMPLETION, 3),
                "Today", "ENTER YOUR EMAIL TO SYNC YOUR PROGRESS", "ENTER YOUR EMAIL TO SYNC YOUR PROGRESS AND SETTINGS"});
    }

    public void waitFor(Stage stage) {
        createWait(20).withMessage("Expected tour stage " + stage + "; inspect the captured screen and first-visit preconditions")
                .until(ignored -> shown(stage));
    }

    @Step("Check tour text, counter and action")
    public void assertStage(Stage stage) {
        waitFor(stage);
        TourScreenText image = android ? screen() : null;
        for (int i = 0; i < 4; i++) {
            if (text(stage, i).isEmpty()) continue;
            Assert.assertTrue("Wrong text/counter/action on " + stage + (android && stage == Stage.COMPLETION ? " (Android COA-9948)" : ""),
                    android ? image.contains(text(stage, i)) : isElementVisible(nativeText(text(stage, i))));
        }
        for (Stage other : Stage.values()) if (other != stage)
            Assert.assertFalse("Two tour stages are visible: " + stage + "/" + other,
                    android ? image.contains(text(other, 0)) : isElementVisible(nativeText(text(other, 0))));
        if (stage == Stage.PROGRAMS) {
            String sheetTitle = fixture.optional("programs.sheet.title");
            waitForElementVisible(android ? "id:" + ids + "tvDailyPickerTitle" : nativeText(sheetTitle == null ? "My programs" : sheetTitle), "My programs did not open", 10);
        }
    }

    public void tapText(String text) {
        if (!android) {
            waitForElementAndClick(nativeText(text), "Tour tap target is absent", 10);
        } else {
            Map<String, Object> line = screen().uniqueLine(text);
            Dimension size = driver.manage().window().getSize();
            tap((int)Math.round(((Number)line.get("x")).doubleValue() * size.width),
                    (int)Math.round(((Number)line.get("y")).doubleValue() * size.height));
        }
    }

    @Step("Advance the current tour hint")
    public void advance(Stage stage, boolean body) { tapText(text(stage, body ? 0 : 3)); }

    /** Coordinates come from the actual native element, including the dimmed iOS header. */
    public void tapUnderlying(String locator) {
        List<WebElement> elements = driver.findElements(getLocatorByString(locator));
        Assert.assertFalse("Observed tour hit area is absent: " + locator, elements.isEmpty());
        Rectangle rect = elements.get(0).getRect();
        tap(rect.x + rect.width / 2, rect.y + rect.height / 2);
    }

    private void tap(int x, int y) {
        Dimension viewport = driver.manage().window().getSize();
        Assert.assertTrue("Tour hit area is outside the viewport", x > 0 && y > 0 && x < viewport.width && y < viewport.height);
        PointerInput finger = new PointerInput(PointerInput.Kind.TOUCH, "tour");
        Sequence action = new Sequence(finger, 0);
        action.addAction(finger.createPointerMove(Duration.ZERO, PointerInput.Origin.viewport(), x, y));
        action.addAction(finger.createPointerDown(PointerInput.MouseButton.LEFT.asArg()));
        action.addAction(finger.createPointerUp(PointerInput.MouseButton.LEFT.asArg()));
        driver.perform(Collections.singletonList(action));
    }

    public String programTarget() {
        return android ? "xpath://*[@resource-id='" + ids + "tvGroupName' and starts-with(@text," + Quotes.escape(fixture.required("program")) + ")]"
                : "xpath://XCUIElementTypeStaticText[@name=" + Quotes.escape(fixture.required("program")) + "]";
    }

    public void openPrograms(String entry) {
        waitFor(Stage.FIRST);
        if ("body".equals(entry)) advance(Stage.FIRST, true);
        else if ("button".equals(entry)) advance(Stage.FIRST, false);
        else if ("name".equals(entry)) tapUnderlying(programTarget());
        else if ("arrow".equals(entry)) {
            // iOS arrow has no identifier; the observed sibling image is the selector chevron.
            if (android) {
                Rectangle rect = driver.findElement(getLocatorByString(programTarget())).getRect();
                // This Android build embeds the chevron as the last glyph of tvGroupName.
                tap(rect.x + rect.width - Math.max(1, rect.height / 4), rect.y + rect.height / 2);
            }
            else tapUnderlying(programTarget() + "/following-sibling::XCUIElementTypeImage");
        } else throw new IllegalArgumentException("Unsupported first-step entry");
        waitFor(Stage.PROGRAMS); // COA-9944 remains a failure on affected iOS builds.
    }

    public void to(Stage destination, boolean body) {
        openPrograms("button");
        if (destination == Stage.PROGRAMS) return;
        advance(Stage.PROGRAMS, body);
        if (moduleStep()) {
            waitFor(Stage.MODULE);
            if (destination == Stage.MODULE) return;
            advance(Stage.MODULE, body);
        } else Assert.assertNotEquals("This fixture has no module tour step", Stage.MODULE, destination);
        waitFor(Stage.DAYS);
        if (destination == Stage.DAYS) return;
        advance(Stage.DAYS, body); waitFor(Stage.COMPLETION);
    }

    public boolean moduleStep() {
        String value = fixture.required("module.step");
        Assert.assertTrue("Review whether this platform/variant/program includes the module step", "true".equals(value) || "false".equals(value));
        return Boolean.parseBoolean(value);
    }

    public void tapBackground(Stage stage) {
        if (!android && stage == Stage.FIRST) {
            // The iOS first hint leaves native controls hittable. Tap the observed empty
            // outer margin rather than activating Explore underneath the dimmed layer.
            Dimension size = driver.manage().window().getSize();
            tap(size.width - Math.max(1, (int)Math.round(size.width * .01)), size.height / 2);
            return;
        }
        // Pick a point above the sheet/away from every tooltip, relative to its actual target.
        if (stage == Stage.PROGRAMS) {
            Dimension size = driver.manage().window().getSize(); tap(size.width / 2, size.height / 10);
        } else tapUnderlying(android ? "id:" + ids + "nav_graph_explore" : "id:Explore");
    }

    public String moduleTarget() {
        return android ? "id:" + ids + "vModulesRow" : "xpath://XCUIElementTypeStaticText[@name=" + Quotes.escape(fixture.required("module")) + "]";
    }

    public String[] dayTargets() {
        return android ? new String[]{"id:" + ids + "ivBack", "id:" + ids + "ivNext"}
                : new String[]{"id:leftSwitcherArrow", "id:rightSwitcherArrow"};
    }

    public String otherProgramTarget() {
        return android ? "xpath://*[@resource-id='" + ids + "tvTitle' and @text=" + Quotes.escape(fixture.required("switch.program")) + "]"
                : "xpath://XCUIElementTypeStaticText[@name=" + Quotes.escape(fixture.required("switch.program")) + "]";
    }

    public void assertNoTour() {
        TourScreenText image = android ? screen() : null;
        for (Stage stage : Stage.values()) Assert.assertFalse("Ineligible/OFF profile saw " + stage,
                android ? image.contains(text(stage, 0)) : isElementVisible(nativeText(text(stage, 0))));
    }

    public List<String> dailyState() {
        String program = android ? "xpath://*[@resource-id='" + ids + "tvGroupName' and starts-with(@text," + Quotes.escape(fixture.required("program")) + ")]" : programTarget();
        String day = android ? "id:" + ids + "tvDaysNumber" : "id:" + fixture.required("day");
        String moduleName = fixture.optional("module");
        Assert.assertTrue("A module tour step requires the observed module header", !moduleStep() || moduleName != null);
        List<String> selectors = new ArrayList<>(Arrays.asList(program, day));
        if (moduleName != null) selectors.add(android ? "id:" + ids + "tvModuleName" : "id:" + moduleName);
        List<String> result = new ArrayList<>();
        for (String selector : selectors) {
            List<String> values = getElementAccessibleNames(selector);
            Assert.assertFalse("Prepared Daily Plan value is absent", values.isEmpty()); result.add(values.get(0));
        }
        return result;
    }

    /** The foreground sheet replaces Android's Daily tree; compare its visible rows while open. */
    public List<String> blockedState(Stage stage) {
        if (stage != Stage.PROGRAMS) return dailyState();
        String selector = android ? "xpath://*[@resource-id='" + ids + "tvTitle' or @resource-id='" + ids
                + "tvSubtitle' or @resource-id='" + ids + "progressRing' or @resource-id='" + ids
                + "tvMainTitle' or @resource-id='" + ids + "tvSecondaryTitle']"
                : "xpath://XCUIElementTypeStaticText[@visible='true' and (@name=" + Quotes.escape(fixture.required("program"))
                + " or @name=" + Quotes.escape(fixture.required("switch.program"))
                + " or starts-with(@name,'DAY ') or @name='✓' or @name='MAIN JOURNEY' or @name='ADDITIONAL')]";
        List<String> values = getElementAccessibleNames(selector);
        Assert.assertTrue("The prepared main and secondary rows must remain in My programs",
                values.contains(fixture.required("program")) && values.contains(fixture.required("switch.program")));
        return values;
    }

    /** Build 363's header differs from the older shared Android Daily Plan locator. */
    public void switchAndroidProgram(String title, boolean confirmation) {
        Assert.assertTrue("This adapter belongs to the reviewed Android tour build", android);
        String header = "xpath://*[@resource-id='" + ids + "tvGroupName' and (starts-with(@text,"
                + Quotes.escape(fixture.required("program")) + ") or starts-with(@text,"
                + Quotes.escape(fixture.required("switch.program")) + "))]";
        waitForElementAndClick(header, "Cannot open the current Android program selector", 10);
        waitForElementVisible("id:" + ids + "containerMain", "My programs did not open", 15);
        new lib.ui.android.AndroidMyProgramsPageObject(driver).chooseSavedProgram(title);
        if (confirmation) {
            ProgramSwitchFeaturePageObject switcher = new ProgramSwitchFeaturePageObject(driver);
            switcher.waitForConfirmation(); switcher.confirmSwitch();
        }
        waitForElementNotVisible("id:" + ids + "containerMain", "Program selector did not close", 15);
        waitForElementVisible("xpath://*[@resource-id='" + ids + "tvGroupName' and starts-with(@text,"
                + Quotes.escape(title) + ")]", "Ordinary switching opened the wrong program", 20);
    }

    /** The reviewed iOS tour builds expose a title outside the older Daily header hierarchy. */
    public void switchIOSProgram(String title, boolean confirmation) {
        Assert.assertFalse("This adapter belongs to the reviewed iOS tour builds", android);
        String header = "xpath://XCUIElementTypeStaticText[@visible='true' and (@name="
                + Quotes.escape(fixture.required("program")) + " or @name="
                + Quotes.escape(fixture.required("switch.program")) + ")]";
        waitForElementAndClick(header, "Cannot open the current iOS program selector", 10);
        waitForElementVisible("id:My programs", "My programs did not open", 15);
        new lib.ui.ios.IOSMyProgramsPageObject(driver).chooseSavedProgram(title, confirmation);
        ProgramSwitchFeaturePageObject tutorial = new ProgramSwitchFeaturePageObject(driver);
        createWait(20).withMessage("Ordinary switching opened the wrong iOS program").until(ignored -> {
            tutorial.dismissProgramTooltipsIfPresent();
            return isElementVisible("xpath://XCUIElementTypeStaticText[@visible='true' and @name=" + Quotes.escape(title) + "]");
        });
    }

    public void closeCompletion() {
        waitFor(Stage.COMPLETION);
        // iOS close has no stable identifier in these builds: require its reviewed native selector.
        waitForElementAndClick(android ? "id:" + ids + "btnClose" : fixture.selector("completion.close"), "Final popup has no close control", 10);
        createWait(10).until(ignored -> !shown(Stage.COMPLETION));
        waitForElementVisible(programTarget(), "Daily Plan did not return after closing completion", 15);
    }
}
