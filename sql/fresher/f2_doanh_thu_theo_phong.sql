-- F2. Doanh thu theo phòng chiếu (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
select  r.NAME ,
        coalesce(count(b.quantity),0) as so_suat,
        coalesce(sum(b.total_amount),0) as total_amount
from bookings b
join showtimes s on s.id = b.showtime_id
join rooms r on r.id = s.room_id
where status = 'CONFIRMED'
group by r.NAME
order by count(b.quantity) desc , r.NAME asc ;
