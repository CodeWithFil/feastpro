package it.codewithfil.festpro.festival;

/** Thrown by the configuration services; the message is a constant Italian sentence. */
public class ConfigNotFoundException extends RuntimeException {

    public ConfigNotFoundException(String message) {
        super(message);
    }
}
