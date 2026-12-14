package tests;

import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** Only for synchronous fake drivers. Selenium still owns polling and timeout decisions. */
final class FixtureClock extends Clock {
    private Instant now = Instant.EPOCH;

    private FixtureClock() { }

    static WebDriverWait waitFor(WebDriver driver, long seconds) {
        FixtureClock clock = new FixtureClock();
        return new WebDriverWait(driver, Duration.ofSeconds(seconds), Duration.ofMillis(250),
                clock, interval -> clock.now = clock.now.plus(interval));
    }

    @Override public Instant instant() { return now; }
    @Override public ZoneId getZone() { return ZoneOffset.UTC; }
    @Override public Clock withZone(ZoneId zone) { return Clock.fixed(now, zone); }
}
