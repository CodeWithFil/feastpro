package it.codewithfil.festpro.printing;

import it.codewithfil.festpro.festival.Festival;
import it.codewithfil.festpro.festival.PaperFormat;

/** Page size in millimetres. A null height means the page is as tall as its content. */
public record PaperSpec(PaperFormat format, int widthMm, Integer heightMm) {

    public static PaperSpec of(Festival festival) {
        return of(festival.getPaperFormat(), festival.getPaperWidthMm(), festival.getPaperHeightMm());
    }

    /** Width and height only count for CUSTOM; every other format has its own size. */
    public static PaperSpec of(PaperFormat format, Integer widthMm, Integer heightMm) {
        return switch (format) {
            case ROLL_58 -> new PaperSpec(format, 58, null);
            case ROLL_80 -> new PaperSpec(format, 80, null);
            case A6 -> new PaperSpec(format, 105, 148);
            case A5 -> new PaperSpec(format, 148, 210);
            case A4 -> new PaperSpec(format, 210, 297);
            case CUSTOM -> new PaperSpec(format, widthMm, heightMm);
        };
    }
}
