package tests;

import lib.ui.ios.IOSBookmarkTooltipAppearance;
import lib.ui.ios.IOSBookmarkTooltipAppearance.Arrow;
import lib.ui.ios.IOSBookmarkTooltipAppearance.Direction;
import lib.ui.ios.iOSBookmarksPageObject;
import org.junit.Assert;
import org.junit.Test;
import org.openqa.selenium.Point;
import org.openqa.selenium.Rectangle;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

public class IOSBookmarkTooltipAppearanceUnitTests {
    private static final Rectangle OBSERVED_LABEL = new Rectangle(282, 331, 37, 103);

    private byte[] observedScreenshot() throws Exception {
        try (InputStream input = getClass().getResourceAsStream("/bookmarks/ios-tooltip-up.png")) {
            Assert.assertNotNull("Keep the original observed tooltip fixture", input);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192]; int count;
            while ((count = input.read(buffer)) != -1) bytes.write(buffer, 0, count);
            return bytes.toByteArray();
        }
    }

    @Test public void actualHerScreenshotPointsAboveItsLabelAtTheFirstLessonIcon() throws Exception {
        Arrow arrow = IOSBookmarkTooltipAppearance.detect(observedScreenshot(), OBSERVED_LABEL, 414);
        Assert.assertEquals(Direction.UP, arrow.direction);
        Assert.assertTrue(Math.abs(370 - arrow.tip.x) <= 2);
        Assert.assertTrue(Math.abs(307 - arrow.tip.y) <= 2);
    }

    private static class Screen extends iOSBookmarksPageObject {
        final Arrow arrow;
        Screen(Arrow arrow) { super(null); this.arrow = arrow; }
        @Override protected Arrow tooltipArrow(Rectangle label) { return arrow; }
        String verify() {
            Map<String, Rectangle> rows = new HashMap<>(), icons = new HashMap<>();
            rows.put("Lesson", new Rectangle(16, 238, 71, 382));
            rows.put("Practice", new Rectangle(16, 349, 71, 382));
            icons.put("Lesson", new Rectangle(358, 262, 24, 24));
            icons.put("Practice", new Rectangle(358, 373, 24, 24));
            return assertTooltipPlacement(OBSERVED_LABEL, rows, icons);
        }
    }

    @Test public void labelCloserToPracticeCannotOverrideItsRenderedUpwardPointer() throws Exception {
        Arrow arrow = IOSBookmarkTooltipAppearance.detect(observedScreenshot(), OBSERVED_LABEL, 414);
        Assert.assertEquals("Lesson", new Screen(arrow).verify());
    }

    @Test(expected = AssertionError.class) public void pointerAtTheSecondIconFailsEvenWithTheSameLabelText() {
        new Screen(new Arrow(new Point(370, 418), Direction.UP)).verify();
    }

    @Test(expected = AssertionError.class) public void pointerOutsideTheIconColumnCannotPassOnVerticalProximity() {
        new Screen(new Arrow(new Point(250, 307), Direction.UP)).verify();
    }

    @Test(expected = AssertionError.class) public void oppositePointerDirectionCannotPassAtTheSameTip() {
        new Screen(new Arrow(new Point(370, 307), Direction.DOWN)).verify();
    }

    private byte[] rendered(Direction direction, boolean arrow, int scale) throws Exception {
        BufferedImage image = new BufferedImage(500 * scale, 500 * scale, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.scale(scale, scale); g.setColor(Color.WHITE); g.fillRect(0, 0, 500, 500);
        g.setColor(new Color(40, 51, 46)); g.fillRoundRect(200, 200, 160, 70, 16, 16);
        if (arrow) {
            Polygon triangle;
            switch (direction) {
                case UP: triangle = new Polygon(new int[]{300, 310, 320}, new int[]{201, 180, 201}, 3); break;
                case DOWN: triangle = new Polygon(new int[]{300, 310, 320}, new int[]{269, 290, 269}, 3); break;
                case LEFT: triangle = new Polygon(new int[]{201, 180, 201}, new int[]{225, 235, 245}, 3); break;
                default: triangle = new Polygon(new int[]{359, 380, 359}, new int[]{225, 235, 245}, 3); break;
            }
            g.fillPolygon(triangle);
        }
        g.setColor(Color.WHITE); g.fillRect(220, 224, 110, 4); g.fillRect(228, 238, 90, 4); g.dispose();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(); ImageIO.write(image, "png", bytes); return bytes.toByteArray();
    }

    @Test public void bothScreenshotScalesRetainEveryPointerDirection() throws Exception {
        Rectangle label = new Rectangle(210, 216, 35, 130);
        for (int scale : new int[]{1, 2}) for (Direction direction : Direction.values()) {
            Arrow arrow = IOSBookmarkTooltipAppearance.detect(rendered(direction, true, scale), label, 500);
            Assert.assertEquals(direction + " scale " + scale, direction, arrow.direction);
        }
    }

    @Test(expected = AssertionError.class) public void darkBoxWithoutAnArrowCannotCertifyPlacement() throws Exception {
        IOSBookmarkTooltipAppearance.detect(rendered(Direction.UP, false, 2), new Rectangle(210, 216, 35, 130), 500);
    }

    @Test(expected = AssertionError.class) public void tooltipLabelOutsideTheScreenshotFails() throws Exception {
        IOSBookmarkTooltipAppearance.detect(observedScreenshot(), new Rectangle(400, 900, 35, 130), 414);
    }

    @Test(expected = AssertionError.class) public void whitePageTextCannotMasqueradeAsTheTooltipBubble() throws Exception {
        IOSBookmarkTooltipAppearance.detect(observedScreenshot(), new Rectangle(140, 80, 20, 100), 414);
    }
}
