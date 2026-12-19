package com.artivisi.accountingfinance.functional;

import com.artivisi.accountingfinance.entity.User;
import com.artivisi.accountingfinance.entity.Vendor;
import com.artivisi.accountingfinance.functional.service.ServiceTestDataInitializer;
import com.artivisi.accountingfinance.repository.UserRepository;
import com.artivisi.accountingfinance.repository.VendorRepository;
import com.artivisi.accountingfinance.service.DeviceAuthService;
import com.artivisi.accountingfinance.ui.PlaywrightTestBase;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.microsoft.playwright.APIRequest;
import com.microsoft.playwright.APIRequestContext;
import com.microsoft.playwright.APIResponse;
import com.microsoft.playwright.options.RequestOptions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

import java.time.Duration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@DisplayName("Vendor API - Functional Tests")
@Import(ServiceTestDataInitializer.class)
class VendorApiTest extends PlaywrightTestBase {

    private static final int YEAR = 2211;

    @Autowired private VendorRepository vendorRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private DeviceAuthService deviceAuthService;

    private APIRequestContext apiContext;
    private ObjectMapper objectMapper;
    private String accessToken;

    @BeforeEach
    void setUp() throws Exception {
        objectMapper = new ObjectMapper();
        objectMapper.findAndRegisterModules();
        apiContext = playwright.request().newContext(new APIRequest.NewContextOptions().setBaseURL(baseUrl()));
        accessToken = authenticateViaDeviceFlow();
    }

    @AfterEach
    void tearDown() {
        if (apiContext != null) {
            apiContext.dispose();
        }
    }

    @Test
    @DisplayName("create with default expense account -> read -> update -> deactivate/activate -> duplicate code rejected")
    void vendorLifecycle() throws Exception {
        String id = shortId();
        String code = "VA-" + id;
        Map<String, Object> body = vendor(code, "PT Vendor API " + id);

        APIResponse createResponse = send("POST", "/api/vendors", accessToken, body);
        assertThat(createResponse.status()).as(createResponse.text()).isEqualTo(201);
        JsonNode created = parse(createResponse);
        String vendorId = created.get("id").asText();
        assertThat(created.get("code").asText()).isEqualTo(code);
        assertThat(created.get("active").asBoolean()).isTrue();
        assertThat(created.get("defaultExpenseAccountCode").asText()).isEqualTo("5.1.09");
        assertThat(created.get("defaultExpenseAccountName").asText()).isEqualTo("Beban ATK");
        assertThat(created.get("payeeType").asText()).isEqualTo("BADAN");
        assertThat(created.get("defaultWithholding").asText()).isEqualTo("PPH_23");
        assertThat(created.get("defaultTaxObjectCode").asText()).isEqualTo("24-104-03");
        assertThat(created.get("npwpMasked").asText()).isEqualTo("****1234");
        assertThat(created.get("hasTaxId").asBoolean()).isTrue();
        assertThat(created.get("paymentTermDays").asInt()).isEqualTo(30);
        assertThat(created.get("bankName").asText()).isEqualTo("BCA");
        assertThat(created.get("bankAccountNumber").asText()).isEqualTo("1234567890");
        assertThat(created.get("idType").asText()).isEqualTo("TIN");

        Vendor stored = vendorRepository.findByCode(code).orElseThrow();
        assertThat(stored.getNpwp()).isEqualTo("012345678901234");

        JsonNode read = parse(send("GET", "/api/vendors/" + vendorId, accessToken, null));
        assertThat(read.get("name").asText()).isEqualTo("PT Vendor API " + id);
        assertThat(read.get("contactPerson").asText()).isEqualTo("Budi");

        // PUT replaces fields: new name, other expense account, no withholding
        Map<String, Object> update = vendor(code, "PT Vendor API Baru " + id);
        update.put("defaultExpenseAccountCode", "5.1.20");
        update.put("paymentTermDays", 45);
        update.remove("payeeType");
        update.remove("defaultWithholding");
        update.remove("defaultTaxObjectCode");
        APIResponse updateResponse = send("PUT", "/api/vendors/" + vendorId, accessToken, update);
        assertThat(updateResponse.status()).as(updateResponse.text()).isEqualTo(200);
        JsonNode updated = parse(updateResponse);
        assertThat(updated.get("name").asText()).isEqualTo("PT Vendor API Baru " + id);
        assertThat(updated.get("defaultExpenseAccountCode").asText()).isEqualTo("5.1.20");
        assertThat(updated.get("paymentTermDays").asInt()).isEqualTo(45);
        assertThat(updated.get("payeeType").isNull()).isTrue();
        assertThat(updated.get("defaultWithholding").isNull()).isTrue();

        // deactivate -> excluded from active=true list, included in active=false
        JsonNode off = parse(send("POST", "/api/vendors/" + vendorId + "/deactivate", accessToken, null));
        assertThat(off.get("active").asBoolean()).isFalse();
        assertThat(vendorCodes("/api/vendors?active=true&search=" + id)).isEmpty();
        assertThat(vendorCodes("/api/vendors?active=false&search=" + id)).containsExactly(code);

        JsonNode on = parse(send("POST", "/api/vendors/" + vendorId + "/activate", accessToken, null));
        assertThat(on.get("active").asBoolean()).isTrue();
        JsonNode page = parse(send("GET", "/api/vendors?active=true&search=" + id, accessToken, null));
        assertThat(page.get("totalElements").asInt()).isEqualTo(1);
        assertThat(page.get("currentPage").asInt()).isZero();
        assertThat(page.get("items").get(0).get("code").asText()).isEqualTo(code);

        // duplicate code -> 400, nothing created
        long before = vendorRepository.count();
        APIResponse dup = send("POST", "/api/vendors", accessToken, vendor(code, "Lain " + id));
        assertThat(dup.status()).as(dup.text()).isEqualTo(400);
        assertThat(parse(dup).get("message").asText()).isEqualTo("Kode vendor sudah digunakan: " + code);
        assertThat(vendorRepository.count()).isEqualTo(before);
    }

