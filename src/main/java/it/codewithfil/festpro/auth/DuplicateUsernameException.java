package it.codewithfil.festpro.auth;

public class DuplicateUsernameException extends RuntimeException {

    public DuplicateUsernameException() {
        super("Nome utente già in uso.");
    }
}
