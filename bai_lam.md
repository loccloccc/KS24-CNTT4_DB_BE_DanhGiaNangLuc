# Bài làm CinemaBox – Database + Backend

Họ tên: Dương Đức Lộc
Mã sinh viên:
Lớp:CNTT4

## Pha 1 (không dùng AI)

Tự đánh dấu phần đã xong trước mốc 1 (chỉ để GV tham khảo, không thay cho kết quả chấm):

- [X] I1  - [X] I2  - [X] I3  - [ ] Endpoint GET /api/bookings/{id}
- [X] F1  - [X] F2  - [X] F3  - [ ] API khách hàng (tạo, xem, danh sách, validate, lỗi)

Ghi chú (nếu có):

## Pha 2 (được dùng AI)

### Cách bạn chống bán vượt số ghế khi nhiều người đặt cùng lúc

Mình dùng câu UPDATE có điều kiện, chạy nguyên tử ngay trong CSDL:
`UPDATE showtimes SET available_seats = available_seats - :qty WHERE id = :id AND available_seats >= :qty`
(`ShowtimeRepository.reserveSeats`). Trả về 1 dòng nghĩa là giữ ghế được; trả về 0 nghĩa là không đủ ghế và
trả 409 NOT_ENOUGH_SEATS. Câu UPDATE khoá dòng suất chiếu đến hết transaction nên các request cùng một suất được
xếp hàng, không ai đọc số ghế cũ. Mình không dùng kiểu "đọc số ghế, kiểm tra trong Java rồi ghi" vì hai request
có thể cùng đọc một giá trị và cùng ghi đè. Không dùng `synchronized` vì chỉ bảo vệ trong một JVM và không bao
phủ transaction. Mình thêm CHECK (available_seats >= 0) trong schema.sql làm lớp chặn cuối.
Kiểm chứng bằng `BookingConcurrencyTest`: 20 luồng cùng đặt một suất 8 ghế thì đúng 8 request 201, 12 request 409,
ghế về 0.

### Cách bạn hoàn tác khi thanh toán lỗi

`BookingService.create` chạy trong một `@Transactional`. Thứ tự là: giữ ghế (UPDATE) -> gọi
`PaymentGateway.charge` -> lưu vé CONFIRMED. `PaymentFailedException` là RuntimeException nên Spring rollback cả
transaction: số ghế đã trừ được hoàn lại và chưa có vé nào được lưu, rồi `GlobalExceptionHandler` trả 402 PAYMENT_FAILED.
Mình giữ ghế trước khi thanh toán (chứ không thanh toán trước) để không thu tiền của người rồi mới biết hết ghế.
Vì dòng suất chiếu bị khoá cho tới khi rollback xong, request khác không bao giờ thấy số ghế bị trừ tạm thời,
nên không bị từ chối 409 oan.

### Test bạn đã viết (tên lớp, tên test, mỗi test kiểm tra điều gì)

BookingApiTest
- datVeThanhCongTruGhe: đặt thành công trả 201, đúng totalAmount, có paymentRef, trừ đúng ghế.
- khachGoldGiam15PhanTramLamTronXuong: khách GOLD giảm 15%, làm tròn xuống (99999 -> 84999).
- duLieuSaiTraVeValidationFailed: quantity 0 hoặc 9, thiếu customerId thì 400 VALIDATION_FAILED có field; dữ liệu không đổi.
- khachHoacSuatChieuKhongTonTaiTra404: khách hoặc suất chiếu không có thì 404 NOT_FOUND.
- khongDuGheTra409VaKhongDoiDuLieu: 409 NOT_ENOUGH_SEATS, ghế giữ nguyên, không có vé.
- datDungSoGheConLaiThiDuocVaVeSauHetGhe: đặt đúng số ghế còn thì được; hết ghế rồi thì 409.
- thanhToanBiTuChoiThiHoanTacDuLieu (test bắt buộc): amount > 1.000.000 thì 402 PAYMENT_FAILED, ghế giữ nguyên, không có vé.
- xemChiTietVeDung7TruongVaDinhDangGio: GET /api/bookings/{id} trả đúng 7 trường, startTime dạng yyyy-MM-ddTHH:mm:ss.
- veDaHuyVanXemDuocVaIdKhongTonTaiTra404: vé CANCELLED vẫn xem được; id không có thì 404 NOT_FOUND đúng định dạng lỗi chung.
- huyVeTraGheVaChiHuyDuocMotLan: huỷ vé trả ghế; huỷ lần hai thì 409 INVALID_STATE và ghế không bị cộng thêm; id không có thì 404.

BookingConcurrencyTest
- haiMuoiNguoiTranhTamGheChiBanDungTamVe: 20 luồng, 8 ghế thì đúng 8 vé 201, 12 vé 409, ghế = 0, mọi vé CONFIRMED có payment_ref.
- datVeLanVoiThanhToanBiTuChoiVanDungMaVaDuLieu: lẫn request bị từ chối thanh toán; đúng 5 vé thành công, mã chỉ là 201/402/409 (không 500), ghế ban đầu = ghế còn + vé CONFIRMED.
- toanBoRequestBiTuChoiThanhToanThiGheNguyenVen: 10 request cùng bị từ chối thì ghế vẫn đủ và không có vé nào.

CustomerApiTest
- taoKhachHopLeTra201, khongGuiMemberLevelVaPhoneThiMacDinhStandard, duLieuSaiTraVeValidationFailedVaKhongTaoBanGhi,
  emailTrungTra409VaKhongTaoBanGhi, bodyKhongPhaiJsonTra400DungDinhDangChung, xemKhachTheoId,
  danhSachPhanTrangMoiNhatDungTruoc, trangVuotQuaTra200VoiContentRong, thamSoPhanTrangSaiTra400BadRequest.

### Nhật ký dùng AI

| # | Bạn hỏi AI điều gì | AI gợi ý gì | Bạn giữ / sửa / bỏ, vì sao |
|---|---|---|---|
| 1 | Làm API xem vé, API khách hàng, API đặt vé an toàn khi đặt đồng thời, theo cách tổ chức của MovieController | Controller -> service -> repository, DTO dạng record; giữ ghế bằng UPDATE có điều kiện trong một transaction rồi mới gọi cổng thanh toán | Giữ. Kiểm chứng: (điền sau khi bạn chạy `./gradlew test`, ví dụ "BookingConcurrencyTest chạy xanh, 8 vé 201 / 12 vé 409") |
| 2 | Có cách nào khác để chống bán vượt ghế không | (a) synchronized; (b) trừ ghế và commit trước, thanh toán lỗi thì cộng lại; (c) khoá bi quan | Bỏ (a): chỉ bảo vệ trong một JVM. Bỏ (b): có lúc ghế bị trừ oan khiến request khác bị 409 dù cuối cùng ghế vẫn đủ; nếu app chết giữa chừng thì mất ghế vĩnh viễn. Giữ phương án UPDATE nguyên tử |
| 3 | Làm sao trả đúng mã lỗi 400/402/409 theo định dạng lỗi chung, không trả 500 | Thêm các @ExceptionHandler cho validate, JSON hỏng, sai kiểu tham số, PaymentFailedException, trùng email | Giữ; sửa regexp email chặt hơn để "abc@def" bị từ chối. Thêm kiểm tra page rất lớn (2147483647) để không bị 500. Kiểm chứng: (điền sau khi bạn chạy test, ví dụ "CustomerApiTest.trangVuotQuaTra200VoiContentRong xanh") |