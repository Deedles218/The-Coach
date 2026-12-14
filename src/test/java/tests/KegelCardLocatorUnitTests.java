package tests;

import lib.ui.ios.iOSKegelCustomizationPageObject;
import lib.ui.ios.iOSDailyPlanPageObject;
import org.junit.Assert;
import org.junit.Test;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import org.w3c.dom.NodeList;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

/** Observed collection layout: the same headline can exist in Practice and Catch-Up. */
public class KegelCardLocatorUnitTests {
    private static class DailyLocators extends iOSDailyPlanPageObject {
        DailyLocators() { super(null); }
        String kegel() { return KEGEL_DAILY_PLAN_TITLE; }
    }

    private static String header(String label) {
        return "<XCUIElementTypeCell><XCUIElementTypeStaticText name='TitleBlock.Title' label='" + label + "'/></XCUIElementTypeCell>";
    }
    private static String card() {
        return "<XCUIElementTypeCell><XCUIElementTypeOther name='DailyPlanItem'><XCUIElementTypeStaticText name='Resistance Kegel Training'/></XCUIElementTypeOther></XCUIElementTypeCell>";
    }
    private static int count(String cells) throws Exception {
        return count(cells, iOSKegelCustomizationPageObject.catchUpCardLocator("Resistance Kegel Training"));
    }
    private static int count(String cells, String locator) throws Exception {
        String xml = "<XCUIElementTypeCollectionView>" + cells + "</XCUIElementTypeCollectionView>";
        Object document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(
                new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
        String query = locator.substring("xpath:".length());
        return ((NodeList) XPathFactory.newInstance().newXPath().evaluate(query, document, XPathConstants.NODESET)).getLength();
    }
    @Test public void scheduledTwinIsExcluded() throws Exception {
        Assert.assertEquals(1, count(header("DAILY PRACTICE") + card() + header("TO CATCH-UP") + card()));
    }
    @Test public void scheduledCardCannotSatisfyMissingCatchUp() throws Exception {
        Assert.assertEquals(0, count(header("DAILY PRACTICE") + card() + header("TO CATCH-UP")));
    }
    @Test public void laterSectionDoesNotBelongToCatchUp() throws Exception {
        Assert.assertEquals(0, count(header("TO CATCH-UP") + header("OTHER") + card()));
    }
    @Test public void duplicateCatchUpRemainsDetectable() throws Exception {
        Assert.assertEquals(2, count(header("TO CATCH-UP") + card() + card()));
    }
    @Test public void practiceLocatorExcludesLessonTwin() throws Exception {
        Assert.assertEquals(1, count(header("DAILY LESSONS") + card() + header("DAILY PRACTICE") + card(),
                iOSDailyPlanPageObject.dailyPlanCardLocator("DAILY PRACTICE", "Resistance Kegel Training")));
    }
    @Test public void catchUpCannotSatisfyPracticeFixture() throws Exception {
        Assert.assertEquals(0, count(header("DAILY PRACTICE") + header("TO CATCH-UP") + card(),
                iOSDailyPlanPageObject.dailyPlanCardLocator("DAILY PRACTICE", "Resistance Kegel Training")));
    }
    @Test public void completedPracticeCannotSatisfyUnfinishedFixture() throws Exception {
        String completed = card().replace("</XCUIElementTypeOther>",
                "<XCUIElementTypeImage name='dailyCompletedCheckmarkWoman' visible='true'/></XCUIElementTypeOther>");
        Assert.assertEquals(1, count(header("DAILY PRACTICE") + completed + card(),
                iOSDailyPlanPageObject.unfinishedDailyPracticeCardLocator("Resistance Kegel Training")));
    }

    @Test public void regularKegelIsRecognizedOnlyInDailyPractice() throws Exception {
        String regular = card().replace("Resistance Kegel Training", "Regular Kegel")
                .replace("name='Regular Kegel'", "name='Regular Kegel' visible='true'");
        Assert.assertEquals(1, count(header("DAILY LESSONS") + regular + header("DAILY PRACTICE")
                + regular + header("TO CATCH-UP") + regular, new DailyLocators().kegel()));
    }

    private String customCard(String title, boolean visible) {
        return "<XCUIElementTypeCell><XCUIElementTypeOther name='DailyPlanItem'>"
                + "<XCUIElementTypeStaticText name='" + title + "' visible='" + visible + "'/>"
                + "<XCUIElementTypeStaticText name='Daily exercise' visible='true'/>"
                + "</XCUIElementTypeOther></XCUIElementTypeCell>";
    }

    @Test public void dailyExerciseBelongsToTheVisiblePracticeCard() throws Exception {
        String regular = customCard("Morning Kegel Workout", true);
        String locator = iOSDailyPlanPageObject.kegelDailyExerciseTypeLocator();
        Assert.assertEquals(1, count(header("DAILY PRACTICE") + regular, locator));
        Assert.assertEquals(0, count(header("TO CATCH-UP") + regular, locator));
        Assert.assertEquals(0, count(header("DAILY PRACTICE") + regular.replace("Daily exercise", "Lesson")
                + customCard("Unrelated", true), locator));
    }

    @Test public void customMorningAndEveningAreRecognizedInDailyPractice() throws Exception {
        Assert.assertEquals(2, count(header("DAILY PRACTICE")
                + customCard("Custom Kegel (Morning)", true) + customCard("Custom Kegel (Evening)", true),
                iOSDailyPlanPageObject.customKegelDailyPlanTitleLocator()));
    }

    @Test public void customLessonAndCatchUpTwinsCannotBecomeDailyWorkouts() throws Exception {
        String card = customCard("Custom Kegel (Morning)", true);
        Assert.assertEquals(1, count(header("DAILY LESSONS") + card + header("DAILY PRACTICE") + card
                + header("TO CATCH-UP") + card, iOSDailyPlanPageObject.customKegelDailyPlanTitleLocator()));
    }

    @Test public void hiddenCustomCardsAndUnrelatedKegelNamesAreExcluded() throws Exception {
        Assert.assertEquals(0, count(header("DAILY PRACTICE") + customCard("Custom Kegel (Morning)", false)
                + customCard("Custom Kegel (Morning) Guide", true) + card(),
                iOSDailyPlanPageObject.customKegelDailyPlanTitleLocator()));
    }

    @Test public void hiddenRegularCardsAndUnrelatedTitlesCannotBecomeKegelWorkouts() throws Exception {
        String hidden = card().replace("Resistance Kegel Training", "Regular Kegel")
                .replace("name='Regular Kegel'", "name='Regular Kegel' visible='false'");
        String unrelated = hidden.replace("name='Regular Kegel'", "name='Regular Kegel Guide'")
                .replace("visible='false'", "visible='true'");
        Assert.assertEquals(0, count(header("DAILY PRACTICE") + hidden + unrelated,
                new DailyLocators().kegel()));
    }

    @Test public void morningAndEveningWorkoutNamesRemainSupported() throws Exception {
        for (String title : new String[]{"Morning Kegel Workout", "Evening Kegel Workout"}) {
            Assert.assertEquals(title, 1, count("<XCUIElementTypeStaticText name='" + title
                    + "' visible='true'/>", new DailyLocators().kegel()));
        }
    }

    @Test public void dailyKegelCardCannotImpersonateTheWorkoutStartScreen() throws Exception {
        Assert.assertEquals(0, count("<XCUIElementTypeOther name='DailyPlanItem'>"
                        + "<XCUIElementTypeStaticText name='Regular Kegel' visible='true'/></XCUIElementTypeOther>",
                iOSDailyPlanPageObject.kegelStartTitleLocator()));
    }

    @Test public void regularAndCustomStartHeadersRequireTheWorkoutStructure() throws Exception {
        for (String title : new String[]{"Custom Kegel Workout", "Regular Kegel (Level 2)"}) {
            String content = "<XCUIElementTypeStaticText name='" + title + "' visible='true'/>"
                    + "<XCUIElementTypeOther name='Description'/>"
                    + "<XCUIElementTypeOther name='KegelStartExerciseView'/>";
            Assert.assertEquals(1, count(content, iOSDailyPlanPageObject.kegelStartTitleLocator()));
            Assert.assertEquals(0, count(content.replace("name='Description'", "name='Unrelated'"),
                    iOSDailyPlanPageObject.kegelStartTitleLocator()));
        }
    }
}
