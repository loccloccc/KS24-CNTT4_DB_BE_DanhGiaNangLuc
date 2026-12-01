package vn.rikkei.cinemabox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Tạo dữ liệu riêng cho từng test để test không phụ thuộc vào data.sql mẫu
 * và không ảnh hưởng lẫn nhau.
 */
final class TestData {

    static final LocalDateTime START = LocalDateTime.of(2030, 1, 2, 20, 30, 0);

    private TestData() {
    }

    /** Tạo suất chiếu mới (dùng phim và phòng đầu tiên có trong CSDL), trả về id. */
    static long newShowtime(JdbcTemplate jdbc, long price, int seats) {
        jdbc.update("INSERT INTO showtimes (movie_id, room_id, start_time, price, available_seats) "
                        + "VALUES ((SELECT MIN(id) FROM movies), (SELECT MIN(id) FROM rooms), ?, ?, ?)",
                Timestamp.valueOf(START), price, seats);
        return jdbc.queryForObject("SELECT MAX(id) FROM showtimes", Long.class);
    }

    /** Tạo khách mới với email ngẫu nhiên, trả về id. */
    static long newCustomer(JdbcTemplate jdbc, String fullName, String memberLevel) {
        String email = "test-" + UUID.randomUUID() + "@example.com";
        jdbc.update("INSERT INTO customers (full_name, email, phone, member_level) VALUES (?, ?, NULL, ?)",
                fullName, email, memberLevel);
        return jdbc.queryForObject("SELECT id FROM customers WHERE email = ?", Long.class, email);
    }

    static int seatsOf(JdbcTemplate jdbc, long showtimeId) {
        return jdbc.queryForObject("SELECT available_seats FROM showtimes WHERE id = ?", Integer.class, showtimeId);
    }

    static long bookingCount(JdbcTemplate jdbc, long showtimeId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM bookings WHERE showtime_id = ?", Long.class, showtimeId);
    }

    static long confirmedQuantity(JdbcTemplate jdbc, long showtimeId) {
        return jdbc.queryForObject(
                "SELECT COALESCE(SUM(quantity), 0) FROM bookings WHERE showtime_id = ? AND status = 'CONFIRMED'",
                Long.class, showtimeId);
    }

    static long confirmedWithoutPaymentRef(JdbcTemplate jdbc, long showtimeId) {
        return jdbc.queryForObject(
                "SELECT COUNT(*) FROM bookings WHERE showtime_id = ? AND status = 'CONFIRMED' "
                        + "AND (payment_ref IS NULL OR payment_ref = '')",
                Long.class, showtimeId);
    }

    static String bookingBody(long customerId, long showtimeId, int quantity) {
        return "{\"customerId\":" + customerId + ",\"showtimeId\":" + showtimeId + ",\"quantity\":" + quantity + "}";
    }

    /** Body đặt vé thiếu customerId. */
    static String bookingBodyWithoutCustomer(long showtimeId, int quantity) {
        return "{\"showtimeId\":" + showtimeId + ",\"quantity\":" + quantity + "}";
    }

    /** JSON tạo khách; tham số null thì bỏ hẳn trường đó khỏi body. */
    static String customerBody(String fullName, String email, String phone, String memberLevel) {
        Map<String, Object> m = new LinkedHashMap<>();
        if (fullName != null) m.put("fullName", fullName);
        if (email != null) m.put("email", email);
        if (phone != null) m.put("phone", phone);
        if (memberLevel != null) m.put("memberLevel", memberLevel);
        try {
            return new ObjectMapper().writeValueAsString(m);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Nội dung cố tình không phải JSON. */
    static String notJson() {
        return "{ day khong phai json";
    }
}