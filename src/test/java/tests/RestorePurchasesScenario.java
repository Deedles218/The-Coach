package tests;

import lib.MobileCaseFixture;
import lib.ui.BookmarksPageObject;
import lib.ui.DailyPlanPageObject;
import lib.ui.OnboardingPageObject;
import lib.ui.SubscriptionPageObject;
import lib.ui.factories.BookmarksPageObjectFactory;
import lib.ui.factories.DailyPlanPageObjectFactory;
import lib.ui.factories.OnboardingPageObjectFactory;
import org.junit.Assert;
import org.openqa.selenium.remote.RemoteWebDriver;

import java.io.IOException;
import java.util.function.Supplier;

/** The store account's purchase history is prepared independently for each run. */
final class RestorePurchasesScenario {
    enum History { ACTIVE, EXPIRED }

    private RestorePurchasesScenario() { }

    static void verify(RemoteWebDriver driver, Supplier<SubscriptionPageObject> openPaywall, History history)
            throws IOException {
        MobileCaseFixture fixture = MobileCaseFixture.load("COA-872");
        Assert.assertEquals("Prepare the matching store history before running this Restore case",
                history.name(), fixture.required("storeHistory"));
        String lesson = fixture.required("lessonTitle");
        String body = fixture.required("lessonBody");
        Assert.assertNotEquals("Use text from inside the paid lesson, distinct from its card title", lesson, body);
        String expiryMessage = history == History.EXPIRED ? fixture.required("expiredMessage") : null;

        SubscriptionPageObject subscription = openPaywall.get();
        if (history == History.ACTIVE) {
            subscription.restoreActiveSubscription();
        } else {
            subscription.restoreExpiredSubscription(expiryMessage);
        }

        OnboardingPageObject onboarding = OnboardingPageObjectFactory.get(driver);
        onboarding.closePaywallsAndPopups();
        onboarding.waitForToday();
        DailyPlanPageObject today = DailyPlanPageObjectFactory.get(driver);
        today.openTodayTab();
        Assert.assertEquals("Wrong program for the paid lesson", fixture.required("program"), today.getActiveProgramName());
        Assert.assertEquals("Wrong day for the paid lesson", fixture.required("day"), today.getCurrentDayLabel());

        BookmarksPageObject reader = BookmarksPageObjectFactory.get(driver);
        verifyLessonAccess(history, lesson, body, subscription, reader);
        if (history == History.ACTIVE) {
            reader.closeOpenedContent();
        } else {
            onboarding.closePaywallsAndPopups();
            reader.assertLessonSlideHidden(body);
        }
    }

    static void verifyLessonAccess(History history, String lesson, String body,
                                   SubscriptionPageObject subscription, BookmarksPageObject reader) {
        reader.assertNoPaywall();
        reader.tapDailyLessonCard(lesson);
        if (history == History.ACTIVE) {
            reader.assertOpenedContentTitle(lesson);
            reader.assertOpenedAtSlide(lesson, body);
            reader.assertNoPaywall();
        } else {
            subscription.assertRestoreButtonIsAvailable();
            subscription.assertPaywallIsDisplayed();
            reader.assertLessonSlideHidden(body);
        }
    }
}
