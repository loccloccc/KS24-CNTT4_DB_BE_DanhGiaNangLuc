package vn.rikkei.cinemabox.customer;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.cinemabox.common.BusinessException;
import vn.rikkei.cinemabox.common.PageResponse;
import vn.rikkei.cinemabox.common.ResourceNotFoundException;

@Service
@Transactional(readOnly = true)
public class CustomerService {

    private final CustomerRepository customerRepository;

    public CustomerService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    @Transactional
    public CustomerResponse create(CustomerRequest req) {
        if (customerRepository.existsByEmailIgnoreCase(req.email())) {
            throw new BusinessException(HttpStatus.CONFLICT, "CONFLICT",
                    "Email " + req.email() + " đã tồn tại trong hệ thống");
        }
        Customer customer = new Customer();
        customer.setFullName(req.fullName());
        customer.setEmail(req.email());
        customer.setPhone(req.phone());
        customer.setMemberLevel(req.memberLevel() == null ? "STANDARD" : req.memberLevel());
        // Nếu hai request cùng email chạy song song, ràng buộc UNIQUE của CSDL sẽ chặn request thứ hai
        // (DataIntegrityViolationException -> 409 CONFLICT trong GlobalExceptionHandler).
        Customer saved = customerRepository.save(customer);
        return CustomerResponse.from(saved);
    }

    public CustomerResponse getById(Long id) {
        Customer customer = customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khách hàng id=" + id));
        return CustomerResponse.from(customer);
    }

    /** Khách mới đăng ký đứng trước (createdAt giảm dần, id giảm dần để ổn định khi trùng giờ). */
    public PageResponse<CustomerResponse> list(int page, int size) {
        long total = customerRepository.count();
        int totalPages = (int) ((total + size - 1) / size);
        long offset = (long) page * size;
        if (offset >= total) {
            // Trang vượt quá số trang hiện có: content rỗng nhưng totalElements vẫn đúng.
            return new PageResponse<>(List.of(), page, size, total, totalPages);
        }
        Page<Customer> result = customerRepository.findAll(PageRequest.of(page, size,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))));
        return PageResponse.from(result.map(CustomerResponse::from));
    }
}