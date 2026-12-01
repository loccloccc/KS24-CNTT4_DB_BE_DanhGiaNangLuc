-- I2. Suất chiếu giá từ 90.000 đến 110.000 còn ghế (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
select  m.title ,  r.name , s.start_time, s.price from showtimes s
join movies m on  m.id = s.movie_id
join rooms r on r.id = s.room_id
where s.price >= 90000 and s.price <= 110000 and s.available_seats >= 1
order by s.price asc , s.start_time desc ;