package tests;

import org.junit.Assert;
import org.junit.Test;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.Rectangle;
import org.openqa.selenium.remote.RemoteWebDriver;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

/** OCR-only questions can advance while the WebView accessibility XML stays unchanged. */
public class AndroidQuestionnaireVisualProgressUnitTests {
    private Object reader(String... frames) throws Exception {
        AtomicInteger index = new AtomicInteger();
        Supplier<List<Map<String,Object>>> source = () -> {
            String text = frames[Math.min(index.getAndIncrement(), frames.length - 1)];
            if (text.isEmpty()) return Collections.emptyList();
            Map<String,Object> line = new LinkedHashMap<>();
            line.put("text",text);line.put("x",.3);line.put("y",.3);
            return Arrays.asList(line);
        };
        Class<?> type = Class.forName("lib.ui.android.AndroidQuestionnaireTextReader");
        Constructor<?> constructor = type.getDeclaredConstructor(RemoteWebDriver.class, Path.class, Supplier.class);
        constructor.setAccessible(true);
        return constructor.newInstance(null,null,source);
    }
    private Object call(Object reader,String name) throws Exception {
        Method method=reader.getClass().getDeclaredMethod(name);method.setAccessible(true);
        return method.invoke(reader);
    }
    @Test public void unchangedVisualQuestionDoesNotManufactureProgress() throws Exception {
        Object reader=reader("Do you have a regular partner?","Do you have a regular partner?");
        call(reader,"rememberQuestion");Assert.assertEquals(false,call(reader,"hasQuestionChanged"));
    }
    @Test public void ocrWhitespaceAndCaseNoiseDoNotManufactureProgress() throws Exception {
        Object reader=reader("How close  do you feel?"," HOW CLOSE\nDO YOU FEEL? ");
        call(reader,"rememberQuestion");Assert.assertEquals(false,call(reader,"hasQuestionChanged"));
    }
    @Test public void aNewVisibleQuestionCompletesTheProgressWait() throws Exception {
        Object reader=reader("How close do you feel?","How satisfied are you?");
        call(reader,"rememberQuestion");Assert.assertEquals(true,call(reader,"hasQuestionChanged"));
    }
    @Test public void anEmptyAnimationFrameDoesNotCompleteTheProgressWait() throws Exception {
        Object reader=reader("How close do you feel?","");
        call(reader,"rememberQuestion");Assert.assertEquals(false,call(reader,"hasQuestionChanged"));
    }
    @Test public void anUnseededReaderCannotDeclareProgress() throws Exception {
        Assert.assertEquals(false,call(reader("How satisfied are you?"),"hasQuestionChanged"));
    }
    @Test public void aPurchaseScreenStillCannotBeTappedByTheQuestionnaireReader() throws Exception {
        Assert.assertEquals(false,call(reader("Subscribe for $19.99"),"tapQuestionnaireAction"));
    }

    private Map<String,Object> line(String text,double x,double y) {
        Map<String,Object> line=new LinkedHashMap<>();
        line.put("text",text);line.put("x",x);line.put("y",y);return line;
    }
    @SafeVarargs private final String documentText(Map<String,Object>... lines) throws Exception {
        Class<?> type=Class.forName("lib.ui.android.AndroidQuestionnaireTextReader");
        Method clip=type.getDeclaredMethod("questionnaireLines",List.class,Rectangle.class,Dimension.class);
        clip.setAccessible(true);
        // Bounds from the failing Samsung WebView, including its nested duplicate.
        Object content=clip.invoke(null,Arrays.asList(lines),new Rectangle(0,80,2194,1080),new Dimension(1080,2400));
        Method text=type.getDeclaredMethod("questionText",List.class);text.setAccessible(true);
        return (String)text.invoke(null,content);
    }
    @Test public void observedBatteryCurrencyIsOutsideTheQuestionnaire() throws Exception {
        String question=documentText(line("*111126%£",.868,.0173),line("Start",.5,.059),
                line("How close do you",.5,.1502),line("currently feel to your",.5,.1867),line("partner?",.5,.2233));
        Assert.assertEquals("start how close do you currently feel to your partner?",question);
    }
    @Test public void systemClockChangesCannotCompleteQuestionnaireProgress() throws Exception {
        String before=documentText(line("8:38",.15,.017),line("How close do you feel?",.5,.2));
        String after=documentText(line("8:39",.15,.017),line("How close do you feel?",.5,.2));
        Object reader=reader(before,after);call(reader,"rememberQuestion");
        Assert.assertEquals(false,call(reader,"hasQuestionChanged"));
    }
    @Test public void realPricesInsideTheWebViewStillBlockQuestionnaireTaps() throws Exception {
        for (String price:new String[]{"£19.99","€21.99","$29.99"}) {
            String text=documentText(line("Continue",.5,.85),line(price,.5,.6));
            Assert.assertEquals(false,call(reader(text),"tapQuestionnaireAction"));
        }
    }
    @Test public void systemAndOffDocumentControlsCannotBecomeQuestionnaireAnswers() throws Exception {
        Assert.assertEquals("",documentText(line("Continue",.5,.98),line("Yes",1.1,.5),line("Next",-.1,.5)));
    }
}
