package tests;

import lib.ui.android.AndroidSubscriptionPageObject;
import lib.ui.android.AndroidOnboardingPageObject;
import org.junit.Assert;
import org.junit.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.remote.RemoteWebElement;
import org.w3c.dom.Document;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import java.io.StringReader;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/** Real XPath matching against representative native UI trees prevents false success. */
public class AndroidPaywallResultUnitTests {
    private static class ScreenDriver extends RemoteWebDriver {
        final Document document;
        ScreenDriver(String xml) throws Exception {
            document = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                    .parse(new InputSource(new StringReader("<hierarchy>" + xml + "</hierarchy>")));
        }
        @Override public List<WebElement> findElements(By by) {
            String locator = by.toString();
            Assert.assertTrue("Use the actual native locator", locator.startsWith("By.xpath: ")
                    || locator.startsWith("By.id: "));
            try {
                String xpath = locator.startsWith("By.id: ")
                        ? "//*[@resource-id='" + locator.substring("By.id: ".length()) + "']"
                        : locator.substring("By.xpath: ".length());
                NodeList nodes = (NodeList) XPathFactory.newInstance().newXPath()
                        .evaluate(xpath, document, XPathConstants.NODESET);
                List<WebElement> result = new ArrayList<>();
                for (int i = 0; i < nodes.getLength(); i++) {
                    Node node = nodes.item(i);
                    final boolean displayed = node.getAttributes().getNamedItem("displayed") == null
                            || !"false".equals(node.getAttributes().getNamedItem("displayed").getNodeValue());
                    result.add(new RemoteWebElement() {
                        @Override public boolean isDisplayed() { return displayed; }
                    });
                }
                return result;
            } catch (Exception failure) { throw new IllegalStateException(failure); }
        }
    }
    private boolean result(String method, String xml) throws Exception {
        AndroidSubscriptionPageObject page = new AndroidSubscriptionPageObject(new ScreenDriver(xml));
        Method predicate = AndroidSubscriptionPageObject.class.getDeclaredMethod(method);
        predicate.setAccessible(true);
        return (Boolean) predicate.invoke(page);
    }
    @Test public void blankWebViewDoesNotProveTheLegalDocumentLoaded() throws Exception {
        Assert.assertFalse(result("termsDestinationIsVisible", "<android.webkit.WebView/>"));
    }
    @Test public void nativeTermsTitleAloneDoesNotProveDocumentContent() throws Exception {
        Assert.assertFalse(result("termsDestinationIsVisible", "<android.widget.TextView text='Terms'/><android.webkit.WebView/>"));
    }
    @Test public void loadedLegalHeadingMustBeInsideTheWebView() throws Exception {
        for (String heading : new String[]{"TERMS OF SERVICE", "PRIVACY POLICY"}) {
            Assert.assertTrue(result("termsDestinationIsVisible", "<android.webkit.WebView><android.widget.TextView text='" + heading + "'/></android.webkit.WebView>"));
        }
    }
    @Test public void arbitraryDialogCannotProveRestoreCompleted() throws Exception {
        Assert.assertFalse(result("restoreResultIsVisible", "<android.app.Dialog><android.widget.TextView text='Welcome'/></android.app.Dialog>"));
    }
    @Test public void restoreCopyOnThePaywallIsNotAResultOfTheAction() throws Exception {
        Assert.assertFalse(result("restoreResultIsVisible", "<android.view.ViewGroup resource-id='com.vamapps.thecoach:id/clPaywallContainer'><android.widget.TextView text='Restore purchases'/></android.view.ViewGroup>"));
    }
    @Test public void anExplicitVisibleRestoreResponseQualifies() throws Exception {
        Assert.assertTrue(result("restoreResultIsVisible", "<android.app.Dialog><android.widget.TextView text='No active purchases found'/></android.app.Dialog>"));
        Assert.assertTrue(result("restoreResultIsVisible", "<android.widget.Toast text='Purchases restored successfully'/>"));
    }
    @Test public void hiddenOldRestoreResponseCannotSatisfyTheWait() throws Exception {
        Assert.assertFalse(result("restoreResultIsVisible", "<android.widget.TextView text='Purchases restored' displayed='false'/>"));
    }
    @Test public void onlyTheKnownGooglePlayNotificationOfferCanBeDismissed() throws Exception {
        Assert.assertTrue(result("postPurchasePlayPromptIsVisible", "<android.widget.TextView package='com.android.vending' text='Unlock more from Google Play'/>"));
        Assert.assertFalse(result("postPurchasePlayPromptIsVisible", "<android.widget.TextView package='another.app' text='Unlock more from Google Play'/>"));
        Assert.assertFalse(result("postPurchasePlayPromptIsVisible", "<android.widget.TextView package='com.android.vending' text='Unknown dialog'/>"));
    }
    @Test public void testPurchaseMarkersMustBelongToVisibleGooglePlayNodes() throws Exception {
        Assert.assertTrue(result("visiblePlayTestMarker", "<android.widget.TextView package='com.android.vending' text='Test card, always approves'/>"));
        Assert.assertTrue(result("visiblePlayTestMarker", "<android.view.View package='com.android.vending' content-desc='This is a test order'/>"));
        Assert.assertFalse(result("visiblePlayTestMarker", "<android.widget.TextView package='com.android.systemui' text='Test card, always approves'/>"));
        Assert.assertFalse(result("visiblePlayTestMarker", "<android.widget.TextView package='com.android.vending' displayed='false' text='Test card, always approves'/>"));
    }
    @Test public void theObservedPlayPointsInvitationIsSpecificAndOwnedByGooglePlay() throws Exception {
        String title="Get Google Play Points from purchases like this";
        Assert.assertTrue(result("postPurchasePlayPromptIsVisible", "<android.widget.TextView package='com.android.vending' text='"+title+"'/>"));
        Assert.assertFalse(result("postPurchasePlayPromptIsVisible", "<android.widget.TextView package='another.app' text='"+title+"'/>"));
        Assert.assertFalse(result("postPurchasePlayPromptIsVisible", "<android.widget.TextView package='com.android.vending' displayed='false' text='"+title+"'/>"));
        Assert.assertFalse(result("postPurchasePlayPromptIsVisible", "<android.widget.TextView package='com.android.vending' text='Not now'/>"));
        Assert.assertFalse(result("postPurchasePlayPromptIsVisible", "<android.widget.TextView package='com.android.vending' text='Join Play Points'/>"));
    }
    @Test public void onlyTheVisibleApplicationWorkbookQualifiesForOnboardingContinuation() throws Exception {
        Assert.assertTrue(new AndroidOnboardingPageObject(new ScreenDriver(
                "<android.widget.TextView resource-id='com.vamapps.thecoach:id/tvEworkbook' text='E-workbook'/>")).isWorkbookUpsellVisible());
        Assert.assertFalse(new AndroidOnboardingPageObject(new ScreenDriver(
                "<android.widget.TextView resource-id='com.vamapps.thecoach:id/tvEworkbook' displayed='false'/>")).isWorkbookUpsellVisible());
        Assert.assertFalse(new AndroidOnboardingPageObject(new ScreenDriver(
                "<android.widget.TextView resource-id='another.app:id/tvEworkbook' text='E-workbook'/>")).isWorkbookUpsellVisible());
        Assert.assertFalse(new AndroidOnboardingPageObject(new ScreenDriver(
                "<android.widget.TextView text='E-workbook'/>")).isWorkbookUpsellVisible());
    }
    @Test public void androidDisclosureCannotSilentlyUseTheIosExpectation() throws Exception {
        String old = System.getProperty("coach.paywall.expectedDisclosure");
        try {
            System.clearProperty("coach.paywall.expectedDisclosure");
            try {
                new AndroidSubscriptionPageObject(new ScreenDriver("")).assertAutoRenewalDisclosure();
                Assert.fail("A reviewed Android fixture is required before reading the UI");
            } catch (AssertionError expected) {
                Assert.assertTrue(expected.getMessage().contains("reviewed Android/locale/store-price fixture"));
            }
        } finally {
            if (old == null) System.clearProperty("coach.paywall.expectedDisclosure");
            else System.setProperty("coach.paywall.expectedDisclosure", old);
        }
    }
}
