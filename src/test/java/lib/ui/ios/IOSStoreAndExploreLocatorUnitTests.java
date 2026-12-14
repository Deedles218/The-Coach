package lib.ui.ios;

import org.junit.Assert;
import org.junit.Test;
import org.xml.sax.InputSource;

import javax.xml.xpath.XPathFactory;
import java.io.StringReader;

public class IOSStoreAndExploreLocatorUnitTests {
    private static int matches(String locator, String xml) throws Exception {
        Assert.assertTrue(locator.startsWith("xpath:"));
        String count = XPathFactory.newInstance().newXPath().evaluate(
                "count(" + locator.substring(6) + ")", new InputSource(new StringReader("<root>" + xml + "</root>")));
        return Integer.parseInt(count);
    }

    private static String button(String name) {
        return "<XCUIElementTypeButton name='" + name + "' visible='true'/>";
    }

    @Test public void badgeNeedsAnotherSelectedTabAndDoesNotAcceptSelectedShop() throws Exception {
        String tabs = "<XCUIElementTypeTabBar><XCUIElementTypeOther>"
                + "<XCUIElementTypeButton name='Today' value='1' visible='true'/>"
                + "</XCUIElementTypeOther><XCUIElementTypeOther>" + button("Shop")
                + "</XCUIElementTypeOther></XCUIElementTypeTabBar>";
        String full = tabs.replace("name='Shop'", "name='Shop' value='1 item'");
        String selected = full.replace("1 item", "1").replace("name='Today' value='1'", "name='Today'");
        Assert.assertEquals(1, matches(IOSCartPageObject.badge("Today", false), tabs));
        Assert.assertEquals(1, matches(IOSCartPageObject.badge("Today", true), full));
        Assert.assertEquals(0, matches(IOSCartPageObject.badge("Today", false), full));
        Assert.assertEquals(0, matches(IOSCartPageObject.badge("Explore", true), full));
        for (boolean present : new boolean[]{true, false}) {
            Assert.assertEquals(0, matches(IOSCartPageObject.badge("Today", present), selected));
            Assert.assertEquals(0, matches(IOSCartPageObject.badge("Today", present), tabs.replace(button("Shop"), "")));
        }
    }

    private static String shop(String content) {
        return "<XCUIElementTypeWebView><XCUIElementTypeOther name='The Coach | Shop'>" + content
                + "</XCUIElementTypeOther></XCUIElementTypeWebView>";
    }

    @Test public void hiddenDrawerAndBannerAreNotVisibleEvidence() throws Exception {
        String xml = shop("<XCUIElementTypeOther>" + button("Close") + "<XCUIElementTypeOther name='Your cart is empty'>"
                + "<XCUIElementTypeStaticText name='Your cart is empty' visible='false'/></XCUIElementTypeOther>"
                + "</XCUIElementTypeOther><XCUIElementTypeStaticText name='Continue checkout' visible='false'/>");
        for (String locator : new String[]{IOSCartPageObject.EMPTY, IOSCartPageObject.BANNER}) {
            Assert.assertEquals(0, matches(locator, xml));
            Assert.assertEquals(1, matches(locator, xml.replace("false", "true")));
        }
        Assert.assertEquals(1, matches(IOSCartPageObject.BANNER, button("AbandonedCartCloseButtonIcon")));
        Assert.assertEquals(0, matches(IOSCartPageObject.CLOSE, button("Close")));
    }

    @Test public void anonymousCartButtonMustShareTheHeaderWithTheStoreLogo() throws Exception {
        String header = "<XCUIElementTypeOther><XCUIElementTypeLink><XCUIElementTypeImage/></XCUIElementTypeLink>"
                + "<XCUIElementTypeOther>" + button("") + "</XCUIElementTypeOther></XCUIElementTypeOther>";
        Assert.assertEquals(1, matches(IOSCartPageObject.CART, shop(header + button(""))));
        Assert.assertEquals(0, matches(IOSCartPageObject.CART, header));
        Assert.assertEquals(0, matches(IOSCartPageObject.CART, shop(header.replace("<XCUIElementTypeImage/>", ""))));
    }

