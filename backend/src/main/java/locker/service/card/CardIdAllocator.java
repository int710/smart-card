package locker.service.card;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

@Service
public class CardIdAllocator {
    public record ReservedId(String cardId,String chipId) {}
    private final JdbcTemplate db;
    public CardIdAllocator(JdbcTemplate db) { this.db=db; }

    /** PostgreSQL serializes concurrent increments. Commit reservations independently of card/PCSC failures. */
    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public ReservedId reserve() {
        LocalDate day=db.queryForObject("SELECT (clock_timestamp() AT TIME ZONE 'Asia/Ho_Chi_Minh')::date",(r,n)->r.getDate(1).toLocalDate());
        if(day==null || day.getYear()<2000 || day.getYear()>2099)
            throw new IllegalArgumentException("Định dạng yyMMdd chỉ cấp mới trong giai đoạn 2000–2099; không quay vòng năm để tránh trùng mã.");
        String date=day.format(DateTimeFormatter.ofPattern("yyMMdd",Locale.ROOT));
        while(true) {
            var numbers=db.query("INSERT INTO card_id_counters(date_key,last_value) VALUES (?,1) ON CONFLICT(date_key) DO UPDATE SET last_value=card_id_counters.last_value+1 WHERE card_id_counters.last_value<9999999 RETURNING last_value",(r,n)->r.getInt(1),date);
            if(numbers.isEmpty()) throw new IllegalArgumentException("Đã hết dải 9.999.999 mã thẻ cho ngày "+date+". Không cấp mã trùng; vui lòng liên hệ quản trị hệ thống.");
            int serial=numbers.get(0);
            String id="KOS"+date+String.format(Locale.ROOT,"%07d",serial);
            String chip=CardIdCodec.chipId(id);
            int inserted=db.update("INSERT INTO card_id_reservations(card_id,chip_id,date_key,serial_number) VALUES (?,?,?,?) ON CONFLICT DO NOTHING",id,chip,date,serial);
            if(inserted==1) return new ReservedId(id,chip);
            // A legacy ID/chip occupies this slot. Consume the number and reserve the next slot.
        }
    }
}
