package it.codewithfil.festpro.printing;

/** Turns a bill into a printable document. The v1 implementation makes a PDF; a physical printer would be another one. */
public interface BillRenderer {

    /** Renders the document. Throws {@link PdfException} when it cannot; it never has side effects. */
    byte[] render(BillDocument document);
}
