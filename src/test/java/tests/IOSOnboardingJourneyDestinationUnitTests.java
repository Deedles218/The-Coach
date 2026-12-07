package tests;

import lib.ui.ios.iOSOnboardingPageObject;
import org.junit.Assert;
import org.junit.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.NoAlertPresentException;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.remote.RemoteWebElement;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import java.io.StringReader;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Native additional goals may finish at Main Journey before any web survey or Today. */
public class IOSOnboardingJourneyDestinationUnitTests {
    @Test public void additionalGoalsReachTheReviewedJourneyWithoutChoosingIt() {
        Driver driver = new Driver("SHOW MY JOURNEY");
        new Screen(driver).selectGoal("Improve sex skills");
        Assert.assertEquals(Arrays.asList("INCREASE SELF CONFIDENCE", "CONTINUE"), driver.actions);
        Assert.assertTrue(driver.destinationVisible);
    }

    @Test public void questionnaireStopsAtTheJourneyIntroOrRecommendation() {
        for (String destination : Arrays.asList("SHOW MY JOURNEY", "SOUNDS GOOD")) {
            Driver driver = new Driver(destination);
            driver.destinationVisible = true;
            new Screen(driver).completeQuestionnaire();
            Assert.assertTrue("A pending Main Journey must not be selected automatically", driver.actions.isEmpty());
        }
    }

    @Test public void anUnrelatedDestinationAfterGoalsStillFails() {
        Driver driver = new Driver("Unrelated page");
        try {
            new Screen(driver).selectGoal("Improve sex skills");
            Assert.fail("Unknown screens cannot complete native goal preparation");
        } catch (TimeoutException expected) {
            Assert.assertEquals(Arrays.asList("INCREASE SELF CONFIDENCE", "CONTINUE"), driver.actions);
        }
    }

    @Test(expected = TimeoutException.class)
    public void aJourneyIntroDoesNotCountAsAnAuthorizedToday() {
        Driver driver = new Driver("SHOW MY JOURNEY");
        driver.destinationVisible = true;
        new Screen(driver).waitForToday();
    }

    private static final class Screen extends iOSOnboardingPageObject {
        private final Driver fixture;
        Screen(Driver driver) { super(driver); fixture = driver; }
        @Override public WebDriverWait createWait(long seconds) {
            return new WebDriverWait(driver, Duration.ZERO);
        }
        @Override protected void tapElementCenterAndWaitForStateChange(WebElement element, long seconds) {
            fixture.choose(element.getAttribute("name"));
        }
    }

    private static final class Driver extends RemoteWebDriver {
        final String destination;
        final List<String> actions = new ArrayList<>();
        boolean selected;
        boolean destinationVisible;
        Driver(String destination) { this.destination = destination; }

        void choose(String name) {
            actions.add(name);
            if ("INCREASE SELF CONFIDENCE".equals(name)) selected = true;
            else {
                Assert.assertEquals("CONTINUE", name);
                Assert.assertTrue("Additional goals require the reviewed answer", selected);
                destinationVisible = true;
            }
        }

        @Override protected org.openqa.selenium.remote.Response execute(String command, Map<String, ?> parameters) {
            if ("getAlertText".equals(command)) throw new NoAlertPresentException("No system alert in fixture");
            throw new AssertionError("Unexpected remote command: " + command);
        }

        @Override public String getPageSource() {
            String body = destinationVisible ? node("XCUIElementTypeButton", destination, "true")
                    : node("XCUIElementTypeStaticText", "WHAT ELSE DO YOU WANT TO ACHIEVE?", "true")
                    + "<XCUIElementTypeOther name='StartQuestionnaireCheckedView' visible='true'>"
                    + node("XCUIElementTypeStaticText", "INCREASE SELF CONFIDENCE", "true")
                    + "<XCUIElementTypeButton value='" + (selected ? "1" : "0") + "' visible='true' enabled='true'/></XCUIElementTypeOther>"
                    + node("XCUIElementTypeButton", "CONTINUE", selected ? "true" : "false");
            return "<App>" + body + "</App>";
        }

        private String node(String type, String name, String enabled) {
            return "<" + type + " name='" + name + "' visible='true' enabled='" + enabled + "'/>";
        }

        @Override public List<WebElement> findElements(By by) {
            String locator = by.toString();
            String xpath = locator.startsWith("By.id: ") ? "//*[@name='" + locator.substring(7) + "']"
                    : locator.startsWith("By.xpath: ") ? locator.substring(10) : null;
            Assert.assertNotNull("Unexpected locator: " + locator, xpath);
            try {
                Object document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(
                        new InputSource(new StringReader(getPageSource())));
                NodeList nodes = (NodeList) XPathFactory.newInstance().newXPath().evaluate(xpath, document, XPathConstants.NODESET);
                List<WebElement> result = new ArrayList<>();
                for (int n = 0; n < nodes.getLength(); n++) result.add(new NativeElement((Element) nodes.item(n)));
                return result;
            } catch (Exception failure) { throw new AssertionError(failure); }
        }

        @Override public WebElement findElement(By by) {
            List<WebElement> found = findElements(by);
            if (found.isEmpty()) throw new NoSuchElementException(by.toString());
            return found.get(0);
        }
    }

    private static final class NativeElement extends RemoteWebElement {
        private final Element node;
        NativeElement(Element node) { this.node = node; }
        @Override public boolean isDisplayed() { return "true".equals(node.getAttribute("visible")); }
        @Override public boolean isEnabled() { return "true".equals(node.getAttribute("enabled")); }
        @Override public String getAttribute(String key) { return node.hasAttribute(key) ? node.getAttribute(key) : null; }
    }
}
