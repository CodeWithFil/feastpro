package it.codewithfil.festpro.auth;

public class SelfDisableException extends RuntimeException {

    public SelfDisableException() {
        super("Non puoi disattivare il tuo stesso utente.");
    }
}
