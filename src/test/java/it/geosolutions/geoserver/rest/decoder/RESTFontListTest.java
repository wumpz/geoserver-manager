package it.geosolutions.geoserver.rest.decoder;

import it.geosolutions.geoserver.rest.decoder.RESTFontList;

import java.util.Arrays;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class RESTFontListTest {

  @Test
  public void testBuildReturnsFontNamesFromFontsXml() {
    String response = "<root>"
            + "<fonts>"
            + "<entry>Calibri Light Italic</entry>"
            + "<entry>Microsoft PhagsPa Bold</entry>"
            + "<entry>Lucida Sans Typewriter Oblique</entry>"
            + "<entry>ChaparralPro-Regular</entry>"
            + "<entry>Californian FB Italic</entry>"
            + "</fonts>"
            + "</root>";

    RESTFontList fonts = RESTFontList.build(response);

    assertEquals(Arrays.asList("Calibri Light Italic", "Microsoft PhagsPa Bold",
            "Lucida Sans Typewriter Oblique", "ChaparralPro-Regular", "Californian FB Italic"),
            fonts.getFonts());
  }
}
