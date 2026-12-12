package it.codewithfil.festpro.printing;

/** Margins and type sizes that fit the width of the paper: a narrow roll gets tight margins and small text. */
public record PaperLayout(int marginMm, double fontPt, double titlePt, double wherePt) {

    public static PaperLayout of(PaperSpec paper) {
        int width = paper.widthMm();
        if (width <= 60) {
            return new PaperLayout(3, 7.5, 9, 15);
        }
        if (width <= 90) {
            return new PaperLayout(4, 8.5, 10.5, 18);
        }
        if (width <= 120) {
            return new PaperLayout(8, 9.5, 12, 22);
        }
        if (width <= 160) {
            return new PaperLayout(10, 10.5, 14, 26);
        }
        return new PaperLayout(15, 11.5, 16, 30);
    }
}
