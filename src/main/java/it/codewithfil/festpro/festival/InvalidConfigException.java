package it.codewithfil.festpro.festival;

/** Thrown by the configuration services; the message is a constant Italian sentence. */
public class InvalidConfigException extends RuntimeException {

    public InvalidConfigException(String message) {
        super(message);
    }
}
