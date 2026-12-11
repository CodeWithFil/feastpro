package it.codewithfil.festpro.auth;

public class UserNotFoundException extends RuntimeException {

    public UserNotFoundException() {
        super("Utente non trovato.");
    }
}
