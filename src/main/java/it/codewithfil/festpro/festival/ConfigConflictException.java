package it.codewithfil.festpro.festival;

/** Thrown by the configuration services; the message is a constant Italian sentence. */
public class ConfigConflictException extends RuntimeException {

    public ConfigConflictException(String message) {
        super(message);
    }
}
