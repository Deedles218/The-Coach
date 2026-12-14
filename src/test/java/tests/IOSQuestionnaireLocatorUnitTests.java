package tests;

import lib.ui.ios.iOSCoachFlowPageObject;
import lib.ui.ios.iOSOnboardingPageObject;
import org.junit.Assert;
import org.junit.Test;
import org.w3c.dom.NodeList;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;

public class IOSQuestionnaireLocatorUnitTests {
    private int invitationCloseButtons(String xml) throws Exception {
        Object document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(
                new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
        return ((NodeList) XPathFactory.newInstance().newXPath().evaluate(
                iOSCoachFlowPageObject.feedbackInvitationCloseLocator().substring(6),
                document, XPathConstants.NODESET)).getLength();
    }

    @Test public void onlyTheUniqueCloseButtonInsideTheFeedbackInvitationIsSelected() throws Exception {
        String close = "<XCUIElementTypeButton visible='true' enabled='true'/>";
        String invitation = "<App>" + close + "<XCUIElementTypeOther>"
                + "<XCUIElementTypeStaticText name='Got a minute?' visible='true'/>"
                + "<XCUIElementTypeButton name='SHARE FEEDBACK' visible='true' enabled='true'/>"
                + close + "</XCUIElementTypeOther></App>";
        Assert.assertEquals(1, invitationCloseButtons(invitation));
        Assert.assertEquals(0, invitationCloseButtons(invitation.replace("SHARE FEEDBACK", "CONTINUE")));
        Assert.assertEquals(0, invitationCloseButtons(invitation.replace(close, close + close)));
        Assert.assertEquals(0, invitationCloseButtons(invitation.replace(close, "")));
        Assert.assertEquals(0, invitationCloseButtons(invitation.replace(close,
                "<XCUIElementTypeButton label='Submit' visible='true' enabled='true'/>")));
    }

    private int matches(boolean question, boolean scale, boolean visible) throws Exception {
        String xml = "<App><XCUIElementTypeWebView>"
                + (question ? "<XCUIElementTypeStaticText name='How satisfied are you with your intimate life?'/>": "")
                + (scale ? "<XCUIElementTypeStaticText name='Rate from 1 to 5:'/>": "")
                + "<XCUIElementTypeStaticText name='1' visible='" + visible + "' enabled='true' y='297'/>"
                + "<XCUIElementTypeStaticText name='Not at all' visible='true' enabled='true' y='340'/>"
                + "</XCUIElementTypeWebView></App>";
        Object document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(
                new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
        return ((NodeList) XPathFactory.newInstance().newXPath().evaluate(
                iOSOnboardingPageObject.satisfactionRatingAnswerLocator().substring(6),
                document, XPathConstants.NODESET)).getLength();
    }

    @Test public void observedAnswerAboveOldCoordinateCutoffIsAccepted() throws Exception {
        Assert.assertEquals(1, matches(true, true, true));
    }
    @Test public void unrelatedNumberAndUnconfirmedScaleAreRejected() throws Exception {
        Assert.assertEquals(0, matches(false, true, true));
        Assert.assertEquals(0, matches(true, false, true));
    }
    @Test public void hiddenAnswerIsRejected() throws Exception {
        Assert.assertEquals(0, matches(true, true, false));
    }
}
