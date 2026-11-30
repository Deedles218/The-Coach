package tests;

import lib.ui.OnboardingGoal;
import lib.ui.android.AndroidOnboardingPageObject;
import org.junit.Assert;
import org.junit.Test;
import java.io.ByteArrayInputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import org.w3c.dom.NodeList;

public class AndroidQuestionnaireLocatorUnitTests {
    private int destinations(String body) throws Exception {
        Field field = AndroidOnboardingPageObject.class.getDeclaredField("QUESTIONNAIRE_DESTINATION");
        field.setAccessible(true);
        String path = field.get(null).toString().substring("By.xpath: ".length());
        Object document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new ByteArrayInputStream(
                ("<hierarchy>" + body + "</hierarchy>").getBytes(StandardCharsets.UTF_8)));
        return ((NodeList) XPathFactory.newInstance().newXPath().evaluate(path, document, XPathConstants.NODESET)).getLength();
    }
    @Test public void eachKnownNativeQuestionnaireDestinationIsRecognized() throws Exception {
        String prefix = lib.Platform.getInstance().getAndroidAppPackage() + ":id/";
        for (String id : new String[]{"clPaywallContainer", "tvEworkbook", "tvHeader", "nav_graph_daily"}) {
            Assert.assertEquals(id, 1, destinations("<node resource-id='" + prefix + id + "'/>"));
        }
    }
    @Test public void anAnswerAndOrdinaryWebContentCannotEndTheQuestionnaire() throws Exception {
        Assert.assertEquals(0, destinations("<android.webkit.WebView><node resource-id='question' text='Continue?'/>"
                + "<node resource-id='answer-1' text='Yes'/></android.webkit.WebView>"));
    }
    @Test public void foreignPackageIdsCannotBecomeTheDestination() throws Exception {
        Assert.assertEquals(0, destinations("<node resource-id='another.app:id/clPaywallContainer'/>"));
    }
    @Test public void theJourneyInterstitialMustBeVisible() throws Exception {
        String title = lib.ui.android.AndroidProgramSelectionPageObject.FIRST_INTERSTITIAL.replace("'", "&apos;");
        Assert.assertEquals(1, destinations("<node text='" + title + "' displayed='true'/>"));
        Assert.assertEquals(0, destinations("<node text='" + title + "' displayed='false'/>"));
    }
    private int matches(String child) throws Exception {
        Field field = AndroidOnboardingPageObject.class.getDeclaredField("QUESTIONNAIRE_WEBVIEW");
        field.setAccessible(true);
        String path = ((String) field.get(null)).substring(6);
        Object document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new ByteArrayInputStream(
                ("<hierarchy><android.webkit.WebView>" + child + "</android.webkit.WebView></hierarchy>").getBytes(StandardCharsets.UTF_8)));
        return ((NodeList) XPathFactory.newInstance().newXPath().evaluate(path, document, XPathConstants.NODESET)).getLength();
    }
    @Test public void releaseTextViewQuestionAndLegacyViewQuestionAreBothRecognized() throws Exception {
        Assert.assertEquals(1, matches("<android.widget.TextView resource-id='question' text='Your question'/>"));
        Assert.assertEquals(1, matches("<android.view.View resource-id='question'/>"));
    }
    @Test public void ordinaryBrowserContentCannotBecomeAQuestionnaire() throws Exception {
        Assert.assertEquals(0, matches("<android.widget.TextView text='Terms of service'/>"));
    }
    @Test public void observedAnswerRowsRecognizeAQuestionWithoutStepOrQuestionId() throws Exception {
        Assert.assertEquals(1, matches("<android.widget.TextView text='How long do you usually last?'/><android.view.View "
                + "resource-id='answer-0' enabled='true'><android.widget.TextView text='&lt; 2 min'/>"
                + "</android.view.View><android.view.View resource-id='answer-1' enabled='true'>"
                + "<android.widget.TextView text='2-7 mins'/></android.view.View>"));
    }
    @Test public void theObservedAgeWelcomeIsAQuestionnaireWithAnAdultAnswer() throws Exception {
        String child = "<android.widget.TextView text='SELECT YOUR AGE TO START'/>"
                + "<android.widget.TextView enabled='true' text='Age: 18-29'/>"
                + "<android.widget.TextView enabled='true' text='Age: 30-39'/>";
        Assert.assertEquals(1, matches(child));
        Field field = AndroidOnboardingPageObject.class.getDeclaredField("RELEASE_AGE_ANSWER");
        field.setAccessible(true);
        String path = field.get(null).toString().substring("By.xpath: ".length());
        Object document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new ByteArrayInputStream(
                ("<hierarchy><android.webkit.WebView>" + child + "</android.webkit.WebView></hierarchy>")
                        .getBytes(StandardCharsets.UTF_8)));
        NodeList nodes = (NodeList) XPathFactory.newInstance().newXPath().evaluate(path, document, XPathConstants.NODESET);
        Assert.assertEquals(1, nodes.getLength());
        Assert.assertEquals("Age: 18-29", nodes.item(0).getAttributes().getNamedItem("text").getNodeValue());
    }
    @Test public void observedHerGoalDoesNotFallBackToAMaleGoal() {
        OnboardingGoal goal = OnboardingGoal.fromConfiguredValue("Cultivate desire");
        Assert.assertEquals("Cultivate desire", goal.getDisplayName());
        Assert.assertEquals("Path to Desire", goal.getExpectedProgram());
    }

    @Test public void theOldApkAgeWelcomeProvidesTheSameExplicitAdultAnswer() throws Exception {
        String child = "<android.widget.TextView text='HOW OLD ARE YOU?'/><android.widget.TextView text='1-MINUTE QUIZ'/>"
                + "<android.widget.TextView enabled='true' text='Age: 18-29'/>"
                + "<android.widget.TextView enabled='true' text='Age: 30-39'/>";
        Assert.assertEquals(1, matches(child));
        Field field = AndroidOnboardingPageObject.class.getDeclaredField("RELEASE_AGE_ANSWER");
        field.setAccessible(true);
        String path = field.get(null).toString().substring("By.xpath: ".length());
        Object document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new ByteArrayInputStream(
                ("<hierarchy><android.webkit.WebView>" + child + "</android.webkit.WebView></hierarchy>")
                        .getBytes(StandardCharsets.UTF_8)));
        NodeList nodes = (NodeList) XPathFactory.newInstance().newXPath().evaluate(path, document, XPathConstants.NODESET);
        Assert.assertEquals(1, nodes.getLength());
        Assert.assertEquals("Age: 18-29", nodes.item(0).getAttributes().getNamedItem("text").getNodeValue());
    }

    @Test public void anAgeHeadingWithoutAnyQuizChoicesIsNotAQuestionnaire() throws Exception {
        Assert.assertEquals(0, matches("<android.widget.TextView text='HOW OLD ARE YOU?'/><android.widget.TextView text='Terms'/>"));
    }
}
