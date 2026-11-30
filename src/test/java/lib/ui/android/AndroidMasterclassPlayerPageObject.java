package lib.ui.android;

import lib.ui.MainPageObject;
import org.junit.Assert;
import org.openqa.selenium.By;
import org.openqa.selenium.Rectangle;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.remote.RemoteWebElement;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/** User interactions with the course's HTML5 player; JavaScript only reads media state. */
public final class AndroidMasterclassPlayerPageObject extends MainPageObject {
    private final String url;
    private final By webView = By.xpath("//android.webkit.WebView[not(ancestor::android.webkit.WebView) and @package='"
            + lib.Platform.getInstance().getAndroidAppPackage() + "']");
    private String context;
    private String window;
    private static final String STATE = "const v=document.querySelector('#lessonVideo');"
            + "if(!v)throw new Error('Reviewed lesson video is absent');const r=v.getBoundingClientRect();"
            + "return {active:v.classList.contains('fs-active')&&getComputedStyle(v).opacity!=='0',"
            + "paused:v.paused,position:v.currentTime,duration:Number.isFinite(v.duration)?v.duration:null,"
            + "error:v.error?v.error.code:null,x:r.x,y:r.y,width:r.width,height:r.height,"
            + "viewportWidth:innerWidth,viewportHeight:innerHeight};";

    public AndroidMasterclassPlayerPageObject(RemoteWebDriver driver, String url) {
        super(driver); this.url = url;
    }

    private Map<?, ?> state() {
        return withPlayerDocument(() -> {
            Object value = driver.executeScript(STATE);
            Assert.assertTrue("The media state is unavailable", value instanceof Map);
            Map<?, ?> state = (Map<?, ?>) value;
            Assert.assertNull("The lesson video reported a media error", state.get("error"));
            return state;
        });
    }

    private <T> T withPlayerDocument(java.util.function.Supplier<T> action) {
        io.appium.java_client.android.AndroidDriver android =
                (io.appium.java_client.android.AndroidDriver) driver;
        if (context == null) {
            return new AndroidWebViewPageObject(driver).withAttachedDocument(url, () -> {
                context = android.getContext();
                window = driver.getWindowHandle();
                return action.get();
            });
        }
        // The initial bind proved app ownership, attachment and exact destination.
        // Reuse that same window, while checking its current native surface and document.
        String original = android.getContext();
        try {
            if (!"NATIVE_APP".equals(original)) android.context("NATIVE_APP");
            java.util.List<WebElement> views = driver.findElements(webView);
            Assert.assertEquals("The bound course needs its one owned WebView", 1, views.size());
            Assert.assertTrue("The bound course WebView is hidden", views.get(0).isDisplayed());
            android.context(context);
            driver.switchTo().window(window);
            Assert.assertTrue("The bound course changed destination",
                    AndroidWebViewPageObject.sameDestination(driver.getCurrentUrl(), url));
            Assert.assertEquals("The bound course document is no longer visible", Boolean.TRUE,
                    driver.executeScript("return document.readyState==='complete' && document.visibilityState==='visible' && !!document.body;"));
            return action.get();
        } finally { android.context(original); }
    }

    public void start() {
        context = null; window = null;
        withPlayerDocument(() -> {
            java.util.List<WebElement> cards = driver.findElements(By.cssSelector(".video-card"));
            Assert.assertEquals("Use the one current lesson video card", 1, cards.size());
            Assert.assertTrue("The current lesson video card is hidden", cards.get(0).isDisplayed());
            cards.get(0).click();
            return null;
        });
        createWait(20).withMessage("The lesson video did not start from its card")
                .until(d -> Boolean.TRUE.equals(state().get("active")));
    }

    public int positionSeconds() {
        return (int) Math.floor(number(state(), "position"));
    }

    public void assertSafeRemainingTime() {
        Map<?, ?> media = state();
        Assert.assertTrue("Playback fixture needs at least 120 seconds remaining",
                number(media, "duration") - number(media, "position") >= 120);
    }

    private static double number(Map<?, ?> state, String key) {
        Object value = state.get(key);
        Assert.assertTrue("Missing finite media field: " + key, value instanceof Number
                && Double.isFinite(((Number) value).doubleValue()));
        return ((Number) value).doubleValue();
    }

