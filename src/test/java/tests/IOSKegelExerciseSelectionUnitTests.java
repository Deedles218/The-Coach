package tests;

import lib.ui.ios.iOSDailyPlanPageObject;
import org.junit.Assert;
import org.junit.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.Rectangle;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.remote.RemoteWebElement;
import org.openqa.selenium.remote.Response;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Observed SQUEEZE cell x362..477 was clipped despite visible=true on a 414pt screen. */
public class IOSKegelExerciseSelectionUnitTests {
    private static class Carousel extends RemoteWebDriver {
        int x = 362;
        int width = 115;
        int drags;
        int taps;
        boolean stuck;
        boolean playing;
        boolean followsPlayback;
        boolean resumesOnExerciseTap;
        int pauses;
        int resumes;
        final java.util.List<String> actions = new java.util.ArrayList<>();

        @Override protected Response execute(String name, Map<String, ?> arguments) {
            Assert.assertEquals("getCurrentWindowSize", name);
            Response response = new Response();
            java.util.Map<String, Integer> size = new java.util.HashMap<>();
            size.put("width", 414); size.put("height", 896);
            response.setValue(size);
            return response;
        }

        @Override public List<WebElement> findElements(By by) {
            String locator = by.toString();
            if (locator.equals("By.id: kegel_player_pause") || locator.equals("By.id: kegel_player_play"))
                return Collections.emptyList();
            if (locator.equals("By.id: PlayerPauseIcon") || locator.equals("By.id: PlayerPlayIcon")) {
                final boolean pause = locator.equals("By.id: PlayerPauseIcon");
                if (pause != playing) return Collections.emptyList();
                return Collections.singletonList(new RemoteWebElement() {
                    @Override public boolean isDisplayed() { return true; }
                    @Override public boolean isEnabled() { return true; }
                    @Override public String getAttribute(String attribute) {
                        if ("enabled".equals(attribute)) return "true";
                        throw new AssertionError("Unexpected playback attribute: " + attribute);
                    }
                    @Override public void click() {
                        if (pause) { playing = false; pauses++; actions.add("pause"); }
                        else { playing = true; resumes++; actions.add("resume"); }
                    }
                });
            }
            final boolean collection = locator.contains("CollectionView[XCUIElementTypeCell]");
            boolean cell = locator.contains("XCUIElementTypeCell[XCUIElementTypeStaticText");
            if (!collection && !cell && !locator.equals("By.id: SQUEEZE"))
                throw new AssertionError("Unexpected lookup: " + by);
            return Collections.singletonList(new RemoteWebElement() {
                @Override public boolean isDisplayed() { return true; }
                @Override public boolean isEnabled() { return true; }
                @Override public String getAttribute(String attribute) {
                    if ("hittable".equals(attribute) || "enabled".equals(attribute)) return "true";
                    return "SQUEEZE";
                }
                @Override public Rectangle getRect() {
                    return collection ? new Rectangle(0, 788, 48, 414) : new Rectangle(x, 791, 42, width);
                }
            });
        }

        @Override public WebElement findElement(By by) {
            List<WebElement> elements = findElements(by);
            if (elements.isEmpty()) throw new org.openqa.selenium.NoSuchElementException(by.toString());
            return elements.get(0);
        }

        @Override public Object executeScript(String script, Object... args) {
            Map<?, ?> values = (Map<?, ?>) args[0];
            if ("mobile: dragFromToWithVelocity".equals(script)) {
                drags++;
                actions.add("drag");
                Assert.assertEquals(values.get("fromY"), values.get("toY"));
                Assert.assertTrue(((Number) values.get("fromY")).intValue() >= 788);
                // The live player keeps its currently running WAVES cell centered.
                // A manual drag can reveal the requested exercise once playback is paused.
                if (!stuck && !(playing && followsPlayback))
                    x += ((Number) values.get("toX")).intValue() - ((Number) values.get("fromX")).intValue();
            } else if ("mobile: tap".equals(script)) {
                Assert.assertTrue("A clipped exercise must never be tapped", x >= 0 && x + width <= 414);
                Assert.assertEquals(x + width / 2, ((Number) values.get("x")).intValue());
                taps++;
                actions.add("exercise");
                if (resumesOnExerciseTap) playing = true;
            } else throw new AssertionError("Unexpected gesture: " + script);
            return null;
        }
    }

