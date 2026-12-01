package vn.rikkei.cinemabox.booking;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    /** Nạp vé cùng khách, suất chiếu và phim bằng một câu truy vấn (tránh N+1 và lỗi LAZY). */
    @Query("select b from Booking b "
            + "join fetch b.customer "
            + "join fetch b.showtime s "
            + "join fetch s.movie "
            + "where b.id = :id")
    Optional<Booking> findDetailById(@Param("id") Long id);

    /**
     * Chuyển CONFIRMED -> CANCELLED trong MỘT câu lệnh nguyên tử.
     * Trả 0 nếu vé không còn ở CONFIRMED (đã bị huỷ bởi request khác) -> tránh hoàn ghế hai lần.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Booking b set b.status = 'CANCELLED' where b.id = :id and b.status = 'CONFIRMED'")
    int markCancelled(@Param("id") Long id);
}