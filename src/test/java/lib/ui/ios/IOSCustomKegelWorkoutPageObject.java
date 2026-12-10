package lib.ui.ios;

import io.qameta.allure.Step;
import lib.ui.MainPageObject;
import lib.ui.ios.IOSCustomKegelListPageObject.ExerciseRow;
import lib.ui.ios.IOSCustomKegelListPageObject.Snapshot;
import org.junit.Assert;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.remote.RemoteWebDriver;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** iOS catalogue operations. Each mutation consumes and produces a complete verified snapshot. */
public final class IOSCustomKegelWorkoutPageObject extends MainPageObject {
    private final Function<String, String> selector;
    private final Consumer<String> scrollDown;
    private final IOSCustomKegelListPageObject list;

    public IOSCustomKegelWorkoutPageObject(RemoteWebDriver driver, Function<String, String> selector,
                                          Consumer<String> scrollDown) {
        super(driver);
        this.selector = selector; this.scrollDown = scrollDown;
        this.list = new IOSCustomKegelListPageObject(driver, selector);
    }

    @Step("iOS: verify the complete exercise list against its independent total duration")
    public Snapshot snapshot() {
        Snapshot result = list.capture();
        Matcher units = Pattern.compile("(\\d+)\\s*(min|sec)", Pattern.CASE_INSENSITIVE).matcher(result.totalDuration);
        int total = 0; boolean found = false;
        while (units.find()) {
            found = true;
            total += Integer.parseInt(units.group(1)) * ("min".equalsIgnoreCase(units.group(2)) ? 60 : 1);
        }
        Assert.assertTrue("Unknown workout duration format: " + result.totalDuration, found);
        int sum = 0;
        for (ExerciseRow row : result.rows) sum += Integer.parseInt(metadata(row).group(2));
        Assert.assertEquals("Rendered list is incomplete or total duration differs from its exercises", total, sum);
        return result;
    }

    private Matcher metadata(ExerciseRow row) {
        Matcher match = Pattern.compile("^(.+?)\\s+(\\d+)\\s+SEC$").matcher(row.metadata);
        Assert.assertTrue("Unknown exercise metadata: " + row.metadata, match.matches());
        Assert.assertTrue("Exercise duration must be positive", Integer.parseInt(match.group(2)) > 0);
        return match;
    }

    public void requestFirstRemoval(Snapshot before) {
        Assert.assertFalse("Custom Kegel fixture is empty", before.rows.isEmpty());
        list.openFirstRow(before.rows.get(0));
        visible("custom.editor");
        scrollDown.accept(selector.apply("custom.remove"));
        tap("custom.remove"); visible("custom.confirm");
    }

    @Step("iOS: remove every exercise and verify the complete list after each deletion")
    public void removeAll() { removeAll(snapshot()); }

    private Snapshot removeAll(Snapshot current) {
        while (!current.rows.isEmpty()) {
            List<ExerciseRow> expected = new ArrayList<>(current.rows.subList(1, current.rows.size()));
            requestFirstRemoval(current);
            tap("custom.delete"); gone("custom.confirm");
            current = awaitRows(expected);
        }
        Assert.assertTrue("Custom Kegel list did not become empty", current.rows.isEmpty());
        return current;
    }

    @Step("iOS: add an exercise with its original settings")
    public void add(ExerciseRow exercise) { add(exercise, snapshot()); }

    private Snapshot add(ExerciseRow exercise, Snapshot before) {
        tap("custom.add"); visible("custom.picker");
        String pick = template("custom.pick", exercise.title);
        scrollDown.accept(pick);
        waitForElementAndClick(pick, "Original exercise is absent from catalog", 10);
        waitForElementVisible(template("custom.picked", exercise.title), "Exercise was not selected", 10);
        tap("custom.picker.save"); gone("custom.picker");
        Snapshot added = awaitCount(before.rows.size() + 1);
        Assert.assertEquals("Adding changed existing exercise order/settings", before.rows,
                added.rows.subList(0, before.rows.size()));
        if (exercise.equals(added.rows.get(before.rows.size()))) return added;
        list.openLastRow(added);
        visible("custom.editor"); scrollDown.accept(selector.apply("custom.edit.intensity"));
        tap("custom.edit.intensity");
        StringBuilder value = new StringBuilder();
        for (String word : metadata(exercise).group(1).toLowerCase(Locale.ROOT).split(" ")) {
            if (value.length() > 0) value.append(' ');
            value.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        visible("custom.wheel").sendKeys(value.toString());
        Assert.assertEquals("Original intensity was not selected", value.toString(), visible("custom.wheel").getAttribute("value"));
        tap("custom.wheel.save"); tap("custom.save"); gone("custom.editor");
        List<ExerciseRow> expected = new ArrayList<>(before.rows); expected.add(exercise);
        return awaitRows(expected);
    }

    @Step("iOS: restore every exercise in the original order with its original settings and duration")
    public void restore(List<ExerciseRow> baseline) {
        Snapshot current = snapshot();
        // Preserve only an exact validated prefix. Any other state uses the complete rebuild.
        if (current.rows.size() > baseline.size()
                || !baseline.subList(0, current.rows.size()).equals(current.rows)) current = removeAll(current);
        while (current.rows.size() < baseline.size()) current = add(baseline.get(current.rows.size()), current);
        // Independent final read also proves that the retained prefix did not change during restoration.
        Assert.assertEquals("Original exercise order/settings were not restored", baseline, snapshot().rows);
    }

    private Snapshot awaitRows(List<ExerciseRow> expected) {
        Snapshot observed = awaitCount(expected.size());
        Assert.assertEquals("Mutation changed exercise names, order or settings", expected, observed.rows);
        return observed;
    }

    private Snapshot awaitCount(int expected) {
        return createWait(20).withMessage("Custom Kegel count/duration did not settle after mutation").until(d -> {
            try {
                Snapshot current = snapshot();
                return current.rows.size() == expected ? current : null;
            } catch (AssertionError | StaleElementReferenceException updating) { return null; }
        });
    }

    private org.openqa.selenium.WebElement visible(String key) {
        return waitForElementVisible(selector.apply(key), "UI state absent: " + key, 10);
    }
    private void tap(String key) { waitForElementAndClick(selector.apply(key), "Control unavailable: " + key, 10); }
    private void gone(String key) { waitForElementNotVisible(selector.apply(key), "UI state did not close: " + key, 10); }
    private String template(String key, String value) {
        return selector.apply(key).replace("{value}", org.openqa.selenium.support.ui.Quotes.escape(value));
    }
}
