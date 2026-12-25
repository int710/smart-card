package locker.features.card.application;

import locker.features.card.domain.CardIdCodec;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Cấp số tại PostgreSQL để các tiến trình cùng dùng một nguồn thứ tự. */
@Service
public class CardIdAllocator {
    public record ReservedId(String cardId, String chipId) {}

    private final JdbcTemplate db;

    public CardIdAllocator(JdbcTemplate db) {
        this.db = db;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public ReservedId reserve() {
        LocalDate day =
                db.queryForObject(
                        "SELECT (clock_timestamp() AT TIME ZONE 'Asia/Ho_Chi_Minh')::date",
                        (row, index) -> row.getDate(1).toLocalDate());
        if (day == null || day.getYear() < 1 || day.getYear() > 9999) {
            throw new IllegalStateException("Ngày cấp thẻ nằm ngoài định dạng yyyyMMdd.");
        }
        String date = day.format(DateTimeFormatter.BASIC_ISO_DATE);
        while (true) {
            Long serial = db.queryForObject("SELECT nextval('kiosk_card_serial')", Long.class);
            if (serial == null) throw new IllegalStateException("Không lấy được số thứ tự thẻ.");
            String id = "KIOSK" + date + String.format(Locale.ROOT, "%07d", serial);
            String chip = CardIdCodec.chipId(id);
            int inserted =
                    db.update(
                            """
                    INSERT INTO card_id_reservations(card_id,chip_id,date_key,serial_number)
                    VALUES (?,?,?,?) ON CONFLICT DO NOTHING
                    """,
                            id,
                            chip,
                            date,
                            serial);
            if (inserted == 1) return new ReservedId(id, chip);
        }
    }
}
