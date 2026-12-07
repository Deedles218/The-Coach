package lib.ui.ios;

import org.junit.Assert;
import org.openqa.selenium.Point;
import org.openqa.selenium.Rectangle;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Observes the rendered dark tooltip and its pointer; the accessibility label excludes the arrow. */
public final class IOSBookmarkTooltipAppearance {
    private IOSBookmarkTooltipAppearance() { }
    public enum Direction { UP, DOWN, LEFT, RIGHT }
    public static final class Arrow {
        public final Point tip;
        public final Direction direction;
        public Arrow(Point tip, Direction direction) { this.tip = tip; this.direction = direction; }
        @Override public String toString() { return direction + " " + tip; }
    }

    public static Arrow detect(byte[] png, Rectangle label, int screenWidth) {
        final BufferedImage image;
        try { image = ImageIO.read(new ByteArrayInputStream(png)); }
        catch (IOException failure) { throw new AssertionError("Cannot decode the bookmark tooltip screenshot", failure); }
        Assert.assertNotNull("Bookmark tooltip screenshot is not an image", image);
        Assert.assertTrue("Tooltip label and logical screen must have positive dimensions",
                screenWidth > 0 && label.width > 0 && label.height > 0);
        double scale = image.getWidth() / (double) screenWidth;
        int lx = (int) Math.round(label.x * scale), ly = (int) Math.round(label.y * scale);
        int lw = (int) Math.round(label.width * scale), lh = (int) Math.round(label.height * scale);
        Assert.assertTrue("Tooltip label is outside its screenshot", lx >= 0 && ly >= 0
                && lx + lw <= image.getWidth() && ly + lh <= image.getHeight());

        Map<Integer, Integer> colors = new HashMap<>();
        for (int y = ly; y < ly + lh; y++) for (int x = lx; x < lx + lw; x++) {
            int rgb = image.getRGB(x, y) & 0xFFFFFF;
            colors.put(rgb, colors.getOrDefault(rgb, 0) + 1);
        }
        int fill = colors.entrySet().stream().max(Map.Entry.comparingByValue()).get().getKey();
        Assert.assertTrue("Tooltip label does not lie on the reviewed dark tooltip background",
                ((fill >> 16) & 255) < 128 && ((fill >> 8) & 255) < 128 && (fill & 255) < 128
                        && colors.get(fill) >= lw * lh / 4);
        int seedX = -1, seedY = -1;
        for (int y = ly; y < ly + lh && seedX < 0; y++) for (int x = lx; x < lx + lw; x++) {
            if ((image.getRGB(x, y) & 0xFFFFFF) == fill) { seedX = x; seedY = y; break; }
        }
        int left = Math.max(0, lx - lw), right = Math.min(image.getWidth(), lx + 2 * lw);
        int top = Math.max(0, ly - 2 * lh), bottom = Math.min(image.getHeight(), ly + 3 * lh);
        int width = right - left, height = bottom - top;
        boolean[] visited = new boolean[width * height];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        int seed = (seedY - top) * width + seedX - left;
        queue.add(seed); visited[seed] = true;
        int[] rowMin = new int[height], rowMax = new int[height], colMin = new int[width], colMax = new int[width];
        java.util.Arrays.fill(rowMin, Integer.MAX_VALUE); java.util.Arrays.fill(rowMax, -1);
        java.util.Arrays.fill(colMin, Integer.MAX_VALUE); java.util.Arrays.fill(colMax, -1);
        int count = 0, minX = right, maxX = left, minY = bottom, maxY = top;
        while (!queue.isEmpty()) {
            int value = queue.removeFirst(), x = left + value % width, y = top + value / width;
            if (!near(image.getRGB(x, y), fill)) continue;
            count++; minX = Math.min(minX, x); maxX = Math.max(maxX, x); minY = Math.min(minY, y); maxY = Math.max(maxY, y);
            rowMin[y - top] = Math.min(rowMin[y - top], x); rowMax[y - top] = Math.max(rowMax[y - top], x);
            colMin[x - left] = Math.min(colMin[x - left], y); colMax[x - left] = Math.max(colMax[x - left], y);
            for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
                int nx = x + dx, ny = y + dy;
                if (nx < left || nx >= right || ny < top || ny >= bottom) continue;
                int next = (ny - top) * width + nx - left;
                if (!visited[next]) { visited[next] = true; queue.add(next); }
            }
        }
        Assert.assertTrue("Rendered tooltip background is missing, clipped or connected to unrelated content",
                count >= lw * lh / 2 && minX > left && maxX < right - 1 && minY > top && maxY < bottom - 1
                        && minX <= lx && maxX >= lx + lw - 1 && minY <= ly && maxY >= ly + lh - 1);
        int widest = 0, tallest = 0;
        for (int n = 0; n < height; n++) if (rowMax[n] >= 0) widest = Math.max(widest, rowMax[n] - rowMin[n] + 1);
        for (int n = 0; n < width; n++) if (colMax[n] >= 0) tallest = Math.max(tallest, colMax[n] - colMin[n] + 1);
        int bodyTop = bottom, bodyBottom = top, bodyLeft = right, bodyRight = left;
        for (int n = 0; n < height; n++) if (rowMax[n] - rowMin[n] + 1 >= widest * .75) {
            bodyTop = Math.min(bodyTop, top + n); bodyBottom = Math.max(bodyBottom, top + n);
        }
        for (int n = 0; n < width; n++) if (colMax[n] - colMin[n] + 1 >= tallest * .75) {
            bodyLeft = Math.min(bodyLeft, left + n); bodyRight = Math.max(bodyRight, left + n);
        }
        int minimumArrow = Math.max(4, (int) Math.round(lh * .15));
        List<Arrow> arrows = new ArrayList<>();
        // A rounded body corner is broad at its extreme; a pointer ends in a narrow tip.
        if (bodyTop - minY >= minimumArrow && rowMax[minY - top] - rowMin[minY - top] + 1 <= widest * .25)
            arrows.add(new Arrow(point((rowMin[minY - top] + rowMax[minY - top]) / 2.0, minY, scale), Direction.UP));
        if (maxY - bodyBottom >= minimumArrow && rowMax[maxY - top] - rowMin[maxY - top] + 1 <= widest * .25)
            arrows.add(new Arrow(point((rowMin[maxY - top] + rowMax[maxY - top]) / 2.0, maxY, scale), Direction.DOWN));
        if (bodyLeft - minX >= minimumArrow && colMax[minX - left] - colMin[minX - left] + 1 <= tallest * .25)
            arrows.add(new Arrow(point(minX, (colMin[minX - left] + colMax[minX - left]) / 2.0, scale), Direction.LEFT));
        if (maxX - bodyRight >= minimumArrow && colMax[maxX - left] - colMin[maxX - left] + 1 <= tallest * .25)
            arrows.add(new Arrow(point(maxX, (colMin[maxX - left] + colMax[maxX - left]) / 2.0, scale), Direction.RIGHT));
        Assert.assertEquals("The rendered bookmark tooltip has no unambiguous pointer: " + arrows, 1, arrows.size());
        return arrows.get(0);
    }

    private static Point point(double x, double y, double scale) { return new Point((int) Math.round(x / scale), (int) Math.round(y / scale)); }
    private static boolean near(int color, int fill) {
        return Math.abs(((color >> 16) & 255) - ((fill >> 16) & 255)) <= 12
                && Math.abs(((color >> 8) & 255) - ((fill >> 8) & 255)) <= 12
                && Math.abs((color & 255) - (fill & 255)) <= 12;
    }
}
