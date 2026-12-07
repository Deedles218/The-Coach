package tests;

import lib.ui.ios.iOSOnboardingPageObject;
import lib.ui.ios.iOSPartnerRecipientOnboardingPageObject;
import org.junit.Assert;
import org.junit.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.Point;
import org.openqa.selenium.Rectangle;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.remote.RemoteWebElement;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.w3c.dom.Document;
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

/** Observed WebView structure, including an option whose native visible flag lies under the fixed footer. */
public class IOSWebQuestionnaireControlsUnitTests {
    private static final String MULTI = "Would you like to explore any of these?";
    private static String text(String name) {
        return "<XCUIElementTypeStaticText name='" + name + "' visible='true' enabled='true'/>";
    }
    private static String heading(String name) {
        return "<XCUIElementTypeOther name='" + name + "' traits='Header' visible='true' enabled='true'>"
                + text(name) + "</XCUIElementTypeOther>";
    }
    private static String option(String name, int y, String value) {
        return "<XCUIElementTypeSwitch name='" + name + "' value='" + value
                + "' visible='true' enabled='true' x='29' y='" + y + "' width='356' height='61'/>";
    }
    private static String multi(String options) {
        return heading(MULTI) + options
                + "<XCUIElementTypeButton name='CONTINUE' visible='true' enabled='true' x='10' y='824' width='394' height='52'/>";
    }
    private static String scale(String question, int count) {
        String result = heading(question) + heading("Rate from 1 to 5:");
        for (int n = 1; n <= count; n++) result += text(String.valueOf(n));
        return result + text("Not at all");
    }
    private static String binary() {
        return text("Do you relate to the following statement?") + heading("My desire depends on my mood.")
                + text("No") + text("Yes");
    }

