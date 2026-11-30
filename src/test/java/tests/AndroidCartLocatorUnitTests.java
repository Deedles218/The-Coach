package tests;

import lib.ui.android.AndroidCartPageObject;
import org.junit.Assert;
import org.junit.Test;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import java.io.StringReader;
import java.lang.reflect.Field;

public class AndroidCartLocatorUnitTests {
    private NodeList cartControls(String header, String page) throws Exception {
        String xml = "<hierarchy><android.webkit.WebView><android.view.View>"
                + "<android.view.View clickable='true' content-desc='logo-primary-reviewed'/>"
                + header + "</android.view.View>" + page + "</android.webkit.WebView></hierarchy>";
        Field field = AndroidCartPageObject.class.getDeclaredField("CART");
        field.setAccessible(true);
        String locator = (String) field.get(null);
        return (NodeList) XPathFactory.newInstance().newXPath().evaluate(locator.substring("xpath:".length()),
                DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new InputSource(new StringReader(xml))),
                XPathConstants.NODESET);
    }

    @Test public void emptyCartButtonIsScopedToTheLogoHeader() throws Exception {
        NodeList result = cartControls("<android.view.View><android.widget.Button clickable='true' data-id='cart'/></android.view.View>",
                "<android.widget.Button clickable='true' data-id='other-page-button'/>");
        Assert.assertEquals(1, result.getLength());
        Assert.assertEquals("cart", result.item(0).getAttributes().getNamedItem("data-id").getNodeValue());
    }

    @Test public void olderNamedCartAndItsNumericBadgeRemainSupported() throws Exception {
        Assert.assertEquals(1, cartControls("<android.view.View clickable='true' content-desc='cart'/>", "").getLength());
        Assert.assertEquals(1, cartControls("<android.view.View clickable='true'><android.widget.TextView text='2'/></android.view.View>", "").getLength());
    }

    @Test public void namedHeaderActionsAndButtonsOutsideTheHeaderAreNotCart() throws Exception {
        Assert.assertEquals(0, cartControls("<android.view.View><android.widget.Button clickable='true' content-desc='Menu'/></android.view.View>",
                "<android.view.View><android.widget.Button clickable='true'/></android.view.View>").getLength());
    }

    @Test public void multipleUnnamedHeaderButtonsRemainAmbiguousForTheCaller() throws Exception {
        String action = "<android.view.View><android.widget.Button clickable='true'/></android.view.View>";
        Assert.assertEquals(2, cartControls(action + action, "").getLength());
    }
}
