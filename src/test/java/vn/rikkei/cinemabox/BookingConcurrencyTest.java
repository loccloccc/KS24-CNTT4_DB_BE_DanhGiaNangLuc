package vn.rikkei.cinemabox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Nhiều luồng cùng đặt vé một suất chiếu: không bán vượt ghế, dữ liệu luôn nhất quán. */
@SpringBootTest
@AutoConfigureMockMvc
class BookingConcurrencyTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    /** Gửi tất cả request cùng một lúc (chặn bằng latch rồi thả), trả về mã HTTP của từng request. */
    private List<Integer> fireAtOnce(List<String> bodies) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(bodies.size());
        try {
            CountDownLatch ready = new CountDownLatch(bodies.size());
            CountDownLatch go = new CountDownLatch(1);
            List<Future<Integer>> futures = new ArrayList<>();
            for (String body : bodies) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    return mvc.perform(post("/api/bookings")
                                    .contentType(MediaType.APPLICATION_JSON).content(body))
                            .andReturn().getResponse().getStatus();
                }));
            }
            ready.await();
            go.countDown();
            List<Integer> codes = new ArrayList<>();
            for (Future<Integer> f : futures) {
                codes.add(f.get(60, TimeUnit.SECONDS));
            }
            return codes;
        } finally {
            pool.shutdownNow();
        }
    }

    private static long count(List<Integer> codes, int code) {
        return codes.stream().filter(c -> c == code).count();
    }

    @Test
    void haiMuoiNguoiTranhTamGheChiBanDungTamVe() throws Exception {
        long customer = TestData.newCustomer(jdbc, "Khach", "STANDARD");
        long showtime = TestData.newShowtime(jdbc, 90000, 8);

        List<String> bodies = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            bodies.add(TestData.bookingBody(customer, showtime, 1));
        }
        List<Integer> codes = fireAtOnce(bodies);

        assertThat(count(codes, 201)).isEqualTo(8);
        assertThat(count(codes, 409)).isEqualTo(12);
        assertThat(TestData.seatsOf(jdbc, showtime)).isZero();
        assertThat(8 - TestData.seatsOf(jdbc, showtime)).isEqualTo((int) TestData.confirmedQuantity(jdbc, showtime));
        assertThat(TestData.confirmedWithoutPaymentRef(jdbc, showtime)).isZero();
    }

    @Test
    void datVeLanVoiThanhToanBiTuChoiVanDungMaVaDuLieu() throws Exception {
        long customer = TestData.newCustomer(jdbc, "Khach", "STANDARD");
        // 250.000: mua 2 vé = 500.000 (được duyệt), mua 5 vé = 1.250.000 (bị từ chối)
        long showtime = TestData.newShowtime(jdbc, 250000, 10);

        List<String> bodies = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            bodies.add(TestData.bookingBody(customer, showtime, 2));
            bodies.add(TestData.bookingBody(customer, showtime, 5));
        }
        List<Integer> codes = fireAtOnce(bodies);

        // Vé bị từ chối không được làm mất ghế của người khác: 10 ghế đủ cho đúng 5 vé loại 2 ghế.
        long confirmed = TestData.confirmedQuantity(jdbc, showtime);
        assertThat(confirmed).isEqualTo(10);
        assertThat(count(codes, 201)).isEqualTo(5);
        // Mọi request còn lại chỉ có thể là 402 (bị từ chối) hoặc 409 (hết ghế), không bao giờ 500.
        assertThat(count(codes, 201) + count(codes, 402) + count(codes, 409)).isEqualTo(codes.size());
        assertThat(TestData.seatsOf(jdbc, showtime)).isZero();
        assertThat(10 - TestData.seatsOf(jdbc, showtime)).isEqualTo((int) confirmed);
        assertThat(TestData.confirmedWithoutPaymentRef(jdbc, showtime)).isZero();
        // Không có vé nào ngoài các vé CONFIRMED đã bán
        assertThat(TestData.bookingCount(jdbc, showtime)).isEqualTo(5);
    }

    @Test
    void toanBoRequestBiTuChoiThanhToanThiGheNguyenVen() throws Exception {
        long customer = TestData.newCustomer(jdbc, "Khach", "STANDARD");
        long showtime = TestData.newShowtime(jdbc, 250000, 30);

        List<String> bodies = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            bodies.add(TestData.bookingBody(customer, showtime, 5));
        }
        List<Integer> codes = fireAtOnce(bodies);

        assertThat(count(codes, 402)).isEqualTo(10);
        assertThat(TestData.seatsOf(jdbc, showtime)).isEqualTo(30);
        assertThat(TestData.bookingCount(jdbc, showtime)).isZero();
    }
}