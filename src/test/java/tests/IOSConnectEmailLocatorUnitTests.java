package tests;

import lib.ui.ios.iOSTestAccountPageObject;
import org.junit.Assert;
import org.junit.Test;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import java.io.StringReader;

public class IOSConnectEmailLocatorUnitTests {
    private int count(String xml) throws Exception {
        return count(iOSTestAccountPageObject.anonymousEmailTitleLocator(), xml);
    }

    private int count(String locator, String xml) throws Exception {
        return ((NodeList) XPathFactory.newInstance().newXPath().evaluate(
                locator.substring("xpath:".length()),
                DocumentBuilderFactory.newInstance().newDocumentBuilder()
                        .parse(new InputSource(new StringReader("<App>" + xml + "</App>"))),
                XPathConstants.NODESET)).getLength();
    }

    @Test public void currentAndLegacyConnectTitlesRemainRecognized() throws Exception {
        for (String title : new String[]{"Enter your email to sync your progress and settings",
                "ENTER YOUR EMAIL TO SYNC YOUR PROGRESS AND SETTINGS"}) {
            Assert.assertEquals(1, count("<XCUIElementTypeStaticText name='" + title + "'/>"));
        }
    }

    @Test public void welcomeAndMandatoryDailyEmailTitlesCannotImpersonateConnect() throws Exception {
        Assert.assertEquals(0, count("<XCUIElementTypeStaticText name='Enter the mail that is linked to your account'/>"
                + "<XCUIElementTypeStaticText name='Enter your email to sync your progress'/>"));
    }

    @Test public void buttonWithTheSameLabelIsNotTheConnectHeading() throws Exception {
        Assert.assertEquals(0, count("<XCUIElementTypeButton name='Enter your email to sync your progress and settings'/>"));
    }

    @Test public void currentAndLegacyExistingAccountTitlesRemainRecognized() throws Exception {
        for (String title : new String[]{"We’ve found an existing account", "WE’VE FOUND AN EXISTING ACCOUNT"}) {
            Assert.assertEquals(1, count(iOSTestAccountPageObject.existingAccountTitleLocator(),
                    "<XCUIElementTypeStaticText name='" + title + "'/>"));
        }
    }

    @Test public void otherAccountMessagesCannotImpersonateTheExistingAccountPrompt() throws Exception {
        Assert.assertEquals(0, count(iOSTestAccountPageObject.existingAccountTitleLocator(),
                "<XCUIElementTypeStaticText name='Your Email is confirmed!'/>"
                        + "<XCUIElementTypeStaticText name='Do you want to log in with this email?'/>"));
    }

    @Test public void existingAccountButtonCannotImpersonateTheHeading() throws Exception {
        Assert.assertEquals(0, count(iOSTestAccountPageObject.existingAccountTitleLocator(),
                "<XCUIElementTypeButton name='We’ve found an existing account'/>"));
    }
}