    private static class Driver extends RemoteWebDriver {
        Document document;
        boolean rejectTap;
        final List<String> answers = new ArrayList<>();
        Driver(String body) { load(body); }
        void load(String body) {
            try {
                document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new InputSource(new StringReader(
                        "<App><XCUIElementTypeWebView visible='true' enabled='true' x='0' y='0' width='414' height='896'>"
                                + body + "</XCUIElementTypeWebView></App>")));
            } catch (Exception failure) { throw new AssertionError(failure); }
        }
        @Override public List<WebElement> findElements(By by) {
            Assert.assertTrue(by.toString(), by.toString().startsWith("By.xpath: "));
            try {
                NodeList nodes = (NodeList) XPathFactory.newInstance().newXPath().evaluate(
                        by.toString().substring("By.xpath: ".length()), document, XPathConstants.NODESET);
                List<WebElement> result = new ArrayList<>();
                for (int n = 0; n < nodes.getLength(); n++) result.add(new NativeElement((Element) nodes.item(n)));
                return result;
            } catch (Exception failure) { throw new AssertionError(failure); }
        }
        @Override public WebElement findElement(By by) {
            List<WebElement> found = findElements(by);
            if (found.isEmpty()) throw new NoSuchElementException("No matching web control");
            return found.get(0);
        }
        void choose(WebElement value) {
            NativeElement element = (NativeElement) value;
            answers.add(element.getAttribute("name"));
            if (rejectTap) return;
            if (element.node.getTagName().equals("XCUIElementTypeSwitch")) element.node.setAttribute("value", "1");
            else load(heading("Next question"));
        }
    }

    private static class NativeElement extends RemoteWebElement {
        final Element node;
        NativeElement(Element node) { this.node = node; }
        @Override public String getAttribute(String key) { return node.hasAttribute(key) ? node.getAttribute(key) : null; }
        @Override public boolean isDisplayed() { return !"false".equals(getAttribute("visible")); }
        @Override public boolean isEnabled() { return !"false".equals(getAttribute("enabled")); }
        @Override public Rectangle getRect() {
            return new Rectangle(new Point(number("x", 0), number("y", 0)),
                    new Dimension(number("width", 80), number("height", 30)));
        }
        private int number(String key, int fallback) {
            return node.hasAttribute(key) ? Integer.parseInt(node.getAttribute(key)) : fallback;
        }
    }

    private static class Screen extends iOSOnboardingPageObject {
        final Driver nativeDriver;
        Screen(String body) { this(new Driver(body)); }
        Screen(Driver driver) { super(driver); nativeDriver = driver; }
        boolean answer() { return selectKnownWebQuestionnaireAnswerIfPresent(); }
        @Override public WebDriverWait createWait(long timeout) { return new WebDriverWait(driver, Duration.ZERO); }
        @Override protected void tapElementCenterAndWaitForStateChange(WebElement element, long timeout) {
            nativeDriver.choose(element);
        }
    }

    @Test public void allObservedRatingQuestionsUseANumberInsteadOfTheExplanatoryText() {
        for (String question : new String[]{"How confident do you feel when it comes to intimacy?",
                "How playful and free do you feel to explore with your partner?", "How strong do your peaks usually feel?"}) {
            Screen screen = new Screen(scale(question, 5));
            Assert.assertTrue(screen.answer());
            Assert.assertEquals(Arrays.asList("1"), screen.nativeDriver.answers);
        }
    }

    @Test public void unrelatedNumbersWithoutTheScaleMarkerAreNotAnswered() {
        Screen screen = new Screen(heading("Unrelated page") + text("1") + text("2"));
        Assert.assertFalse(screen.answer());
        Assert.assertTrue(screen.nativeDriver.answers.isEmpty());
    }

    @Test public void incompleteRatingIsRejectedBeforeAnyAnswer() {
        Screen screen = new Screen(scale("How confident do you feel when it comes to intimacy?", 1));
        rejects(screen);
        Assert.assertTrue(screen.nativeDriver.answers.isEmpty());
    }

    @Test public void ratingStillRequiresItsQuestionToAdvance() {
        Screen screen = new Screen(scale("How strong do your peaks usually feel?", 5));
        screen.nativeDriver.rejectTap = true;
        rejects(screen);
        Assert.assertEquals(Arrays.asList("1"), screen.nativeDriver.answers);
    }

    @Test public void multiChoiceSelectsOneRealOptionBeforeAllowingContinue() {
        Screen screen = new Screen(multi(option("First option", 225, "0") + option("Second option", 297, "0")));
        Assert.assertTrue(screen.answer());
        Assert.assertFalse("An already selected checkbox must not be toggled off", screen.answer());
        Assert.assertEquals(Arrays.asList("First option"), screen.nativeDriver.answers);
    }

    @Test public void aVisibleFlagDoesNotMakeAnOptionUnderTheFooterTappable() {
        Screen screen = new Screen(multi(option("Occluded option", 801, "0") + option("Safe option", 225, "0")));
        Assert.assertTrue(screen.answer());
        Assert.assertEquals(Arrays.asList("Safe option"), screen.nativeDriver.answers);
    }

    @Test public void alreadySelectedMultiChoiceIsLeftForContinue() {
        Screen screen = new Screen(multi(option("Selected option", 225, "1")));
        Assert.assertFalse(screen.answer());
        Assert.assertTrue(screen.nativeDriver.answers.isEmpty());
    }

    @Test public void disabledContinueDoesNotPreventChoosingTheRequiredAnswer() {
        Screen screen = new Screen(multi(option("First option", 225, "0"))
                .replace("name='CONTINUE' visible='true' enabled='true'", "name='CONTINUE' visible='true' enabled='false'"));
        Assert.assertTrue(screen.answer());
        Assert.assertEquals(Arrays.asList("First option"), screen.nativeDriver.answers);
    }

    @Test public void selectedAnswerWithDisabledContinueIsNotToggledOrResubmitted() {
        Screen screen = new Screen(multi(option("First option", 225, "1"))
                .replace("name='CONTINUE' visible='true' enabled='true'", "name='CONTINUE' visible='true' enabled='false'"));
        rejects(screen);
        Assert.assertTrue(screen.nativeDriver.answers.isEmpty());
    }

    @Test public void anUnchangedCheckboxCannotLeadToContinue() {
        Screen screen = new Screen(multi(option("First option", 225, "0")));
        screen.nativeDriver.rejectTap = true;
        rejects(screen);
        Assert.assertEquals(Arrays.asList("First option"), screen.nativeDriver.answers);
    }

    @Test public void onlyOccludedOptionsFailWithoutAnArbitraryTap() {
        Screen screen = new Screen(multi(option("Occluded option", 801, "0")));
        rejects(screen);
        Assert.assertTrue(screen.nativeDriver.answers.isEmpty());
    }

    @Test public void binaryQuestionUsesNoInsteadOfItsStatement() {
        Screen screen = new Screen(binary());
        Assert.assertTrue(screen.answer());
        Assert.assertEquals(Arrays.asList("No"), screen.nativeDriver.answers);
    }

    @Test public void binaryAnswerStillRequiresANewStatement() {
        Screen screen = new Screen(binary());
        screen.nativeDriver.rejectTap = true;
        rejects(screen);
        Assert.assertEquals(Arrays.asList("No"), screen.nativeDriver.answers);
    }

    @Test public void incompleteBinaryAnswersFailBeforeAnyTap() {
        Screen screen = new Screen(binary().replace(text("Yes"), ""));
        rejects(screen);
        Assert.assertTrue(screen.nativeDriver.answers.isEmpty());
    }

    @Test public void unrelatedYesNoAndConsentSwitchesAreNotConsumed() {
        Screen screen = new Screen(heading("Accept terms") + text("No") + text("Yes")
                + option("Consent", 225, "0"));
        Assert.assertFalse(screen.answer());
        Assert.assertTrue(screen.nativeDriver.answers.isEmpty());
    }

    @Test public void explicitRecipientAnswersRemainThreeYesAndTheObservedNamedOption() throws Exception {
        Driver driver = new Driver(multi(option("Experimenting with my A &amp; G Zones", 225, "0")));
        iOSPartnerRecipientOnboardingPageObject recipient = new iOSPartnerRecipientOnboardingPageObject(driver);
        for (String[] expected : new String[][]{{"preferredWebRatingAnswer", "3"},
                {"preferredWebBinaryAnswer", "Yes"}, {"preferredWebMultiChoiceAnswer", "Experimenting with my A & G Zones"}}) {
            java.lang.reflect.Method method = iOSPartnerRecipientOnboardingPageObject.class.getDeclaredMethod(expected[0]);
            method.setAccessible(true);
            Assert.assertEquals(expected[1], method.invoke(recipient));
        }
        Screen rating = new Screen(scale("How confident do you feel when it comes to intimacy?", 5)) {
            @Override protected String preferredWebRatingAnswer() { return "3"; }
        };
        Assert.assertTrue(rating.answer());
        Assert.assertEquals(Arrays.asList("3"), rating.nativeDriver.answers);
        Screen statement = new Screen(binary()) {
            @Override protected String preferredWebBinaryAnswer() { return "Yes"; }
        };
        Assert.assertTrue(statement.answer());
        Assert.assertEquals(Arrays.asList("Yes"), statement.nativeDriver.answers);
        Screen choice = new Screen(multi(option("Another option", 225, "0") + option("Named option", 297, "0"))) {
            @Override protected String preferredWebMultiChoiceAnswer() { return "Named option"; }
        };
        Assert.assertTrue(choice.answer());
        Assert.assertEquals(Arrays.asList("Named option"), choice.nativeDriver.answers);
    }

    @Test public void anotherSelectedOptionDoesNotReplaceTheExplicitRecipientAnswer() {
        Screen screen = new Screen(multi(option("Another option", 225, "1") + option("Named option", 297, "0"))) {
            @Override protected String preferredWebMultiChoiceAnswer() { return "Named option"; }
        };
        Assert.assertTrue(screen.answer());
        Assert.assertEquals(Arrays.asList("Named option"), screen.nativeDriver.answers);
        Assert.assertFalse(screen.answer());
    }

    private void rejects(Screen screen) {
        try { screen.answer(); Assert.fail("A nonfunctional or incomplete control must not pass"); }
        catch (TimeoutException expected) { }
    }
}
