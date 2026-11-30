package tests;

import lib.ui.android.AndroidMasterclassPlayerPageObject;
import org.junit.Assert;
import org.junit.Test;
import org.openqa.selenium.Rectangle;
import java.util.HashMap;
import java.util.Map;

public class AndroidMasterclassPlayerGeometryUnitTests {
    private int nativeViews(String xml) throws Exception {
        java.lang.reflect.Field field = AndroidMasterclassPlayerPageObject.class.getDeclaredField("webView");
        field.setAccessible(true);
        String locator = field.get(new AndroidMasterclassPlayerPageObject(null, "https://reviewed.example.invalid/")).toString();
        org.w3c.dom.Document document = javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new org.xml.sax.InputSource(new java.io.StringReader(xml)));
        org.w3c.dom.NodeList matches = (org.w3c.dom.NodeList) javax.xml.xpath.XPathFactory.newInstance().newXPath()
                .evaluate(locator.substring("By.xpath: ".length()), document, javax.xml.xpath.XPathConstants.NODESET);
        return matches.getLength();
    }
    @Test public void nestedNativeWebViewNodesRepresentOneOwnedSurface() throws Exception {
        Assert.assertEquals(1, nativeViews("<hierarchy><android.webkit.WebView package='com.vamapps.thecoach'>"
                + "<android.webkit.WebView package='com.vamapps.thecoach'/></android.webkit.WebView>"
                + "<android.webkit.WebView package='other.application'/></hierarchy>"));
    }
    @Test public void independentOwnedSurfacesRemainAmbiguousForTheCaller() throws Exception {
        Assert.assertEquals(2, nativeViews("<hierarchy><android.webkit.WebView package='com.vamapps.thecoach'/>"
                + "<android.webkit.WebView package='com.vamapps.thecoach'/></hierarchy>"));
    }
    private Map<String, Object> media() {
        Map<String, Object> media = new HashMap<>();
        media.put("viewportWidth", 400); media.put("viewportHeight", 600);
        media.put("x", 0); media.put("y", 0); media.put("width", 400); media.put("height", 600);
        return media;
    }
    @Test public void cssCoordinatesRespectTheNativeStatusBarAndPixelScale() {
        Rectangle result = AndroidMasterclassPlayerPageObject.videoBounds(new Rectangle(0, 63, 1620, 1080), media());
        Assert.assertEquals(new Rectangle(0, 63, 1620, 1080), result);
    }
    @Test public void anInsetVideoUsesItsOwnBoundsWithinTheWebView() {
        Map<String, Object> media = media(); media.put("x", 40); media.put("y", 60);
        media.put("width", 320); media.put("height", 480);
        Assert.assertEquals(new Rectangle(108, 225, 1296, 864),
                AndroidMasterclassPlayerPageObject.videoBounds(new Rectangle(0, 63, 1620, 1080), media));
    }
    @Test(expected = AssertionError.class) public void aGestureCannotTargetAnOffscreenVideo() {
        Map<String, Object> media = media(); media.put("x", -1);
        AndroidMasterclassPlayerPageObject.videoBounds(new Rectangle(0, 63, 1620, 1080), media);
    }
    @Test(expected = AssertionError.class) public void unknownViewportGeometryCannotBecomeATap() {
        Map<String, Object> media = media(); media.put("viewportWidth", Double.NaN);
        AndroidMasterclassPlayerPageObject.videoBounds(new Rectangle(0, 63, 1620, 1080), media);
    }
}