    @Test
    @DisplayName("validation: validatePayee rules, bean validation and unknown account/vendor return 4xx")
    void validationErrors() throws Exception {
        String id = shortId();

        Map<String, Object> badNpwp = vendor("VB-" + id, "Bad NPWP " + id);
        badNpwp.put("npwp", "123");
        APIResponse r = send("POST", "/api/vendors", accessToken, badNpwp);
        assertThat(r.status()).as(r.text()).isEqualTo(400);
        assertThat(parse(r).get("message").asText()).isEqualTo("NPWP harus 15 atau 16 digit");

        Map<String, Object> mismatch = vendor("VM-" + id, "Mismatch " + id);
        mismatch.put("defaultWithholding", "PPH_26");
        mismatch.put("defaultTaxObjectCode", null);
        r = send("POST", "/api/vendors", accessToken, mismatch);
        assertThat(r.status()).as(r.text()).isEqualTo(400);
        assertThat(parse(r).get("message").asText()).contains("tidak berlaku untuk");

        Map<String, Object> noName = vendor("VN-" + id, "");
        r = send("POST", "/api/vendors", accessToken, noName);
        assertThat(r.status()).as(r.text()).isEqualTo(400);

        Map<String, Object> badAccount = vendor("VX-" + id, "Bad Account " + id);
        badAccount.put("defaultExpenseAccountCode", "9.9.99");
        r = send("POST", "/api/vendors", accessToken, badAccount);
        assertThat(r.status()).as(r.text()).isEqualTo(404);

        assertThat(send("GET", "/api/vendors/" + UUID.randomUUID(), accessToken, null).status()).isEqualTo(404);
        assertThat(vendorRepository.findByCode("VB-" + id)).isEmpty();
        assertThat(vendorRepository.findByCode("VM-" + id)).isEmpty();
        assertThat(vendorRepository.findByCode("VX-" + id)).isEmpty();
    }

    @Test
    @DisplayName("vendors:read token reads but cannot write; write scope without read cannot list")
    void scopes() throws Exception {
        String id = shortId();
        String readOnly = serviceToken("vendors:read");
        assertThat(send("GET", "/api/vendors", readOnly, null).status()).isEqualTo(200);

        String code = "VS-" + id;
        assertThat(send("POST", "/api/vendors", readOnly, vendor(code, "Scope " + id)).status()).isEqualTo(403);
        assertThat(vendorRepository.findByCode(code)).isEmpty();

        String writer = serviceToken("vendors:write");
        APIResponse created = send("POST", "/api/vendors", writer, vendor(code, "Scope " + id));
        assertThat(created.status()).as(created.text()).isEqualTo(201);
        String vendorId = parse(created).get("id").asText();
        assertThat(send("GET", "/api/vendors", writer, null).status()).isEqualTo(403);
        assertThat(send("POST", "/api/vendors/" + vendorId + "/deactivate", readOnly, null).status()).isEqualTo(403);
        assertThat(vendorRepository.findByCode(code).orElseThrow().isActive()).isTrue();
    }

