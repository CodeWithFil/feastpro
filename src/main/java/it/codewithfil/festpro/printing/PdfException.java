package it.codewithfil.festpro.printing;

/** The PDF could not be generated. The bill is not touched by generation, so it stays as it was. */
public class PdfException extends RuntimeException {

    public PdfException(String message, Throwable cause) {
        super(message, cause);
    }
}
