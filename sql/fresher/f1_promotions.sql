-- F1. Lệnh CREATE TABLE promotions (xem đề). Chỉ tạo bảng promotions, không sửa bảng có sẵn.
create table promotions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code varchar(20) unique not null ,
    discount_percent int not null ,
    valid_from date not null ,
    valid_to date not null ,
    created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
)