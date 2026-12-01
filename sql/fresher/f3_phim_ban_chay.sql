-- F3. Phim bán chạy (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
select m.title ,
       count(b.customer_id) as so_luot_dat ,
        sum(b.quantity) as tong_ve
from bookings b
join showtimes s on s.id = b.showtime_id
join movies m on m.id = s.movie_id
where status = 'CONFIRMED'
group by m.title
order by tong_ve desc , m.title asc ;