package com.artivisi.accountingfinance.functional;

import com.artivisi.accountingfinance.entity.Product;
import com.artivisi.accountingfinance.entity.User;
import com.artivisi.accountingfinance.functional.service.ServiceTestDataInitializer;
import com.artivisi.accountingfinance.repository.ChartOfAccountRepository;
import com.artivisi.accountingfinance.repository.ProductRepository;
import com.artivisi.accountingfinance.repository.UserRepository;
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
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@DisplayName("Client API - Functional Tests")
@Import(ServiceTestDataInitializer.class)
class ClientApiTest extends PlaywrightTestBase {

    private static final int YEAR = 2210;

    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private UserRepository userRepository;
    @Autowired private DeviceAuthService deviceAuthService;
    @Autowired private ProductRepository productRepository;
    @Autowired private ChartOfAccountRepository chartOfAccountRepository;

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
    @DisplayName("Client lifecycle: create, read, update, deactivate/activate, filter, validation, duplicate")
    void testClientLifecycle() throws Exception {
        String code = "CL-" + shortId();
        Map<String, Object> body = new HashMap<>();
        body.put("code", code);
        body.put("name", "PT Klien API " + code);
        body.put("contactPerson", "Budi");
        body.put("email", "budi@example.com");
        body.put("phone", "0812345");
        body.put("address", "Jl. Merdeka 1");
        body.put("npwp", "1234567890123456");
        body.put("nik", "3171000000000001");

        APIResponse response = post("/api/clients", body);
        assertThat(response.status()).as(response.text()).isEqualTo(201);
        JsonNode created = parse(response);
        String id = created.get("id").asText();
        assertThat(created.get("code").asText()).isEqualTo(code);
        assertThat(created.get("contactPerson").asText()).isEqualTo("Budi");
        assertThat(created.get("npwp").asText()).isEqualTo("1234567890123456");
        assertThat(created.get("nik").asText()).isEqualTo("3171000000000001");
        assertThat(created.get("idType").asText()).isEqualTo("TIN");
        assertThat(created.get("active").asBoolean()).isTrue();
        assertThat(jdbcTemplate.queryForObject("SELECT name FROM clients WHERE code = ?", String.class, code))
                .isEqualTo("PT Klien API " + code);

        assertThat(parse(get("/api/clients/" + id)).get("email").asText()).isEqualTo("budi@example.com");

        body.put("name", "PT Klien Baru " + code);
        body.put("phone", "0899");
        response = send(accessToken, "PUT", "/api/clients/" + id, body);
        assertThat(response.status()).as(response.text()).isEqualTo(200);
        assertThat(parse(response).get("name").asText()).isEqualTo("PT Klien Baru " + code);
        assertThat(parse(response).get("phone").asText()).isEqualTo("0899");

        JsonNode deactivated = parse(post("/api/clients/" + id + "/deactivate", null));
        assertThat(deactivated.get("active").asBoolean()).isFalse();
        JsonNode activeList = parse(get("/api/clients?active=true&search=" + code));
        assertThat(activeList.get("totalElements").asLong()).isZero();
        JsonNode inactiveList = parse(get("/api/clients?active=false&search=" + code));
        assertThat(inactiveList.get("totalElements").asLong()).isEqualTo(1);
        assertThat(inactiveList.get("items").get(0).get("code").asText()).isEqualTo(code);
        assertThat(inactiveList.get("pageSize").asInt()).isEqualTo(20);

        assertThat(parse(post("/api/clients/" + id + "/activate", null)).get("active").asBoolean()).isTrue();
        assertThat(parse(get("/api/clients?active=true&search=" + code)).get("totalElements").asLong()).isEqualTo(1);

        assertApiError(post("/api/clients", body), 400, "INVALID_REQUEST");

        Map<String, Object> bad = new HashMap<>(body);
        bad.put("code", "CL-" + shortId());
        bad.put("email", "not-an-email");
        bad.put("name", "");
        response = post("/api/clients", bad);
        assertApiError(response, 400, "VALIDATION_ERROR");
        assertThat(parse(response).get("fieldErrors").get("email").asText()).isEqualTo("Format email tidak valid");
        assertThat(parse(response).get("fieldErrors").get("name").asText()).isEqualTo("Nama klien wajib diisi");

        assertApiError(get("/api/clients/" + UUID.randomUUID()), 404, "NOT_FOUND");
    }

