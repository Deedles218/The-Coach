package tests;

import lib.ui.MasterclassPageObject;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import java.io.StringReader;
import java.lang.reflect.Method;

public class MasterclassNavigationUnitTests {
    private String previousPlatform;
    private String previousCourse;
    private static final String TITLE = "The Art of Sensual Massage";

    @Before public void saveConfiguration() {
        previousPlatform = System.getProperty("platform");
        previousCourse = System.getProperty("masterclass.course");
        System.setProperty("masterclass.course", TITLE);
    }

    @After public void restoreConfiguration() {
        restore("platform", previousPlatform);
        restore("masterclass.course", previousCourse);
    }

    private void restore(String key, String value) {
        if (value == null) System.clearProperty(key);
        else System.setProperty(key, value);
    }

    private int openCourseMatches(String platform, String xml) throws Exception {
        System.setProperty("platform", platform);
        Method locator = MasterclassPageObject.class.getDeclaredMethod("courseContent");
        locator.setAccessible(true);
        String xpath = ((String) locator.invoke(new MasterclassPageObject(null))).substring("xpath:".length());
        return ((NodeList) XPathFactory.newInstance().newXPath().evaluate(xpath,
                DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new InputSource(new StringReader(xml))),
                XPathConstants.NODESET)).getLength();
    }

    @Test public void iosCatalogCardDoesNotMeanCourseRemainedOpenAfterBack() throws Exception {
        Assert.assertEquals(0, openCourseMatches("ios", "<App><XCUIElementTypeCollectionView>"
                + "<XCUIElementTypeStaticText name='" + TITLE + "' visible='true'/>"
                + "</XCUIElementTypeCollectionView></App>"));
    }

    @Test public void iosVisibleEmbeddedCourseStillPreventsSuccessfulReturn() throws Exception {
        String course = "<App><XCUIElementTypeWebView><XCUIElementTypeOther>"
                + "<XCUIElementTypeStaticText name='" + TITLE + "' visible='%s'/>"
                + "</XCUIElementTypeOther></XCUIElementTypeWebView></App>";
        Assert.assertEquals(1, openCourseMatches("ios", String.format(course, "true")));
        Assert.assertEquals(0, openCourseMatches("ios", String.format(course, "false")));
    }

    @Test public void androidCatalogCardDoesNotMeanCourseRemainedOpenAfterBack() throws Exception {
        Assert.assertEquals(0, openCourseMatches("android", "<hierarchy><android.widget.TextView text='"
                + TITLE + "'/></hierarchy>"));
    }

    @Test public void androidEmbeddedHeadingRetainsWhitespaceNormalization() throws Exception {
        Assert.assertEquals(1, openCourseMatches("android", "<hierarchy><android.webkit.WebView>"
                + "<android.view.View text='  " + TITLE + "  '/>"
                + "</android.webkit.WebView></hierarchy>"));
    }
}
