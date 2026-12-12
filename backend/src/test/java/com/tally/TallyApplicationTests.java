package com.tally;

import com.tally.configuration.DemoDataSeeder;
import com.tally.domain.StoreStatus;
import com.tally.domain.UserRole;
import com.tally.model.Store;
import com.tally.model.User;
import com.tally.repository.BranchRepository;
import com.tally.repository.StoreRepository;
import com.tally.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class TallyApplicationTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private StoreRepository storeRepository;

	@Autowired
	private BranchRepository branchRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Test
	void contextLoads() {
	}

	@Test
	void signupStoreSetupAndCheckoutUseTheBackendContract() throws Exception {
		String email = "owner-" + UUID.randomUUID() + "@example.test";
		String password = "test-password-123";
		JsonNode signup = postJson("/auth/signup", null, """
						{"fullName":"Test Owner","email":"%s","phone":"555-0101","password":"%s","role":"ROLE_ADMIN"}
						""".formatted(email, password));
		assertEquals("ROLE_STORE_ADMIN", signup.path("userDto").path("role").asText());
		String ownerToken = signup.path("jwt").asText();
		assertNotNull(ownerToken);

		MvcResult profileResult = mockMvc.perform(get("/api/users/profile")
						.header("Authorization", bearer(ownerToken)))
				.andExpect(status().isOk())
				.andReturn();
		JsonNode profile = body(profileResult);
		assertTrue(profile.path("password").isMissingNode() || profile.path("password").isNull());

		JsonNode store = postJson("/api/stores", ownerToken, """
								{"brand":"Integration Shop","description":"Test store","storeType":"Retail"}
								""");
		long storeId = store.path("id").asLong();

		User platformAdmin = new User();
		platformAdmin.setFullName("Integration Platform Admin");
		platformAdmin.setEmail("platform-admin-" + UUID.randomUUID() + "@example.test");
		platformAdmin.setRole(UserRole.ROLE_ADMIN);
		platformAdmin.setPassword(passwordEncoder.encode("platform-password-123"));
		platformAdmin.setActive(true);
		userRepository.save(platformAdmin);
		JsonNode platformAdminLogin = postJson("/auth/login", null, """
								{"email":"%s","password":"platform-password-123"}
								""".formatted(platformAdmin.getEmail()));
		String platformAdminToken = platformAdminLogin.path("jwt").asText();

		assertEquals("PENDING", store.path("status").asText());
		mockMvc.perform(get("/api/stores")
						.header("Authorization", bearer(platformAdminToken)))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/stores/" + storeId)
						.header("Authorization", bearer(platformAdminToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("PENDING"));
		mockMvc.perform(post("/api/branches")
						.header("Authorization", bearer(ownerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"name\":\"Blocked Before Approval\",\"storeId\":" + storeId + "}"))
				.andExpect(status().isForbidden());
		mockMvc.perform(put("/api/stores/" + storeId + "/moderate?storeStatus=ACTIVE")
						.header("Authorization", bearer(platformAdminToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("ACTIVE"));

		JsonNode branch = postJson("/api/branches", ownerToken, """
								{"name":"Main Branch","address":"1 Test Street","storeId":%d,"workingDays":["Monday"]}
								""".formatted(storeId));
		long branchId = branch.path("id").asLong();

		mockMvc.perform(get("/api/branches/store/" + storeId)
						.header("Authorization", bearer(ownerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].workingDays[0]").value("Monday"));

		JsonNode category = postJson("/api/categories", ownerToken, """
								{"name":"Drinks","storeId":%d}
								""".formatted(storeId));

		JsonNode product = postJson("/api/products", ownerToken, """
								{"name":"Water","sku":"INT-%s","mrp":20,"sellingPrice":15,"categoryId":%d,"storeId":%d}
								""".formatted(UUID.randomUUID(), category.path("id").asLong(), storeId));

		JsonNode otherBranch = postJson("/api/branches", ownerToken, """
								{"name":"Second Branch","address":"2 Test Street","storeId":%d,"workingDays":["Monday"]}
								""".formatted(storeId));
		String managerEmail = "branch-manager-" + UUID.randomUUID() + "@example.test";
		postJson("/api/employees/store/" + storeId, ownerToken, """
								{"fullName":"Test Branch Manager","email":"%s","password":"manager-pass-123","role":"ROLE_BRANCH_MANAGER","branchId":%d}
								""".formatted(managerEmail, branchId));
		JsonNode managerLogin = postJson("/auth/login", null, """
								{"email":"%s","password":"manager-pass-123"}
								""".formatted(managerEmail));
		String managerToken = managerLogin.path("jwt").asText();
		mockMvc.perform(get("/api/inventories/branch/" + otherBranch.path("id").asLong())
						.header("Authorization", bearer(managerToken)))
				.andExpect(status().isForbidden());
		mockMvc.perform(post("/api/employees/branch/" + otherBranch.path("id").asLong())
						.header("Authorization", bearer(managerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"fullName":"Out of branch","email":"out-of-branch@example.test","password":"cashier-pass-123","role":"ROLE_BRANCH_CASHIER"}
								"""))
				.andExpect(status().isForbidden());
		mockMvc.perform(patch("/api/products/" + product.path("id").asLong())
						.header("Authorization", bearer(managerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"name\":\"Unauthorized catalog edit\"}"))
				.andExpect(status().isForbidden());
		mockMvc.perform(put("/api/branches/" + branchId)
						.header("Authorization", bearer(managerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"name\":\"Unauthorized branch edit\"}"))
				.andExpect(status().isForbidden());
		mockMvc.perform(put("/api/stores/" + storeId)
						.header("Authorization", bearer(managerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"brand\":\"Unauthorized store edit\"}"))
				.andExpect(status().isForbidden());

		String storeManagerEmail = "store-manager-" + UUID.randomUUID() + "@example.test";
		JsonNode storeManager = postJson("/api/employees/store/" + storeId, ownerToken, """
								{"fullName":"Test Store Manager","email":"%s","password":"store-manager-pass-123","role":"ROLE_STORE_MANAGER"}
								""".formatted(storeManagerEmail));
		JsonNode storeManagerLogin = postJson("/auth/login", null, """
								{"email":"%s","password":"store-manager-pass-123"}
								""".formatted(storeManagerEmail));
		String storeManagerToken = storeManagerLogin.path("jwt").asText();
		mockMvc.perform(get("/api/branches/store/" + storeId)
						.header("Authorization", bearer(storeManagerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2));
		mockMvc.perform(put("/api/branches/" + otherBranch.path("id").asLong())
						.header("Authorization", bearer(storeManagerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"name\":\"Second Branch Updated\"}"))
				.andExpect(status().isOk());
		mockMvc.perform(post("/api/employees/store/" + storeId)
						.header("Authorization", bearer(storeManagerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"fullName":"Another Store Manager","email":"another-store-manager@example.test","password":"store-manager-pass-123","role":"ROLE_STORE_MANAGER"}
								"""))
				.andExpect(status().isForbidden());

		String managedCashierEmail = "managed-cashier-" + UUID.randomUUID() + "@example.test";
		JsonNode managedCashier = postJson("/api/employees/branch/" + branchId, managerToken, """
								{"fullName":"Managed Cashier","email":"%s","password":"cashier-pass-123","role":"ROLE_BRANCH_CASHIER"}
								""".formatted(managedCashierEmail));
		mockMvc.perform(patch("/api/employees/" + managedCashier.path("id").asLong() + "/password")
						.header("Authorization", bearer(managerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"newPassword\":\"cashier-new-pass-123\"}"))
				.andExpect(status().isOk());
		JsonNode managedCashierLogin = postJson("/auth/login", null, """
								{"email":"%s","password":"cashier-new-pass-123"}
								""".formatted(managedCashierEmail));
		String managedCashierToken = managedCashierLogin.path("jwt").asText();
		mockMvc.perform(delete("/api/employees/" + managedCashier.path("id").asLong())
						.header("Authorization", bearer(managerToken)))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/employees/branch/" + branchId + "?userRole=ROLE_BRANCH_CASHIER")
						.header("Authorization", bearer(managerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].active").value(false));
		mockMvc.perform(get("/api/users/profile")
						.header("Authorization", bearer(managedCashierToken)))
				.andExpect(status().isUnauthorized());
		mockMvc.perform(post("/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\":\"%s\",\"password\":\"cashier-new-pass-123\"}".formatted(managedCashierEmail)))
				.andExpect(status().isUnauthorized());

		mockMvc.perform(post("/api/inventories")
						.header("Authorization", bearer(ownerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"branchId":%d,"productId":%d,"quantity":4}
								""".formatted(branchId, product.path("id").asLong())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.quantity").value(4));

		JsonNode customer = postJson("/api/customers", ownerToken, """
								{"fullName":"Taylor Customer","email":"customer@example.test","phone":"555-0102"}
								""");

		String cashierEmail = "cashier-" + UUID.randomUUID() + "@example.test";
		JsonNode employee = postJson("/api/employees/branch/" + branchId, ownerToken, """
								{"fullName":"Test Cashier","email":"%s","password":"cashier-pass-123","role":"ROLE_BRANCH_CASHIER"}
								""".formatted(cashierEmail));
		assertTrue(employee.path("password").isMissingNode() || employee.path("password").isNull());

		JsonNode login = postJson("/auth/login", null, """
								{"email":"%s","password":"cashier-pass-123"}
								""".formatted(cashierEmail));
		String cashierToken = login.path("jwt").asText();
		postJson("/api/shift-reports/start", cashierToken, "{}");

		JsonNode order = postJson("/api/orders", cashierToken, """
								{"paymentType":"CASH","customerId":%d,"discountType":"PERCENTAGE","discountValue":10,"note":"Test cashier sale","items":[{"productId":%d,"quantity":2}]}
								""".formatted(customer.path("id").asLong(), product.path("id").asLong()));
		assertEquals(30.0, order.path("subtotalAmount").asDouble());
		assertEquals(3.0, order.path("discountAmount").asDouble());
		assertEquals(27.0, order.path("totalAmount").asDouble());
		assertEquals("Test cashier sale", order.path("note").asText());
		assertEquals("COMPLETED", order.path("status").asText());
		mockMvc.perform(get("/api/shift-reports/current")
						.header("Authorization", bearer(cashierToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalSales").value(27.0))
				.andExpect(jsonPath("$.totalOrders").value(1));

		MvcResult inventoryResult = mockMvc.perform(get("/api/inventories/branch/" + branchId)
						.header("Authorization", bearer(cashierToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].quantity").value(2))
				.andReturn();
		long inventoryId = body(inventoryResult).get(0).path("id").asLong();

		mockMvc.perform(post("/api/refunds")
						.header("Authorization", bearer(cashierToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"orderId":%d,"productId":%d,"quantity":1,"returnToStock":true,"reason":"Customer return"}
								""".formatted(order.path("id").asLong(), product.path("id").asLong())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.amount").value(13.5))
				.andExpect(jsonPath("$.quantity").value(1));

		mockMvc.perform(post("/api/refunds")
						.header("Authorization", bearer(cashierToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"orderId":%d,"productId":%d,"quantity":2,"returnToStock":false}
								""".formatted(order.path("id").asLong(), product.path("id").asLong())))
				.andExpect(status().isConflict());

		mockMvc.perform(patch("/api/shift-reports/end")
						.header("Authorization", bearer(cashierToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalRefunds").value(13.5))
				.andExpect(jsonPath("$.netSale").value(13.5));
		mockMvc.perform(get("/api/shift-reports/current")
						.header("Authorization", bearer(cashierToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.shiftEnd").isNotEmpty())
				.andExpect(jsonPath("$.totalOrders").value(1));

		mockMvc.perform(put("/api/inventories/" + inventoryId)
						.header("Authorization", bearer(cashierToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"branchId":%d,"productId":%d,"quantity":10}
								""".formatted(branchId, product.path("id").asLong())))
				.andExpect(status().isForbidden());

		mockMvc.perform(get("/api/inventories/branch/" + branchId)
						.header("Authorization", bearer(cashierToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].quantity").value(3));

		mockMvc.perform(get("/api/orders/branch/" + branchId)
						.header("Authorization", bearer(cashierToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].customer.fullName").value("Taylor Customer"));

		mockMvc.perform(put("/api/stores/" + storeId)
						.header("Authorization", bearer(ownerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"description\":\"Owner updated the store.\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.description").value("Owner updated the store."));
		Store legacyStore = storeRepository.findById(storeId).orElseThrow();
		legacyStore.setStatus(null);
		storeRepository.save(legacyStore);
		mockMvc.perform(get("/api/stores/" + storeId)
						.header("Authorization", bearer(ownerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("ACTIVE"));
		mockMvc.perform(get("/api/branches/store/" + storeId)
						.header("Authorization", bearer(ownerToken)))
				.andExpect(status().isOk());

		mockMvc.perform(put("/api/stores/" + storeId + "/moderate?storeStatus=BLOCKED")
						.header("Authorization", bearer(platformAdminToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("BLOCKED"));
		mockMvc.perform(get("/api/branches/store/" + storeId)
						.header("Authorization", bearer(ownerToken)))
				.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/branches/store/" + storeId)
						.header("Authorization", bearer(storeManagerToken)))
				.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/stores/employee")
						.header("Authorization", bearer(storeManagerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("BLOCKED"));
		mockMvc.perform(put("/api/stores/" + storeId)
						.header("Authorization", bearer(ownerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"description\":\"Blocked update\"}"))
				.andExpect(status().isForbidden());
		mockMvc.perform(put("/api/stores/" + storeId + "/moderate?storeStatus=ACTIVE")
						.header("Authorization", bearer(platformAdminToken)))
				.andExpect(status().isOk());
		mockMvc.perform(put("/api/stores/" + storeId + "/moderate?storeStatus=REJECTED")
						.header("Authorization", bearer(platformAdminToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("REJECTED"));
		mockMvc.perform(get("/api/branches/store/" + storeId)
						.header("Authorization", bearer(ownerToken)))
				.andExpect(status().isForbidden());
		mockMvc.perform(put("/api/stores/" + storeId + "/moderate?storeStatus=ACTIVE")
						.header("Authorization", bearer(platformAdminToken)))
				.andExpect(status().isOk());

		mockMvc.perform(patch("/api/users/profile")
						.header("Authorization", bearer(platformAdminToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"fullName\":\"Updated Platform Admin\",\"phone\":\"555-0199\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.fullName").value("Updated Platform Admin"))
				.andExpect(jsonPath("$.password").doesNotExist());
		mockMvc.perform(patch("/api/users/profile/password")
						.header("Authorization", bearer(platformAdminToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"currentPassword\":\"wrong-password\",\"newPassword\":\"new-platform-password\"}"))
				.andExpect(status().isBadRequest());
		mockMvc.perform(patch("/api/users/profile/password")
						.header("Authorization", bearer(platformAdminToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"currentPassword\":\"platform-password-123\",\"newPassword\":\"new-platform-password\"}"))
				.andExpect(status().isNoContent());
		postJson("/auth/login", null, """
								{"email":"%s","password":"new-platform-password"}
								""".formatted(platformAdmin.getEmail()));

		mockMvc.perform(delete("/api/employees/" + storeManager.path("id").asLong())
						.header("Authorization", bearer(ownerToken)))
				.andExpect(status().isOk());

		assertEquals(storeId, branch.path("storeId").asLong());
	}

	@Test
	void developmentSeederCreatesRoleAccountsAndDoesNotOverwriteThem() throws Exception {
		DemoDataSeeder seeder = new DemoDataSeeder(
				userRepository, storeRepository, branchRepository, passwordEncoder, "local-demo-password");
		seeder.seed();
		seeder.seed();

		User owner = userRepository.findByEmail("owner@example.test");
		User platformAdmin = userRepository.findByEmail("platform-admin@example.test");
		User storeManager = userRepository.findByEmail("manager@example.test");
		User branchManager = userRepository.findByEmail("branchmanager@example.test");
		User cashier = userRepository.findByEmail("cashier@example.test");
		assertEquals(UserRole.ROLE_STORE_ADMIN, owner.getRole());
		assertEquals(UserRole.ROLE_ADMIN, platformAdmin.getRole());
		assertEquals(UserRole.ROLE_STORE_MANAGER, storeManager.getRole());
		assertEquals(UserRole.ROLE_BRANCH_MANAGER, branchManager.getRole());
		assertEquals(UserRole.ROLE_BRANCH_CASHIER, cashier.getRole());
		assertTrue(passwordEncoder.matches("local-demo-password", cashier.getPassword()));

		Store demoStore = storeRepository.findByStoreAdminId(owner.getId());
		assertNotNull(demoStore);
		assertEquals(StoreStatus.ACTIVE, demoStore.getStatus());
		assertEquals(1, branchRepository.findByStoreId(demoStore.getId()).size());
		assertEquals(demoStore.getId(), storeManager.getStore().getId());
		assertEquals(demoStore.getId(), branchManager.getStore().getId());
		assertEquals(demoStore.getId(), cashier.getStore().getId());

		String[][] demoAccounts = {
				{"platform-admin@example.test", "ROLE_ADMIN"},
				{"owner@example.test", "ROLE_STORE_ADMIN"},
				{"manager@example.test", "ROLE_STORE_MANAGER"},
				{"branchmanager@example.test", "ROLE_BRANCH_MANAGER"},
				{"cashier@example.test", "ROLE_BRANCH_CASHIER"}
		};
		for (String[] account : demoAccounts) {
			JsonNode login = postJson("/auth/login", null, """
								{"email":"%s","password":"local-demo-password"}
								""".formatted(account[0]));
			assertEquals(account[1], login.path("userDto").path("role").asText());
		}
	}

	private String bearer(String token) {
		return "Bearer " + token;
	}

	private JsonNode postJson(String path, String token, String content) throws Exception {
		MockHttpServletRequestBuilder request = post(path)
				.contentType(MediaType.APPLICATION_JSON)
				.content(content);
		if (token != null) request.header("Authorization", bearer(token));
		return body(mockMvc.perform(request).andExpect(status().isOk()).andReturn());
	}

	private JsonNode body(MvcResult result) throws Exception {
		return objectMapper.readTree(result.getResponse().getContentAsString());
	}
}
