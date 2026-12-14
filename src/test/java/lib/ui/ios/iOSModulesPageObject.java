package lib.ui.ios;

import lib.ModuleStage;
import lib.Platform;
import lib.RestoringTestAction;
import lib.ui.ModulesPageObject;
import lib.HeaderAppearanceEvidence;
import io.qameta.allure.Allure;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.Rectangle;
import org.openqa.selenium.remote.RemoteWebDriver;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import javax.imageio.ImageIO;

/** Locators observed in DailyDaySwitcherView; English, portrait, default text size. */
public final class iOSModulesPageObject extends ModulesPageObject {
    private final iOSDailyPlanPageObject today;
    private static final String HEADER = "//XCUIElementTypeOther[@name='DailyDaySwitcherView']";

    public iOSModulesPageObject(RemoteWebDriver driver) {
        this(driver, usesModuleDays());
    }

    private iOSModulesPageObject(RemoteWebDriver driver, boolean days) {
        super(driver, "id:DailyDaySwitcherView",
                "xpath:" + HEADER + "/XCUIElementTypeStaticText[starts-with(@name,'Module ')]",
                "xpath:" + HEADER + "/XCUIElementTypeStaticText[starts-with(@name,'Stage ')]",
                "xpath:" + HEADER + "/XCUIElementTypeStaticText[starts-with(@name,'Day ')]",
                days);
        today = new iOSDailyPlanPageObject(driver);
    }

    static boolean usesModuleDays() {
        return "com.vamapps.The-Coach".equals(Platform.getInstance().getIOSBundleId());
    }

    /** Only an older build can supply the Stage baseline for the move to Day. */
    public static ModuleStage legacyStageBeforeUpdate(RemoteWebDriver driver, String previousLabel) {
        if (!usesModuleDays() || !previousLabel.startsWith("Stage ")) return null;
        return new iOSModulesPageObject(driver, false).position();
    }

    public boolean hasModuleHeader() {
        return isElementVisible(MODULE);
    }

    /** Unfinished activities restrict the next module, not movement inside this one. */
    public void assertNavigationWithinModule() throws Exception {
        ModuleStage original = position();
        RestoringTestAction.run(() -> {
            for (int day = original.stage + 1; day <= original.total; day++) {
                next();
                waitForPosition(original.at(day));
            }
            next();
            assertBlocked(original.at(original.total));
        }, () -> restore(original));
    }

    @Override public void openTodayTab() {
        new iOSCoachFlowPageObject(driver).closePartnerPromoIfPresent();
        today.openTodayTab();
    }

    @Override public void assertHeaderBounds() {
        super.assertHeaderBounds();
        Rectangle card = waitForElementVisible(
                "xpath://XCUIElementTypeButton[@name='nav bar bookmarks' and @visible='true']/parent::XCUIElementTypeOther",
                "Today navigation header is absent", 10).getRect();
        byte[] screenshot = driver.getScreenshotAs(OutputType.BYTES);
        try (InputStream source = getClass().getResourceAsStream("/modules/coa8772-header.png")) {
            if (source == null) throw new IllegalStateException("COA-8772 independent header reference is missing");
            BufferedImage reference = ImageIO.read(source);
            BufferedImage actual = ImageIO.read(new ByteArrayInputStream(screenshot));
            double scale = actual.getWidth() / (double) driver.manage().window().getSize().width;
            java.awt.Rectangle pixels = new java.awt.Rectangle((int) Math.round(card.x * scale),
                    (int) Math.round(card.y * scale), (int) Math.round(card.width * scale),
                    (int) Math.round(card.height * scale));
            HeaderAppearanceEvidence.Metrics expected = HeaderAppearanceEvidence.measure(reference,
                    new java.awt.Rectangle(4, 0, 666, 134));
            HeaderAppearanceEvidence.Metrics observed = HeaderAppearanceEvidence.measure(actual, pixels);
            Allure.addAttachment("COA-8772 header appearance metrics",
                    "Independent Jira attachment image-20251105-133140.png; bottom corners and shadow bands.\n"
                            + "reference: " + expected + "\nactual: " + observed);
            Allure.addAttachment("Today header appearance screenshot", "image/png",
                    new ByteArrayInputStream(screenshot), "png");
            HeaderAppearanceEvidence.assertMatches(expected, observed);
        } catch (java.io.IOException failure) {
            throw new IllegalStateException("Cannot inspect header appearance evidence", failure);
        }
    }
}
