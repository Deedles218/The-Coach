package tests;

import lib.ui.ios.iOSDailyPlanPageObject;
import org.junit.Assert;
import org.junit.Test;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

/** Both observed iOS images must belong to the exact card and nearest section. */
public class IOSPostponedPracticeLocatorUnitTests {
    private String heading(String title) {
        return "<XCUIElementTypeCell><XCUIElementTypeStaticText name='TitleBlock.Title' label='"
                + title + "'/></XCUIElementTypeCell>";
    }

    private String card(String title, String icon, boolean visible) {
        return "<XCUIElementTypeCell><XCUIElementTypeOther name='DailyPlanItem'>"
                + "<XCUIElementTypeStaticText name='" + title + "'/>"
                + (icon == null ? "" : "<XCUIElementTypeImage name='" + icon + "' visible='" + visible + "'/>")
                + "</XCUIElementTypeOther></XCUIElementTypeCell>";
    }

    private int matches(String body, String section, String title) throws Exception {
        Object xml = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new ByteArrayInputStream(
                ("<App><XCUIElementTypeCollectionView>" + body + "</XCUIElementTypeCollectionView></App>")
                        .getBytes(StandardCharsets.UTF_8)));
        return ((NodeList) XPathFactory.newInstance().newXPath().evaluate(
                iOSDailyPlanPageObject.postponedPracticeCardLocator(section, title).substring("xpath:".length()),
                xml, XPathConstants.NODESET)).getLength();
    }

    @Test public void himClockIsAcceptedOnTheChosenPractice() throws Exception {
        Assert.assertEquals(1, matches(heading("DAILY PRACTICE")
                + card("Streaming Play", "ItemMovedForward", true), "DAILY PRACTICE", "Streaming Play"));
    }

    @Test public void herClockIsAcceptedOnTheChosenPractice() throws Exception {
        Assert.assertEquals(1, matches(heading("DAILY PRACTICE")
                + card("Awaken Your Deep Pleasure", "MovedItemForwardWoman", true),
                "DAILY PRACTICE", "Awaken Your Deep Pleasure"));
    }

    @Test public void anotherCardClockCannotSatisfyTheChosenPractice() throws Exception {
        Assert.assertEquals(0, matches(heading("DAILY PRACTICE") + card("Target", null, true)
                + card("Other", "MovedItemForwardWoman", true), "DAILY PRACTICE", "Target"));
    }

    @Test public void anEarlierCatchUpHeadingCannotMatchADailyPracticeCard() throws Exception {
        Assert.assertEquals(0, matches(heading("TO CATCH-UP") + card("Other", null, true)
                + heading("DAILY PRACTICE") + card("Target", "ItemMovedForward", true), "TO CATCH-UP", "Target"));
    }

    @Test public void repeatMoveUsesTheCatchUpCard() throws Exception {
        Assert.assertEquals(1, matches(heading("DAILY PRACTICE") + card("Other", null, true)
                + heading("TO CATCH-UP") + card("Target", "MovedItemForwardWoman", true), "TO CATCH-UP", "Target"));
    }

    @Test public void aHiddenClockCannotSatisfyTheCheck() throws Exception {
        Assert.assertEquals(0, matches(heading("DAILY PRACTICE") + card("Target", "ItemMovedForward", false),
                "DAILY PRACTICE", "Target"));
    }
}
