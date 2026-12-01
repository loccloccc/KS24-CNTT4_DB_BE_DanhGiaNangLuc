package vn.rikkei.cinemabox.showtime;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShowtimeRepository extends JpaRepository<Showtime, Long> {

    /**
     * Giữ ghế nguyên tử: chỉ trừ khi còn đủ ghế. Trả 1 nếu trừ được, 0 nếu không đủ ghế.
     * Câu UPDATE khoá dòng suất chiếu đến hết transaction nên các request đặt cùng suất được xếp hàng.
     */
    @Modifying
    @Query("update Showtime s set s.availableSeats = s.availableSeats - :qty "
            + "where s.id = :id and s.availableSeats >= :qty")
    int reserveSeats(@Param("id") Long id, @Param("qty") int qty);

    /** Trả ghế lại cho suất chiếu (khi huỷ vé). */
    @Modifying
    @Query("update Showtime s set s.availableSeats = s.availableSeats + :qty where s.id = :id")
    int releaseSeats(@Param("id") Long id, @Param("qty") int qty);
}