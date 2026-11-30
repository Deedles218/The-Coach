package tests;

import lib.ui.android.AndroidEmailEnforcementPageObject;
import lib.EmailEnforcementFixture.Stage;
import org.junit.Assert;
import org.junit.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.NoSuchElementException;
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

/** A modal E2 warning must be verified and postponed before expecting Daily. */
public class AndroidEmailWarningUnitTests {
    private static class WarningDriver extends RemoteWebDriver {
        final Document document;
        boolean open = true;
        final List<String> clicks = new ArrayList<>();
        WarningDriver() throws Exception {
            document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new InputSource(new StringReader(
                    "<hierarchy><android.app.Dialog>"
                    + node("tvDialogtitle", "Email will be required soon")
                    + node("tvDialogDescription", "Next time you will need to link your email to keep using the app. This keeps your progress and subscription safe.")
                    + node("btnNo", "LINK EMAIL") + node("btnYes", "REMIND ME LATER")
                    + "</android.app.Dialog><android.widget.Button text='REMIND ME LATER' resource-id='unrelated:id/btnYes'/></hierarchy>")));
        }
        private static String node(String id, String text) {
            return "<android.widget.TextView resource-id='com.vamapps.thecoach:id/" + id + "' text='" + text + "'/>";
        }
        @Override public List<WebElement> findElements(By by) {
            Assert.assertTrue(by.toString().startsWith("By.xpath: "));
            List<WebElement> result = new ArrayList<>();
            if (!open) return result;
            try {
                NodeList nodes = (NodeList) XPathFactory.newInstance().newXPath().evaluate(
                        by.toString().substring("By.xpath: ".length()), document, XPathConstants.NODESET);
                for (int index = 0; index < nodes.getLength(); index++) {
                    final Node node = nodes.item(index);
                    result.add(new RemoteWebElement() {
                        @Override public boolean isDisplayed() { return true; }
                        @Override public boolean isEnabled() { return true; }
                        @Override public String getAttribute(String name) { return "enabled".equals(name) ? "true" : null; }
                        @Override public void click() {
                            clicks.add(node.getAttributes().getNamedItem("resource-id").getNodeValue());
                            open = false;
                        }
                    });
                }
                return result;
            } catch (Exception failure) { throw new IllegalStateException(failure); }
        }
        @Override public WebElement findElement(By by) {
            List<WebElement> found = findElements(by);
            if (found.isEmpty()) throw new NoSuchElementException("Warning element absent");
            return found.get(0);
        }
    }

    @Test public void releaseWarningIsClosedWithItsOwnPostponeAction() throws Exception {
        WarningDriver driver = new WarningDriver();
        AndroidEmailEnforcementPageObject page = AndroidEmailEnforcementPageObject.forRelease(driver, "en");
        Method dismiss = AndroidEmailEnforcementPageObject.class.getDeclaredMethod("dismissSecondRequestWarning");
        dismiss.setAccessible(true);
        dismiss.invoke(page);
        Assert.assertEquals(java.util.Collections.singletonList("com.vamapps.thecoach:id/btnYes"), driver.clicks);
        Assert.assertFalse(driver.open);
    }

    @Test public void unrelatedConfirmationCannotBePostponedAsAnEmailWarning() throws Exception {
        WarningDriver driver = new WarningDriver();
        driver.document.getElementsByTagName("android.widget.TextView").item(0).getAttributes()
                .getNamedItem("text").setNodeValue("An unrelated confirmation");
        Method dismiss = AndroidEmailEnforcementPageObject.class.getDeclaredMethod("dismissSecondRequestWarning");
        dismiss.setAccessible(true);
        try {
            dismiss.invoke(AndroidEmailEnforcementPageObject.forRelease(driver, "en"));
            Assert.fail("An unrelated confirmation was accepted as the E2 warning");
        } catch (java.lang.reflect.InvocationTargetException expected) {
            Assert.assertTrue(expected.getCause() instanceof org.openqa.selenium.TimeoutException);
            Assert.assertTrue(expected.getCause().getMessage().contains("E2 warning is absent"));
        }
        Assert.assertTrue(driver.clicks.isEmpty());
        Assert.assertTrue(driver.open);
    }

    @Test public void releaseLaterReturnsToDailyWithoutRequiringAnotherWarning() {
        final List<String> clicks = new ArrayList<>();
        RemoteWebDriver driver = new RemoteWebDriver() {
            boolean form = true;
            @Override public List<WebElement> findElements(By by) {
                String locator = by.toString();
                Assert.assertFalse("Later must not require a second E2 warning after returning to Daily",
                        locator.contains("Email will be required soon"));
                boolean later = locator.endsWith(":id/tvRemindLater");
                boolean daily = locator.contains("nav_graph_daily") && locator.contains("@selected='true'");
                boolean content = locator.endsWith(":id/tvDaysNumber");
                if (!(form && later) && !(!form && (daily || content))) return java.util.Collections.emptyList();
                return java.util.Collections.singletonList(new RemoteWebElement() {
                    @Override public boolean isDisplayed() { return true; }
                    @Override public boolean isEnabled() { return true; }
                    @Override public String getAttribute(String name) { return "enabled".equals(name) ? "true" : null; }
                    @Override public void click() { clicks.add("REMIND ME LATER"); form = false; }
                });
            }
            @Override public WebElement findElement(By by) {
                List<WebElement> found = findElements(by);
                if (found.isEmpty()) throw new NoSuchElementException("Fixture control absent");
                return found.get(0);
            }
        };
        AndroidEmailEnforcementPageObject.forRelease(driver, "en").dismiss(Stage.E2, "later");
        Assert.assertEquals(java.util.Collections.singletonList("REMIND ME LATER"), clicks);
    }
}
