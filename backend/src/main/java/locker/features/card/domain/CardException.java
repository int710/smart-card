package locker.features.card.domain;

public final class CardException extends RuntimeException {
    public final int status;
    public final String sw;
    public final Integer tries;

    public CardException(String message, int status, String sw, Integer tries) {
        super(message);
        this.status = status;
        this.sw = sw;
        this.tries = tries;
    }
}
