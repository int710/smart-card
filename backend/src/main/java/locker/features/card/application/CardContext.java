package locker.features.card.application;

import java.util.ArrayList;
import java.util.List;

/** Trace của một yêu cầu; dữ liệu nhạy cảm được che tại biên APDU. */
public final class CardContext {
    public record ApduLog(String label, String cmd, String rsp, String sw) {}

    public final List<ApduLog> log = new ArrayList<>();
}
