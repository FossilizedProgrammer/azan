package ir.azan.nativeapp;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Search normalisation for the bundled city/village index. */
public class CitiesTest {

    @Test
    public void normalizesArabicLettersAndZwnj() {
        assertEquals("خرم اباد", Cities.normalize("خرم‌آباد"));
        assertEquals("کرمانشاه", Cities.normalize("كرمانشاه"));
    }

    @Test
    public void stripsParenthesesAndPunctuation() {
        assertEquals("چشمه گز", Cities.normalize("]چشمه گز"));
        assertEquals("1ده عبدالله شمس الدینی سنجدو",
                Cities.normalize("(1ده عبدالله شمس الدینی)سنجدو"));
        assertEquals("باتمانقلنج علیا باش باتمانقلنج",
                Cities.normalize("/باتمانقلنج علیا/باش باتمانقلنج"));
    }

    @Test
    public void keepsPlainNames() {
        assertEquals("بجنورد", Cities.normalize("بجنورد"));
        assertEquals("تهران", Cities.normalize("  تهران  "));
    }
}
