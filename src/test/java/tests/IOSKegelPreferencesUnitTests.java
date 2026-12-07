package tests;

import lib.ui.ios.iOSDailyPlanPageObject;
import org.junit.Assert;
import org.junit.Test;
import org.openqa.selenium.WebElement;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class IOSKegelPreferencesUnitTests {
    private static class Player extends iOSDailyPlanPageObject {
        boolean sound;
        boolean vibration;
        boolean ambiguous;
        RuntimeException failure;
        RuntimeException soundRestoreFailure;
        final List<String> actions = new ArrayList<>();
        Player(boolean sound, boolean vibration) { super(null); this.sound = sound; this.vibration = vibration; }
        @Override public boolean isElementVisible(String locator) {
            if (TEST_ID_PLAYER_SOUND_ON.equals(locator) || KEGEL_PLAYER_UNMUTE_BUTTON.equals(locator)) return sound || ambiguous;
            if (TEST_ID_PLAYER_SOUND_OFF.equals(locator) || KEGEL_PLAYER_MUTE_BUTTON.equals(locator)) return !sound || ambiguous;
            if (TEST_ID_PLAYER_VIBRATION_ON.equals(locator) || KEGEL_PLAYER_VIBRATION_ON_BUTTON.equals(locator)) return vibration;
            if (TEST_ID_PLAYER_VIBRATION_OFF.equals(locator) || KEGEL_PLAYER_VIBRATION_OFF_BUTTON.equals(locator)) return !vibration;
            return false;
        }
        @Override public WebElement waitForFirstElementPresent(String[] locators, String message, long timeout) { return null; }
        @Override public void closeKegelPlayerInstructionsIfPresent() { actions.add("close-info"); }
        @Override public void pauseKegelExercise() { actions.add("pause"); }
        @Override public void openKegelPlayerInfo() { actions.add("info"); }
        @Override public void toggleKegelPlayerVibration() {
            actions.add("vibration"); vibration = !vibration;
            if (failure != null) throw failure;
        }
        @Override public void toggleKegelPlayerSound() { actions.add("sound"); sound = !sound; }
        @Override public void resumeKegelExercise() { actions.add("resume"); }
        @Override public void setKegelPlayerSoundEnabled(boolean enabled) {
            actions.add("restore-sound");
            if (soundRestoreFailure != null) throw soundRestoreFailure;
            sound = enabled;
        }
        @Override public void setKegelPlayerVibrationEnabled(boolean enabled) { actions.add("restore-vibration"); vibration = enabled; }
    }

    @Test public void allOriginalControlsRunAndEveryInitialPreferenceCombinationIsRestored() {
        for (boolean sound : new boolean[]{true, false}) for (boolean vibration : new boolean[]{true, false}) {
            Player player = new Player(sound, vibration);
            player.pressAllKegelPlayerControls();
            Assert.assertEquals(sound, player.sound);
            Assert.assertEquals(vibration, player.vibration);
            Assert.assertEquals(Arrays.asList("close-info", "pause", "info", "vibration", "sound", "resume",
                    "close-info", "restore-sound", "restore-vibration"), player.actions);
        }
    }

    @Test public void partialControlFailureRestoresPreferencesAndKeepsTheOriginalFailure() {
        Player player = new Player(false, true);
        player.failure = new IllegalStateException("Control failed after changing vibration");
        try { player.pressAllKegelPlayerControls(); Assert.fail("The control failure must remain visible"); }
        catch (RuntimeException failure) { Assert.assertSame(player.failure, failure); }
        Assert.assertFalse(player.sound);
        Assert.assertTrue(player.vibration);
    }

    @Test public void failedSoundRestorationStillAttemptsVibrationAndDoesNotMaskTheScenario() {
        Player player = new Player(false, true);
        player.failure = new IllegalStateException("Scenario failure");
        player.soundRestoreFailure = new IllegalStateException("Sound restoration failure");
        try { player.pressAllKegelPlayerControls(); Assert.fail("The control failure must remain visible"); }
        catch (RuntimeException failure) {
            Assert.assertSame(player.failure, failure);
            Assert.assertArrayEquals(new Throwable[]{player.soundRestoreFailure}, failure.getSuppressed());
        }
        Assert.assertTrue(player.vibration);
        Assert.assertTrue(player.actions.contains("restore-vibration"));
    }

    @Test public void successfulScenarioCannotHideAFailedRestoration() {
        Player player = new Player(true, false);
        player.soundRestoreFailure = new IllegalStateException("Sound restoration failure");
        try { player.pressAllKegelPlayerControls(); Assert.fail("Restoration failure must fail the run"); }
        catch (RuntimeException failure) { Assert.assertSame(player.soundRestoreFailure, failure); }
        Assert.assertFalse(player.vibration);
    }

    @Test public void ambiguousInitialSettingIsRejectedBeforeAnyControlChanges() {
        Player player = new Player(true, false);
        player.ambiguous = true;
        try { player.pressAllKegelPlayerControls(); Assert.fail("Unknown initial settings cannot be restored safely"); }
        catch (AssertionError expected) { Assert.assertTrue(expected.getMessage().contains("ambiguous")); }
        Assert.assertTrue(player.actions.isEmpty());
    }
}
