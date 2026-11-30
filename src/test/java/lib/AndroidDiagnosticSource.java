package lib;

import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.StringReader;
import java.io.StringWriter;

/** Multi-window UIA source must not export unrelated notifications from System UI. */
public final class AndroidDiagnosticSource {
    private AndroidDiagnosticSource() { }

    public static String sanitizeSystemWindows(String source) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setExpandEntityReferences(false);
            javax.xml.parsers.DocumentBuilder builder = factory.newDocumentBuilder();
            builder.setErrorHandler(new org.xml.sax.helpers.DefaultHandler());
            org.w3c.dom.Document document = builder.parse(new InputSource(new StringReader(source)));
            prune(document.getDocumentElement());
            javax.xml.transform.Transformer transformer = TransformerFactory.newInstance().newTransformer();
            transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "yes");
            StringWriter out = new StringWriter();
            transformer.transform(new DOMSource(document), new StreamResult(out));
            return out.toString();
        } catch (Exception malformed) {
            return "<hierarchy unavailable=\"Android diagnostic XML could not be sanitized\"/>";
        }
    }

    private static void prune(Element parent) {
        for (int index = parent.getChildNodes().getLength() - 1; index >= 0; index--) {
            Node child = parent.getChildNodes().item(index);
            if (!(child instanceof Element)) continue;
            Element element = (Element) child;
            if ("com.android.systemui".equals(element.getAttribute("package")) && !immersiveDialog(element)) {
                parent.removeChild(element);
            } else {
                if ("com.android.systemui".equals(element.getAttribute("package")) && !immersiveControl(element)) {
                    element.removeAttribute("text"); element.removeAttribute("content-desc");
                }
                prune(element);
            }
        }
    }

    private static boolean immersiveControl(Element element) {
        String id = element.getAttribute("resource-id");
        return id.startsWith("com.android.systemui:id/immersive_cling_")
                || "com.android.systemui:id/ok".equals(id);
    }

    private static boolean immersiveDialog(Element element) {
        if (immersiveControl(element)) return true;
        for (int n = 0; n < element.getChildNodes().getLength(); n++) {
            Node child = element.getChildNodes().item(n);
            if (child instanceof Element && immersiveDialog((Element) child)) return true;
        }
        return false;
    }
}
