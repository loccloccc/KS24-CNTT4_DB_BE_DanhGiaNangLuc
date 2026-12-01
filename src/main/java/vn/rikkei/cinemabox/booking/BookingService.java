package vn.rikkei.cinemabox.booking;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.cinemabox.common.BusinessException;
import vn.rikkei.cinemabox.common.ResourceNotFoundException;
import vn.rikkei.cinemabox.customer.Customer;
import vn.rikkei.cinemabox.customer.CustomerRepository;
import vn.rikkei.cinemabox.payment.PaymentGateway;
import vn.rikkei.cinemabox.showtime.Showtime;
import vn.rikkei.cinemabox.showtime.ShowtimeRepository;

/**
 * Nghiệp vụ vé. Mặc định chỉ đọc; phương thức ghi tự khai báo @Transactional riêng.
 */
@Service
@Transactional(readOnly = true)
public class BookingService {

    private static final String CONFIRMED = "CONFIRMED";
    private static final String CANCELLED = "CANCELLED";
    private static final String GOLD = "GOLD";
    private static final int GOLD_PERCENT_TO_PAY = 85; // giảm 15%

    private final BookingRepository bookingRepository;
    private final CustomerRepository customerRepository;
    private final ShowtimeRepository showtimeRepository;
    private final PaymentGateway paymentGateway;

    public BookingService(BookingRepository bookingRepository,
                          CustomerRepository customerRepository,
                          ShowtimeRepository showtimeRepository,
                          PaymentGateway paymentGateway) {
        this.bookingRepository = bookingRepository;
        this.customerRepository = customerRepository;
        this.showtimeRepository = showtimeRepository;
        this.paymentGateway = paymentGateway;
    }

    /** GET /api/bookings/{id}: vé ở trạng thái nào cũng xem được. */
    public BookingDetailResponse getDetail(Long id) {
        Booking booking = bookingRepository.findDetailById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vé id=" + id));
        return BookingDetailResponse.from(booking);
    }

    /**
     * Đặt vé. Toàn bộ trong MỘT transaction:
     * 1) giữ ghế bằng UPDATE có điều kiện (nguyên tử, khoá dòng suất chiếu),
     * 2) gọi cổng thanh toán,
     * 3) lưu vé CONFIRMED.
     * Cổng thanh toán ném PaymentFailedException (RuntimeException) -> transaction rollback,
     * câu UPDATE trừ ghế bị hoàn tác, chưa có vé nào được lưu.
     */
    @Transactional
    public BookingResponse create(BookingRequest req) {
        Customer customer = customerRepository.findById(req.customerId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khách hàng id=" + req.customerId()));
        Showtime showtime = showtimeRepository.findById(req.showtimeId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy suất chiếu id=" + req.showtimeId()));

        int quantity = req.quantity();
        long total = showtime.getPrice() * quantity;
        if (GOLD.equals(customer.getMemberLevel())) {
            total = total * GOLD_PERCENT_TO_PAY / 100; // chia nguyên: làm tròn xuống tới đồng
        }

        if (showtimeRepository.reserveSeats(showtime.getId(), quantity) == 0) {
            throw new BusinessException(HttpStatus.CONFLICT, "NOT_ENOUGH_SEATS",
                    "Suất chiếu id=" + showtime.getId() + " không còn đủ " + quantity + " ghế");
        }

        String paymentRef = paymentGateway.charge(customer.getId(), total);

        Booking booking = new Booking();
        booking.setCustomer(customer);
        booking.setShowtime(showtime);
        booking.setQuantity(quantity);
        booking.setTotalAmount(total);
        booking.setStatus(CONFIRMED);
        booking.setPaymentRef(paymentRef);
        booking.setCreatedAt(LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS));
        bookingRepository.save(booking);

        return BookingResponse.from(booking);
    }

    /** Huỷ vé CONFIRMED: đổi trạng thái và trả ghế, cùng một transaction. */
    @Transactional
    public BookingResponse cancel(Long id) {
        Booking booking = bookingRepository.findDetailById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vé id=" + id));
        if (!CONFIRMED.equals(booking.getStatus())) {
            throw invalidState(id);
        }
        Long showtimeId = booking.getShowtime().getId();
        int quantity = booking.getQuantity();

        // Nguyên tử: nếu request khác đã huỷ trước thì trả 0 và không hoàn ghế lần hai.
        if (bookingRepository.markCancelled(id) == 0) {
            throw invalidState(id);
        }
        showtimeRepository.releaseSeats(showtimeId, quantity);

        Booking cancelled = bookingRepository.findDetailById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vé id=" + id));
        return BookingResponse.from(cancelled);
    }

    private BusinessException invalidState(Long id) {
        return new BusinessException(HttpStatus.CONFLICT, "INVALID_STATE",
                "Vé id=" + id + " không ở trạng thái " + CONFIRMED + " nên không thể huỷ");
    }
}