    @Test public void storeDoesNotSelectCheckoutOrRemoveAnotherProduct() throws Exception {
        String row = shop("<XCUIElementTypeOther>" + button("Close")
                + "<XCUIElementTypeOther name='Your cart · 1' visible='true'/>"
                + "<XCUIElementTypeOther>" + button("") + "</XCUIElementTypeOther>"
                + "<XCUIElementTypeImage name='Fixture'/><XCUIElementTypeOther>" + button("")
                + "<XCUIElementTypeStaticText name='1' visible='true'/>" + button("") + "</XCUIElementTypeOther>"
                + "<XCUIElementTypeLink name='Fixture' visible='true'/></XCUIElementTypeOther>");
        String controls = button("Checkout") + button("BUY NOW") + button("Add");
        Assert.assertEquals(0, matches(IOSCartPageObject.ADD, shop(controls)));
        Assert.assertEquals(1, matches(IOSCartPageObject.ADD, shop(controls + button("Add to cart $29.95"))));
        String remove = IOSCartPageObject.removeButton("Fixture");
        Assert.assertEquals(1, matches(remove, row + controls));
        Assert.assertEquals(0, matches(remove, row.replace("Fixture", "Other") + controls));
        Assert.assertEquals(0, matches(remove, row.replace("'1'", "'2'") + controls));
        Assert.assertEquals(0, matches(remove, row.replace("cart · 1", "cart · 2")));
        Assert.assertEquals(0, matches(remove, row.replace(button(""), button("Checkout"))));
    }

    @Test public void nativeShareCloseIsScopedToVisibleActivityHeader() throws Exception {
        String xml = button("Close") + "<XCUIElementTypeNavigationBar name='UIActivityContentView'>"
                + button("Закрыть") + "</XCUIElementTypeNavigationBar>";
        String close = IOSVideoSharingPageObject.HEADER_SHARE_CLOSE;
        Assert.assertEquals(1, matches(close, xml));
        Assert.assertEquals(1, matches(close, xml.replace("Закрыть", "Close")));
        Assert.assertEquals(0, matches(close, xml.replace("Закрыть", "Cancel")));
        Assert.assertEquals(0, matches(close, xml.replace("true", "false")));
    }

    @Test public void relaxationRequiresTheSameSelectedExerciseAndAnActiveInstruction() throws Exception {
        String player = "<XCUIElementTypeOther>" + button("navBarRoundClose") + button("PlayerPauseIcon")
                + "<XCUIElementTypeStaticText name='Relax' visible='true'/><XCUIElementTypeCollectionView>"
                + "<XCUIElementTypeCell traits='Selected'><XCUIElementTypeStaticText name='WAVES' visible='true'/>"
                + "</XCUIElementTypeCell></XCUIElementTypeCollectionView></XCUIElementTypeOther>";
        String relax = iOSDailyPlanPageObject.phaseForWorkout("WAVES", false);
        String contraction = iOSDailyPlanPageObject.phaseForWorkout("WAVES", true);
        Assert.assertEquals(1, matches(relax, player));
        Assert.assertEquals(0, matches(relax, player.replace("WAVES", "SQUEEZE")));
        Assert.assertEquals(0, matches(relax, player.replace("Relax", "REST")));
        Assert.assertEquals(0, matches(relax, player.replace("Selected", "")));
        Assert.assertEquals(1, matches(contraction, player.replace("Relax", "Contract and hold")));
        Assert.assertEquals(0, matches(contraction, player));
    }

    @Test public void customKegelMustBeInsideBodyPractices() throws Exception {
        String xml = "<XCUIElementTypeOther name='CoachProgramDetailedSectionViewExploreExerciseVideoCellView'>"
                + "<XCUIElementTypeStaticText name='Body Practices'/><XCUIElementTypeCollectionView>"
                + "<XCUIElementTypeOther name='ExploreExerciseVideoCellView'>"
                + "<XCUIElementTypeStaticText name='Custom Kegel'/></XCUIElementTypeOther>"
                + "</XCUIElementTypeCollectionView></XCUIElementTypeOther>";
        Assert.assertEquals(1, matches(iOSExplorePageObject.HIM_CUSTOM_KEGEL, xml));
        Assert.assertEquals(0, matches(iOSExplorePageObject.HIM_CUSTOM_KEGEL, xml.replace("Body Practices", "Quick Tips")));
        Assert.assertEquals(0, matches(iOSExplorePageObject.HIM_CUSTOM_KEGEL, xml.replace("Custom Kegel", "Body Scan")));
    }
}
