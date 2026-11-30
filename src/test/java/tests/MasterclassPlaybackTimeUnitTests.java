package tests;

import lib.ui.MasterclassPageObject;
import org.junit.Assert;
import org.junit.Test;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

public class MasterclassPlaybackTimeUnitTests {
    private int seconds(String value) throws Exception {
        Method parser = MasterclassPageObject.class.getDeclaredMethod("timeSeconds", String.class);
        parser.setAccessible(true);
        try {
            return (Integer) parser.invoke(new MasterclassPageObject(null), value);
        } catch (InvocationTargetException failure) {
            if (failure.getCause() instanceof AssertionError) throw (AssertionError) failure.getCause();
            throw failure;
        }
    }

    @Test public void nativeElapsedValueDoesNotIncludeTheRemainingTime() throws Exception {
        Assert.assertEquals(49, seconds("49 seconds elapsed, 6 minutes, 13 seconds remaining"));
    }

    @Test public void englishMinuteAndSecondUnitsRemainSupported() throws Exception {
        Assert.assertEquals(123, seconds("2 minutes, 3 seconds"));
    }

    @Test public void clockFormatRemainsSupported() throws Exception {
        Assert.assertEquals(422, seconds("07:02"));
    }

    @Test public void russianNativeDurationIsParsed() throws Exception {
        Assert.assertEquals(422, seconds("7 мин 2 с"));
    }

    @Test public void russianNativeElapsedSecondsAreParsed() throws Exception {
        Assert.assertEquals(49, seconds("49 с"));
    }

    @Test public void indefiniteNativeDurationIsRejected() throws Exception {
        try {
            seconds("неопределенное время");
            Assert.fail("An unavailable duration must not be accepted as a playback clock");
        } catch (AssertionError expected) {
            Assert.assertTrue(expected.getMessage().startsWith("Unrecognized playback time:"));
        }
    }
}
