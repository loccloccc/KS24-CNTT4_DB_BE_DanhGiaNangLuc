package vn.rikkei.cinemabox.customer;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Body của POST /api/customers. */
public record CustomerRequest(
        @NotBlank(message = "fullName là bắt buộc, không được rỗng")
        @Size(max = 100, message = "fullName tối đa 100 ký tự")
        String fullName,

        @NotBlank(message = "email là bắt buộc")
        @Email(regexp = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$", message = "email không đúng định dạng")
        @Size(max = 150, message = "email tối đa 150 ký tự")
        String email,

        @Pattern(regexp = "^0[0-9]{9}$", message = "phone phải gồm đúng 10 chữ số và bắt đầu bằng 0")
        String phone,

        @Pattern(regexp = "^(STANDARD|GOLD)$", message = "memberLevel chỉ nhận STANDARD hoặc GOLD")
        String memberLevel) {
}