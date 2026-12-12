package it.codewithfil.festpro.printing;

import static org.assertj.core.api.Assertions.assertThat;

import it.codewithfil.festpro.festival.PaperFormat;
import org.junit.jupiter.api.Test;

class PaperLayoutTest {

    private static PaperSpec spec(PaperFormat format, Integer width, Integer height) {
        return PaperSpec.of(format, width, height);
    }

    @Test
    void formats_mapToSizes() {
        assertThat(spec(PaperFormat.ROLL_58, null, null)).isEqualTo(new PaperSpec(PaperFormat.ROLL_58, 58, null));
        assertThat(spec(PaperFormat.ROLL_80, null, null)).isEqualTo(new PaperSpec(PaperFormat.ROLL_80, 80, null));
        assertThat(spec(PaperFormat.A6, null, null)).isEqualTo(new PaperSpec(PaperFormat.A6, 105, 148));
        assertThat(spec(PaperFormat.A5, null, null)).isEqualTo(new PaperSpec(PaperFormat.A5, 148, 210));
        assertThat(spec(PaperFormat.A4, null, null)).isEqualTo(new PaperSpec(PaperFormat.A4, 210, 297));
    }

    @Test
    void custom_usesWidthAndOptionalHeight() {
        assertThat(spec(PaperFormat.CUSTOM, 100, null).heightMm()).isNull();
        assertThat(spec(PaperFormat.CUSTOM, 100, 200)).isEqualTo(new PaperSpec(PaperFormat.CUSTOM, 100, 200));
    }

    @Test
    void narrowRoll_hasSmallerMarginsAndTextThanA4() {
        var roll = PaperLayout.of(spec(PaperFormat.ROLL_58, null, null));
        var a4 = PaperLayout.of(spec(PaperFormat.A4, null, null));

        assertThat(roll.marginMm()).isLessThan(a4.marginMm());
        assertThat(roll.fontPt()).isLessThan(a4.fontPt());
        assertThat(roll.wherePt()).isGreaterThan(roll.fontPt());
    }
}
