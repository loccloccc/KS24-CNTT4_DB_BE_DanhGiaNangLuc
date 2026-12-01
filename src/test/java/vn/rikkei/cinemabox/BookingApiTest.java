package vn.rikkei.cinemabox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Test API vé: đặt vé, các tình huống lỗi, hoàn tác khi thanh toán bị từ chối, xem chi tiết, huỷ vé. */
@SpringBootTest
@AutoConfigureMockMvc
class BookingApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    private long postBooking(long customerId, long showtimeId, int quantity) throws Exception {
        String body = mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(TestData.bookingBody(customerId, showtimeId, quantity)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    @Test
    void datVeThanhCongTruGhe() throws Exception {
        long customer = TestData.newCustomer(jdbc, "Khach Thuong", "STANDARD");
        long showtime = TestData.newShowtime(jdbc, 80000, 10);

        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(TestData.bookingBody(customer, showtime, 2)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customerId").value(customer))
                .andExpect(jsonPath("$.showtimeId").value(showtime))
                .andExpect(jsonPath("$.quantity").value(2))
                .andExpect(jsonPath("$.totalAmount").value(160000))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.paymentRef").value(org.hamcrest.Matchers.startsWith("PAY-")));

        assertThat(TestData.seatsOf(jdbc, showtime)).isEqualTo(8);
        assertThat(TestData.confirmedWithoutPaymentRef(jdbc, showtime)).isZero();
    }

    @Test
    void khachGoldGiam15PhanTramLamTronXuong() throws Exception {
        long customer = TestData.newCustomer(jdbc, "Khach Gold", "GOLD");
        long showtime = TestData.newShowtime(jdbc, 33333, 10);

        // 33333 x 3 = 99999; giảm 15% = 84999,15 -> làm tròn xuống 84999
        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(TestData.bookingBody(customer, showtime, 3)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalAmount").value(84999));
    }

    @Test
    void duLieuSaiTraVeValidationFailed() throws Exception {
        long customer = TestData.newCustomer(jdbc, "Khach", "STANDARD");
        long showtime = TestData.newShowtime(jdbc, 80000, 10);

        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(TestData.bookingBody(customer, showtime, 0)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details[?(@.field=='quantity')]").isNotEmpty());

        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(TestData.bookingBody(customer, showtime, 9)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));

        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(TestData.bookingBodyWithoutCustomer(showtime, 1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details[?(@.field=='customerId')]").isNotEmpty());

        assertThat(TestData.seatsOf(jdbc, showtime)).isEqualTo(10);
        assertThat(TestData.bookingCount(jdbc, showtime)).isZero();
    }

    @Test
    void khachHoacSuatChieuKhongTonTaiTra404() throws Exception {
        long customer = TestData.newCustomer(jdbc, "Khach", "STANDARD");
        long showtime = TestData.newShowtime(jdbc, 80000, 10);

        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(TestData.bookingBody(999999, showtime, 1)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));

        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(TestData.bookingBody(customer, 999999, 1)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));

        assertThat(TestData.seatsOf(jdbc, showtime)).isEqualTo(10);
    }

    @Test
    void khongDuGheTra409VaKhongDoiDuLieu() throws Exception {
        long customer = TestData.newCustomer(jdbc, "Khach", "STANDARD");
        long showtime = TestData.newShowtime(jdbc, 80000, 3);

        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(TestData.bookingBody(customer, showtime, 4)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("NOT_ENOUGH_SEATS"));

        assertThat(TestData.seatsOf(jdbc, showtime)).isEqualTo(3);
        assertThat(TestData.bookingCount(jdbc, showtime)).isZero();
    }

    @Test
    void datDungSoGheConLaiThiDuocVaVeSauHetGhe() throws Exception {
        long customer = TestData.newCustomer(jdbc, "Khach", "STANDARD");
        long showtime = TestData.newShowtime(jdbc, 80000, 3);

        postBooking(customer, showtime, 3);
        assertThat(TestData.seatsOf(jdbc, showtime)).isZero();

        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(TestData.bookingBody(customer, showtime, 1)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("NOT_ENOUGH_SEATS"));
        assertThat(TestData.seatsOf(jdbc, showtime)).isZero();
    }

    /** Test bắt buộc: thanh toán bị từ chối thì dữ liệu được hoàn tác. */
    @Test
    void thanhToanBiTuChoiThiHoanTacDuLieu() throws Exception {
        long customer = TestData.newCustomer(jdbc, "Khach", "STANDARD");
        // 250.000 x 5 = 1.250.000 > hạn mức 1.000.000 của FakePaymentGateway -> bị từ chối
        long showtime = TestData.newShowtime(jdbc, 250000, 40);

        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(TestData.bookingBody(customer, showtime, 5)))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.status").value(402))
                .andExpect(jsonPath("$.error").value("PAYMENT_FAILED"));

        assertThat(TestData.seatsOf(jdbc, showtime)).isEqualTo(40);
        assertThat(TestData.bookingCount(jdbc, showtime)).isZero();
        assertThat(TestData.confirmedQuantity(jdbc, showtime)).isZero();
    }

    @Test
    void xemChiTietVeDung7TruongVaDinhDangGio() throws Exception {
        long customer = TestData.newCustomer(jdbc, "Nguyen Van Test", "STANDARD");
        long showtime = TestData.newShowtime(jdbc, 90000, 10);
        long booking = postBooking(customer, showtime, 2);
        String title = jdbc.queryForObject(
                "SELECT title FROM movies WHERE id = (SELECT MIN(id) FROM movies)", String.class);

        String json = mvc.perform(get("/api/bookings/" + booking))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(booking))
                .andExpect(jsonPath("$.customerName").value("Nguyen Van Test"))
                .andExpect(jsonPath("$.movieTitle").value(title))
                .andExpect(jsonPath("$.startTime").value("2030-01-02T20:30:00"))
                .andExpect(jsonPath("$.quantity").value(2))
                .andExpect(jsonPath("$.totalAmount").value(180000))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andReturn().getResponse().getContentAsString();

        java.util.Map<String, Object> fields = JsonPath.read(json, "$");
        assertThat(fields.keySet()).containsExactlyInAnyOrder(
                "id", "customerName", "movieTitle", "startTime", "quantity", "totalAmount", "status");
    }

    @Test
    void veDaHuyVanXemDuocVaIdKhongTonTaiTra404() throws Exception {
        long customer = TestData.newCustomer(jdbc, "Khach", "STANDARD");
        long showtime = TestData.newShowtime(jdbc, 90000, 10);
        long booking = postBooking(customer, showtime, 1);

        mvc.perform(post("/api/bookings/" + booking + "/cancel")).andExpect(status().isOk());

        mvc.perform(get("/api/bookings/" + booking))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        mvc.perform(get("/api/bookings/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("NOT_FOUND"))
                .andExpect(jsonPath("$.path").value("/api/bookings/999999"));
    }

    @Test
    void huyVeTraGheVaChiHuyDuocMotLan() throws Exception {
        long customer = TestData.newCustomer(jdbc, "Khach", "STANDARD");
        long showtime = TestData.newShowtime(jdbc, 90000, 10);
        long booking = postBooking(customer, showtime, 4);
        assertThat(TestData.seatsOf(jdbc, showtime)).isEqualTo(6);

        mvc.perform(post("/api/bookings/" + booking + "/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(booking))
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.quantity").value(4));
        assertThat(TestData.seatsOf(jdbc, showtime)).isEqualTo(10);

        mvc.perform(post("/api/bookings/" + booking + "/cancel"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("INVALID_STATE"));
        assertThat(TestData.seatsOf(jdbc, showtime)).isEqualTo(10);

        mvc.perform(post("/api/bookings/999999/cancel"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }
}