    /** Convert reviewed CSS video geometry to a gesture inside the native WebView. */
    public static Rectangle videoBounds(Rectangle view, Map<?, ?> state) {
        double viewportWidth = number(state, "viewportWidth"), viewportHeight = number(state, "viewportHeight");
        double x = number(state, "x"), y = number(state, "y");
        double width = number(state, "width"), height = number(state, "height");
        Assert.assertTrue("Video geometry must fit the visible WebView", view.width > 0 && view.height > 0
                && viewportWidth > 0 && viewportHeight > 0 && x >= 0 && y >= 0 && width > 0 && height > 0
                && x + width <= viewportWidth + 1 && y + height <= viewportHeight + 1);
        return new Rectangle(view.x + (int) Math.round(x * view.width / viewportWidth),
                view.y + (int) Math.round(y * view.height / viewportHeight),
                (int) Math.round(height * view.height / viewportHeight),
                (int) Math.round(width * view.width / viewportWidth));
    }

    private Rectangle bounds() {
        java.util.List<WebElement> views = driver.findElements(webView);
        Assert.assertEquals("Expected the course's single native WebView", 1, views.size());
        return videoBounds(views.get(0).getRect(), state());
    }

    public void tap(String name) {
        if ("Close".equals(name)) { closeIfActive(); return; }
        if ("Go Forward 10 Seconds".equals(name)) {
            Map<?, ?> before = state();
            Assert.assertTrue("Forward must retain the paused state", Boolean.TRUE.equals(before.get("paused")));
            double position = number(before, "position");
            Rectangle video = bounds();
            visibleControl("Play"); // Reveals controls even when this WebView omits UA controls from AX.
            Map<String, Object> gesture = new HashMap<>();
            gesture.put("x", video.x + video.width * 3 / 4);
            gesture.put("y", video.y + video.height / 3);
            driver.executeScript("mobile: doubleClickGesture", gesture);
            createWait(10).withMessage("The actual video double tap did not seek exactly +10 seconds while paused")
                    .until(d -> {
                        Map<?, ?> after = state();
                        return Boolean.TRUE.equals(after.get("paused"))
                                && Math.abs(number(after, "position") - position - 10) < 0.25;
                    });
            return;
        }
        Assert.assertTrue("Unknown Android video control: " + name, "Play".equals(name) || "Pause".equals(name));
        boolean playing = "Pause".equals(name);
        Assert.assertEquals("Unexpected state before " + name, !playing, state().get("paused"));
        WebElement target = visibleControl(name);
        if (target != null) {
            driver.executeScript("mobile: clickGesture", Collections.singletonMap("elementId", ((RemoteWebElement) target).getId()));
        } else {
            Rectangle video = bounds();
            for (int attempt = 0; attempt < 2; attempt++) {
                if (Boolean.valueOf(playing).equals(state().get("paused"))) return;
                Map<String, Object> gesture = new HashMap<>();
                gesture.put("x", video.x + video.width / 2);
                gesture.put("y", video.y + video.height / 2);
                driver.executeScript("mobile: clickGesture", gesture);
                try {
                    createWait(2).until(d -> Boolean.valueOf(playing).equals(state().get("paused")));
                    return;
                } catch (org.openqa.selenium.TimeoutException notYetToggled) {
                    // The first actual center tap may expose the overlay without toggling it.
                }
            }
        }
        createWait(10).withMessage("The video control did not change playback: " + name)
                .until(d -> Boolean.valueOf(playing).equals(state().get("paused")));
    }

    private WebElement visibleControl(String name) {
        By control = By.xpath("//android.webkit.WebView//*[@content-desc='" + name.toLowerCase(java.util.Locale.ROOT) + "']");
        if (driver.findElements(control).stream().noneMatch(WebElement::isDisplayed)) {
            Rectangle video = bounds();
            Map<String, Object> gesture = new HashMap<>();
            gesture.put("x", video.x + video.width / 2);
            gesture.put("y", video.y + video.height / 3);
            driver.executeScript("mobile: clickGesture", gesture);
        }
        try {
            return createWait(1).until(d -> driver.findElements(control).stream()
                    .filter(WebElement::isDisplayed).findFirst().orElse(null));
        } catch (org.openqa.selenium.TimeoutException noAccessibleUaControls) {
            return null;
        }
    }

    public void closeIfActive() {
        if (driver.findElements(webView).isEmpty()) return;
        if (!Boolean.TRUE.equals(state().get("active"))) return;
        driver.navigate().back();
        createWait(10).withMessage("Android Back did not close the lesson player").until(d ->
                driver.findElements(webView).isEmpty()
                        || !Boolean.TRUE.equals(state().get("active")));
    }
}
