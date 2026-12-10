package it.geosolutions.geoserver.rest.decoder;

import it.geosolutions.geoserver.rest.decoder.utils.JDOMBuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.jdom2.Element;

/**
 * Parses the list of fonts available in GeoServer.
 */
public class RESTFontList {

  private final List<String> fonts;

  public static RESTFontList build(String response) {
    if (response == null) {
      return null;
    }

    Element elem = JDOMBuilder.buildElement(response);
    if (elem != null) {
      return new RESTFontList(elem);
    }
    return null;
  }

  protected RESTFontList(Element root) {
    List<String> fontNames = new ArrayList<>();
    Element fontsElement = root.getChild("fonts");
    if (fontsElement != null) {
      for (Element font : (List<Element>) fontsElement.getChildren("entry")) {
        String name = font.getTextTrim();
        if (!name.isEmpty()) {
          fontNames.add(name);
        }
      }
    }
    fonts = Collections.unmodifiableList(fontNames);
  }

  public List<String> getFonts() {
    return fonts;
  }
}
