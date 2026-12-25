package locker.features.card.application;

import locker.features.card.persistence.entity.CardAccountEntity;

import java.util.LinkedHashMap;
import java.util.Map;

/** Last observed chip state, independent of the administrative lifecycle. */
public final class CardPinStatus {
    private CardPinStatus() {}

    public static Map<String, Object> view(CardAccountEntity card) {
        boolean known =
                card.getPinCheckedAt() != null
                        && card.getPinCreated() != null
                        && card.getPinTriesRemaining() != null;
        String status =
                !known
                        ? "UNKNOWN"
                        : !card.getPinCreated()
                                ? "NOT_CREATED"
                                : card.getPinTriesRemaining() == 0
                                        ? "BLOCKED"
                                        : Boolean.TRUE.equals(card.getPinChangeRequired())
                                                ? "CHANGE_REQUIRED"
                                                : "READY";
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("pinStatus", status);
        result.put("pinBlocked", known ? Boolean.valueOf("BLOCKED".equals(status)) : null);
        result.put("pinCreated", card.getPinCreated());
        result.put("pinChangeRequired", card.getPinChangeRequired());
        result.put("pinTriesRemaining", card.getPinTriesRemaining());
        result.put("pinCheckedAt", card.getPinCheckedAt());
        return result;
    }
}