    @Test
    @DisplayName("POST /api/bills with the same vendorName reuses the vendor created here (no duplicate)")
    void billReusesApiVendor() throws Exception {
        String id = shortId();
        String name = "PT Bill Reuse " + id;
        JsonNode vendor = parse(send("POST", "/api/vendors", accessToken, vendor("VR-" + id, name)));
        long vendorsBefore = vendorRepository.count();

        Map<String, Object> bill = new HashMap<>();
        bill.put("vendorName", name.toUpperCase());
        bill.put("billDate", YEAR + "-02-10");
        bill.put("dueDate", YEAR + "-03-10");
        bill.put("lines", List.of(Map.of("description", "Jasa", "unitPrice", 1000000, "quantity", 1)));
        APIResponse billResponse = send("POST", "/api/bills", accessToken, bill);
        assertThat(billResponse.status()).as(billResponse.text()).isEqualTo(201);

        JsonNode created = parse(billResponse);
        assertThat(created.get("vendorId").asText()).isEqualTo(vendor.get("id").asText());
        assertThat(created.get("vendorCode").asText()).isEqualTo("VR-" + id);
        assertThat(created.get("vendorName").asText()).isEqualTo(name);
        assertThat(vendorRepository.count()).isEqualTo(vendorsBefore);
    }

    // ==================== helpers ====================

    private Map<String, Object> vendor(String code, String name) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("code", code);
        m.put("name", name);
        m.put("contactPerson", "Budi");
        m.put("email", "vendor@example.com");
        m.put("phone", "021-555");
        m.put("address", "Jl. Merdeka 1, Jakarta");
        m.put("notes", "Dibuat via API");
        m.put("npwp", "012345678901234");
        m.put("payeeType", "BADAN");
        m.put("defaultWithholding", "PPH_23");
        m.put("defaultTaxObjectCode", "24-104-03");
        m.put("defaultExpenseAccountCode", "5.1.09");
        m.put("paymentTermDays", 30);
        m.put("bankName", "BCA");
        m.put("bankAccountNumber", "1234567890");
        m.put("bankAccountName", name);
        return m;
    }

    private List<String> vendorCodes(String path) throws Exception {
        List<String> codes = new java.util.ArrayList<>();
        parse(send("GET", path, accessToken, null)).get("items").forEach(i -> codes.add(i.get("code").asText()));
        return codes;
    }

    private String serviceToken(String scopes) {
        User admin = userRepository.findByUsername("admin").orElseThrow();
        return deviceAuthService.createServiceToken(admin, "vendorapi-" + shortId(), "vendorapi", scopes, 60).getTokenHash();
    }

    private static String shortId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 10);
    }

    private APIResponse send(String method, String path, String token, Object data) {
        RequestOptions options = RequestOptions.create()
                .setHeader("Authorization", "Bearer " + token)
                .setHeader("Content-Type", "application/json");
        if (data != null) {
            options.setData(data);
        }
        return switch (method) {
            case "GET" -> apiContext.get(path, options);
            case "PUT" -> apiContext.put(path, options);
            default -> apiContext.post(path, options);
        };
    }

    private JsonNode parse(APIResponse response) throws Exception {
        return objectMapper.readTree(response.text());
    }

    private String authenticateViaDeviceFlow() throws Exception {
        APIResponse codeResponse = apiContext.post("/api/device/code",
                RequestOptions.create().setHeader("Content-Type", "application/json")
                        .setData(Map.of("clientId", "vendor-api-test")));
        assertThat(codeResponse.ok()).isTrue();
        JsonNode codeData = objectMapper.readTree(codeResponse.text());

        loginAsAdmin();
        navigateTo("/device?code=" + codeData.get("userCode").asText());
        waitForPageLoad();
        page.locator("input[name='deviceName']").fill("Vendor API Test Device");
        page.locator("button[type='submit']:has-text('Otorisasi Perangkat')").click();
        waitForPageLoad();

        AtomicReference<String> tokenRef = new AtomicReference<>();
        await().atMost(Duration.ofSeconds(20)).pollInterval(Duration.ofSeconds(2)).until(() -> {
            APIResponse tokenResponse = apiContext.post("/api/device/token",
                    RequestOptions.create().setHeader("Content-Type", "application/json")
                            .setData(Map.of("deviceCode", codeData.get("deviceCode").asText())));
            if (tokenResponse.ok()) {
                tokenRef.set(objectMapper.readTree(tokenResponse.text()).get("accessToken").asText());
                return true;
            }
            return false;
        });
        return tokenRef.get();
    }
}
