package vn.rikkei.cinemabox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Test API khách hàng: tạo, xem, danh sách phân trang, validate, lỗi đầu vào. */
@SpringBootTest
@AutoConfigureMockMvc
class CustomerApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    private long customerCount() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM customers", Long.class);
    }

    private static String uniqueEmail() {
        return "kh-" + UUID.randomUUID() + "@example.com";
    }

    @Test
    void taoKhachHopLeTra201() throws Exception {
        String email = uniqueEmail();
        mvc.perform(post("/api/customers").contentType(MediaType.APPLICATION_JSON)
                        .content(TestData.customerBody("Nguyen Van A", email, "0912345678", "GOLD")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.fullName").value("Nguyen Van A"))
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.phone").value("0912345678"))
                .andExpect(jsonPath("$.memberLevel").value("GOLD"))
                .andExpect(jsonPath("$.createdAt").exists());
    }

    @Test
    void khongGuiMemberLevelVaPhoneThiMacDinhStandard() throws Exception {
        mvc.perform(post("/api/customers").contentType(MediaType.APPLICATION_JSON)
                        .content(TestData.customerBody("Tran B", uniqueEmail(), null, null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.memberLevel").value("STANDARD"))
                .andExpect(jsonPath("$.phone").doesNotExist());
    }

    @Test
    void duLieuSaiTraVeValidationFailedVaKhongTaoBanGhi() throws Exception {
        long before = customerCount();

        mvc.perform(post("/api/customers").contentType(MediaType.APPLICATION_JSON)
                        .content(TestData.customerBody("   ", "khong-phai-email", "12345", "VIP")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details[?(@.field=='fullName')]").isNotEmpty())
                .andExpect(jsonPath("$.details[?(@.field=='email')]").isNotEmpty())
                .andExpect(jsonPath("$.details[?(@.field=='phone')]").isNotEmpty())
                .andExpect(jsonPath("$.details[?(@.field=='memberLevel')]").isNotEmpty());

        mvc.perform(post("/api/customers").contentType(MediaType.APPLICATION_JSON)
                        .content(TestData.customerBody("a".repeat(101), uniqueEmail(), null, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details[?(@.field=='fullName')]").isNotEmpty());

        mvc.perform(post("/api/customers").contentType(MediaType.APPLICATION_JSON)
                        .content(TestData.customerBody(null, null, null, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));

        assertThat(customerCount()).isEqualTo(before);
    }

    @Test
    void emailTrungTra409VaKhongTaoBanGhi() throws Exception {
        String email = uniqueEmail();
        String body = TestData.customerBody("Le C", email, null, null);
        mvc.perform(post("/api/customers").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        long before = customerCount();

        mvc.perform(post("/api/customers").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("CONFLICT"));

        assertThat(customerCount()).isEqualTo(before);
    }

    @Test
    void bodyKhongPhaiJsonTra400DungDinhDangChung() throws Exception {
        mvc.perform(post("/api/customers").contentType(MediaType.APPLICATION_JSON).content(TestData.notJson()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.path").value("/api/customers"));

        mvc.perform(post("/api/customers").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));
    }

    @Test
    void xemKhachTheoId() throws Exception {
        String body = mvc.perform(post("/api/customers").contentType(MediaType.APPLICATION_JSON)
                        .content(TestData.customerBody("Pham D", uniqueEmail(), null, null)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(body, "$.id")).longValue();

        mvc.perform(get("/api/customers/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.fullName").value("Pham D"));

        mvc.perform(get("/api/customers/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"))
                .andExpect(jsonPath("$.path").value("/api/customers/999999"));
    }

    @Test
    void danhSachPhanTrangMoiNhatDungTruoc() throws Exception {
        // Chèn 2 khách có createdAt ở tương lai xa để chắc chắn đứng đầu danh sách.
        jdbc.update("INSERT INTO customers (full_name, email, phone, member_level, created_at) "
                + "VALUES ('Cu Hon', ?, NULL, 'STANDARD', TIMESTAMP '2099-01-01 00:00:00')", uniqueEmail());
        String newestEmail = uniqueEmail();
        jdbc.update("INSERT INTO customers (full_name, email, phone, member_level, created_at) "
                + "VALUES ('Moi Nhat', ?, NULL, 'STANDARD', TIMESTAMP '2099-01-02 00:00:00')", newestEmail);
        long total = customerCount();

        mvc.perform(get("/api/customers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(5))
                .andExpect(jsonPath("$.totalElements").value(total))
                .andExpect(jsonPath("$.totalPages").value((total + 4) / 5))
                .andExpect(jsonPath("$.content.length()").value((int) Math.min(5, total)))
                .andExpect(jsonPath("$.content[0].fullName").value("Moi Nhat"))
                .andExpect(jsonPath("$.content[0].email").value(newestEmail))
                .andExpect(jsonPath("$.content[1].fullName").value("Cu Hon"));

        mvc.perform(get("/api/customers").param("page", "0").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.totalPages").value((total + 1) / 2));
    }

    @Test
    void trangVuotQuaTra200VoiContentRong() throws Exception {
        long total = customerCount();
        mvc.perform(get("/api/customers").param("page", "9999").param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.page").value(9999))
                .andExpect(jsonPath("$.totalElements").value(total));

        // Số rất lớn nhưng vẫn là int hợp lệ: không được trả 500
        mvc.perform(get("/api/customers").param("page", "2147483647").param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.totalElements").value(total));
    }

    @Test
    void thamSoPhanTrangSaiTra400BadRequest() throws Exception {
        String[][] cases = {
                {"-1", "5"}, {"0", "0"}, {"0", "21"}, {"0", "-3"}, {"abc", "5"}, {"0", "xyz"}
        };
        for (String[] c : cases) {
            mvc.perform(get("/api/customers").param("page", c[0]).param("size", c[1]))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.error").value("BAD_REQUEST"));
        }
    }
}