    @Test public void playingCarouselIsPausedUntilTheClippedExerciseIsSelected() {
        Carousel driver = new Carousel(); driver.playing = true; driver.followsPlayback = true;
        new iOSDailyPlanPageObject(driver).selectKegelPlayerExercise("id:SQUEEZE");
        Assert.assertEquals(java.util.Arrays.asList("pause", "drag", "exercise", "resume"), driver.actions);
        Assert.assertTrue(driver.playing);
        Assert.assertEquals(1, driver.taps);
    }

    @Test public void anAlreadyPausedPlayerReceivesNoAdditionalPlaybackActions() {
        Carousel driver = new Carousel(); driver.followsPlayback = true;
        new iOSDailyPlanPageObject(driver).selectKegelPlayerExercise("id:SQUEEZE");
        Assert.assertEquals(java.util.Arrays.asList("drag", "exercise"), driver.actions);
        Assert.assertFalse(driver.playing);
        Assert.assertEquals(0, driver.pauses);
        Assert.assertEquals(0, driver.resumes);
    }

    @Test public void selectionThatResumesPlaybackDoesNotReceiveAnotherPlayTap() {
        Carousel driver = new Carousel(); driver.playing = true; driver.followsPlayback = true;
        driver.resumesOnExerciseTap = true;
        new iOSDailyPlanPageObject(driver).selectKegelPlayerExercise("id:SQUEEZE");
        Assert.assertEquals(java.util.Arrays.asList("pause", "drag", "exercise"), driver.actions);
        Assert.assertTrue(driver.playing);
        Assert.assertEquals(0, driver.resumes);
    }

    @Test public void aFailedRevealLeavesThePlayerPausedForRecovery() {
        Carousel driver = new Carousel(); driver.playing = true; driver.followsPlayback = true; driver.stuck = true;
        try {
            new iOSDailyPlanPageObject(driver).selectKegelPlayerExercise("id:SQUEEZE");
            Assert.fail("A nonmoving carousel must fail before tapping its preview");
        } catch (AssertionError expected) {
            Assert.assertTrue(expected.getMessage().contains("fully into"));
        }
        Assert.assertFalse("A failed selection must not leave the workout running", driver.playing);
        Assert.assertEquals(1, driver.pauses);
        Assert.assertEquals(0, driver.resumes);
        Assert.assertEquals(0, driver.taps);
    }

    @Test public void rightClippedExerciseIsRevealedBeforeTheSingleTap() {
        Carousel driver = new Carousel();
        new iOSDailyPlanPageObject(driver).selectKegelPlayerExercise("id:SQUEEZE");
        Assert.assertEquals(1, driver.drags);
        Assert.assertEquals(1, driver.taps);
    }

    @Test public void leftClippedExerciseIsRevealedInTheOppositeDirection() {
        Carousel driver = new Carousel(); driver.x = -60;
        new iOSDailyPlanPageObject(driver).selectKegelPlayerExercise("id:SQUEEZE");
        Assert.assertEquals(1, driver.drags);
        Assert.assertEquals(1, driver.taps);
    }

    @Test public void fullyVisibleExerciseNeedsNoCarouselGesture() {
        Carousel driver = new Carousel(); driver.x = 150;
        new iOSDailyPlanPageObject(driver).selectKegelPlayerExercise("id:SQUEEZE");
        Assert.assertEquals(0, driver.drags);
        Assert.assertEquals(1, driver.taps);
    }

    @Test public void anOversizedCellFailsBeforeAnyTap() {
        Carousel driver = new Carousel(); driver.width = 500;
        try {
            new iOSDailyPlanPageObject(driver).selectKegelPlayerExercise("id:SQUEEZE");
            Assert.fail("An exercise that cannot fit must fail");
        } catch (AssertionError expected) {
            Assert.assertTrue(expected.getMessage().contains("cannot fit"));
        }
        Assert.assertEquals(0, driver.taps);
    }

    @Test public void nonmovingCarouselCannotPassOnTheVisibleAttribute() {
        Carousel driver = new Carousel(); driver.stuck = true;
        try {
            new iOSDailyPlanPageObject(driver).selectKegelPlayerExercise("id:SQUEEZE");
            Assert.fail("A clipped target must fail if the carousel cannot reveal it");
        } catch (AssertionError expected) {
            Assert.assertTrue(expected.getMessage().contains("fully into"));
        }
        Assert.assertEquals(0, driver.taps);
    }
}
