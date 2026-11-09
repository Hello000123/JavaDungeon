package edu.project.cardgame.exception;

/** A rejected player action; the battle loop shows the message and allows a retry. */
public final class InvalidActionException extends Exception {
    private static final long serialVersionUID = 1L;

    public InvalidActionException(String message) { super(message); }
}
