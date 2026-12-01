package vn.rikkei.cinemabox.booking;



import java.time.LocalDateTime;

public class BookingDetailResponse {

    private Long id;
    private String customer;


    private LocalDateTime showtime;

    private Integer quantity;
    private Long totalAmount;

    private String status;
    private LocalDateTime createdAt;
}