    @Test
    @DisplayName("Client endpoints enforce scopes: clients:read cannot write, invoices:write cannot read clients")
    void testClientScopes() throws Exception {
        Map<String, Object> body = Map.of("code", "CL-" + shortId(), "name", "Tidak Boleh");
        String readOnly = serviceToken("clients:read");
        assertThat(send(readOnly, "POST", "/api/clients", body).status()).isEqualTo(403);
        assertThat(apiContext.get("/api/clients", RequestOptions.create().setHeader("Authorization", "Bearer " + readOnly)).status())
                .isEqualTo(200);
        String other = serviceToken("invoices:write");
        assertThat(apiContext.get("/api/clients", RequestOptions.create().setHeader("Authorization", "Bearer " + other)).status())
                .isEqualTo(403);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM clients WHERE code = ?", Integer.class, body.get("code")))
                .isZero();
    }

    private static String shortId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 10);
    }

    private APIResponse get(String path) {
        return apiContext.get(path, RequestOptions.create().setHeader("Authorization", "Bearer " + accessToken));
    }

    private APIResponse post(String path, Object data) {
        return send(accessToken, "POST", path, data);
    }

    private APIResponse send(String token, String method, String path, Object data) {
        RequestOptions options = RequestOptions.create()
                .setHeader("Authorization", "Bearer " + token)
                .setHeader("Content-Type", "application/json");
        if (data != null) {
            options.setData(data);
        }
        return switch (method) {
            case "PUT" -> apiContext.put(path, options);
            case "DELETE" -> apiContext.delete(path, options);
            default -> apiContext.post(path, options);
        };
    }

    private void assertApiError(APIResponse response, int status, String code) throws Exception {
        assertThat(response.status()).as(response.text()).isEqualTo(status);
        assertThat(parse(response).get("error").asText()).as(response.text()).isEqualTo(code);
    }

    private JsonNode parse(APIResponse response) throws Exception {
        return objectMapper.readTree(response.text());
    }

    private String serviceToken(String scopes) {
        User admin = userRepository.findByUsername("admin").orElseThrow();
        return deviceAuthService.createServiceToken(admin, "invapi-" + shortId(), "invapi", scopes, 60).getTokenHash();
    }

    private String authenticateViaDeviceFlow() throws Exception {
        Map<String, String> codeRequest = new HashMap<>();
        codeRequest.put("clientId", "invoice-api-test");

        APIResponse codeResponse = apiContext.post("/api/device/code",
                RequestOptions.create()
                        .setHeader("Content-Type", "application/json")
                        .setData(codeRequest));

        assertThat(codeResponse.ok()).isTrue();

        JsonNode codeData = objectMapper.readTree(codeResponse.text());
        String deviceCode = codeData.get("deviceCode").asText();
        String userCode = codeData.get("userCode").asText();

        loginAsAdmin();
        navigateTo("/device?code=" + userCode);
        waitForPageLoad();

        page.locator("input[name='deviceName']").fill("Invoice API Test Device");
        page.locator("button[type='submit']:has-text('Otorisasi Perangkat')").click();
        waitForPageLoad();

        Map<String, String> tokenRequest = new HashMap<>();
        tokenRequest.put("deviceCode", deviceCode);

        AtomicReference<String> tokenRef = new AtomicReference<>();
        await().atMost(Duration.ofSeconds(20)).pollInterval(Duration.ofSeconds(2)).until(() -> {
            APIResponse tokenResponse = apiContext.post("/api/device/token",
                    RequestOptions.create()
                            .setHeader("Content-Type", "application/json")
                            .setData(tokenRequest));
            if (tokenResponse.ok()) {
                JsonNode tokenData = objectMapper.readTree(tokenResponse.text());
                tokenRef.set(tokenData.get("accessToken").asText());
                return true;
            }
            return false;
        });

        return tokenRef.get();
    }
}
