package tests;

import lib.ui.ios.iOSCoachFlowPageObject;
import org.junit.Assert;
import org.junit.Test;
import org.openqa.selenium.WebElement;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import java.io.StringReader;

/** Observed in-app Allow must not select a native alert or an unrelated action. */
public class IOSNotificationPromptLocatorUnitTests {
    private static class Screen extends iOSCoachFlowPageObject {
        int assertions;
        int taps;
        Screen() { super(null); }
        String allow() { return NOTIFICATION_PROMPT_ALLOW_BUTTON; }
        @Override public void assertNotificationPromptIsDisplayed() { assertions++; }
        @Override public WebElement waitForElementAndClick(String locator, String message, long timeout) {
            Assert.assertEquals(1, assertions);
            Assert.assertEquals(allow(), locator);
            taps++;
            return null;
        }
    }

    private static String button(String name, boolean visible) {
        return "<XCUIElementTypeButton name='" + name + "' visible='" + visible + "'/>";
    }

    private static String prompt(String buttons, boolean visible) {
        // The current title, unnamed close, and Allow are siblings in one native container.
        return "<XCUIElementTypeOther><XCUIElementTypeButton visible='true'/>"
                + "<XCUIElementTypeStaticText name='Allow notifications to stay on track' visible='" + visible + "'/>"
                + buttons + "</XCUIElementTypeOther>";
    }

    private int count(String content) throws Exception {
        Object document = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new InputSource(new StringReader("<Application>" + content + "</Application>")));
        return ((NodeList) XPathFactory.newInstance().newXPath().evaluate(
                new Screen().allow().substring("xpath:".length()), document, XPathConstants.NODESET)).getLength();
    }

    @Test public void currentAllowIsRecognizedInsideTheNotificationPrompt() throws Exception {
        Assert.assertEquals(1, count(prompt(button("Allow", true), true)));
    }

    @Test public void previousIdentifiedAllowRemainsRecognized() throws Exception {
        Assert.assertEquals(1, count(button("push_permission_allow", true)));
    }

    @Test public void previousRemindMeActionRemainsRecognized() throws Exception {
        Assert.assertEquals(1, count(button("REMIND ME TO PRACTICE", true)));
    }

    @Test public void unrelatedAllowWithoutTheNotificationHeadingIsRejected() throws Exception {
        Assert.assertEquals(0, count("<XCUIElementTypeOther>" + button("Allow", true) + "</XCUIElementTypeOther>"));
    }

    @Test public void aSystemAlertCannotSupplyTheInAppAllow() throws Exception {
        Assert.assertEquals(0, count(prompt("", true)
                + "<XCUIElementTypeAlert>" + button("Allow", true) + "</XCUIElementTypeAlert>"));
    }

    @Test public void aHiddenNotificationHeadingCannotAuthorizeAnotherAllow() throws Exception {
        Assert.assertEquals(0, count(prompt(button("Allow", true), false)));
    }

    @Test public void aHiddenAllowCannotSatisfyTheCurrentAction() throws Exception {
        Assert.assertEquals(0, count(prompt(button("Allow", false), true)));
    }

    @Test public void closeAndLaterCannotBecomeTheAllowAction() throws Exception {
        Assert.assertEquals(0, count(prompt(button("MAYBE LATER", true), true)));
    }

    @Test public void requestingPermissionAssertsThePromptAndTapsOnce() {
        Screen screen = new Screen();
        screen.allowNotificationPrompt();
        Assert.assertEquals(1, screen.assertions);
        Assert.assertEquals(1, screen.taps);
    }
}
