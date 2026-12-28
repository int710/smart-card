package locker.shared.api;

import locker.features.card.application.CardContext;
import locker.features.card.application.SmartCardService;
import locker.features.card.domain.CardException;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

/** Bọc kết quả thành {ok, ..., apdu:[...]} hoặc {ok:false, error, sw, tries, apdu}. */
@Component
public class ApiResponseService {
    private final SmartCardService card;

    public ApiResponseService(SmartCardService card) {
        this.card = card;
    }

    public ResponseEntity<Map<String, Object>> run(
            boolean needCard, Function<CardContext, Map<String, Object>> fn) {
        CardContext ctx = new CardContext();
        Map<String, Object> body = new LinkedHashMap<>();
        try {
            if (needCard && !card.isConnected())
                throw new CardException(
                        "Chưa có thẻ kết nối. Đặt thẻ vào đầu đọc và bấm Quẹt thẻ tại trạm.",
                        409,
                        null,
                        null);
            body.put("ok", true);
            synchronized (card) {
                if (needCard) card.ensureCard(ctx);
                body.putAll(fn.apply(ctx));
                if (needCard) body.putAll(card.connectionSnapshot());
            }
            body.put("apdu", ctx.log);
            body.put("timing", ctx.timings());
            return ResponseEntity.ok(body);
        } catch (CardException e) {
            return fail(body, ctx, e.status, e.getMessage(), e.sw, e.tries);
        } catch (IllegalArgumentException e) {
            return fail(body, ctx, 400, e.getMessage(), null, null);
        } catch (SecurityException e) {
            return fail(body, ctx, 403, e.getMessage(), null, null);
        } catch (Exception e) {
            return fail(
                    body,
                    ctx,
                    500,
                    "Không thể hoàn tất thao tác. Hãy kiểm tra kết nối và thử lại.",
                    null,
                    null);
        }
    }

    private ResponseEntity<Map<String, Object>> fail(
            Map<String, Object> body,
            CardContext ctx,
            int status,
            String msg,
            String sw,
            Integer tries) {
        body.clear();
        body.put("ok", false);
        body.put("error", msg);
        body.put("sw", sw);
        body.put("tries", tries);
        body.put("apdu", ctx.log);
        body.put("timing", ctx.timings());
        return ResponseEntity.status(status).body(body);
    }
}
