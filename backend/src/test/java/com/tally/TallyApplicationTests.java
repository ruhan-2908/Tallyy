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
import static org.junit.jupiter.api.Assertions.assertNull;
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

		String branchManagerToken = managerToken;
		mockMvc.perform(post("/api/refunds")
						.header("Authorization", bearer(cashierToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"orderId":%d,"productId":%d,"quantity":1,"returnToStock":true,"reason":"Cashier refund attempt"}
								""".formatted(order.path("id").asLong(), product.path("id").asLong())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.amount").value(13.5))
				.andExpect(jsonPath("$.quantity").value(1));
		mockMvc.perform(get("/api/shift-reports/current")
						.header("Authorization", bearer(cashierToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalRefunds").value(13.5))
				.andExpect(jsonPath("$.netSale").value(13.5));

		mockMvc.perform(post("/api/refunds")
						.header("Authorization", bearer(branchManagerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"orderId":%d,"productId":%d,"quantity":1,"returnToStock":true,"reason":"Customer return"}
								""".formatted(order.path("id").asLong(), product.path("id").asLong())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.amount").value(13.5))
				.andExpect(jsonPath("$.quantity").value(1));

		mockMvc.perform(post("/api/refunds")
						.header("Authorization", bearer(branchManagerToken))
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
				.andExpect(jsonPath("$[0].quantity").value(4));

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
	void cashiersCanRefundOnlyOrdersAtTheirAssignedBranch() throws Exception {
		StoreFixture fixture = createActiveStoreFixture();
		long otherBranchId = createBranch(fixture, "Other Refund Branch");
		long productId = createProductWithInventory(
				fixture, otherBranchId, "CASHIER-REFUND-" + UUID.randomUUID(), 2);
		long customerId = createCustomerId(fixture);
		String cashierToken = createCashierToken(fixture);
		postJson("/api/shift-reports/start", cashierToken, "{}");
		String otherBranchManagerEmail = "other-branch-manager-" + UUID.randomUUID() + "@example.test";
		postJson("/api/employees/store/" + fixture.storeId(), fixture.ownerToken(), """
				{"fullName":"Other Branch Manager","email":"%s","password":"branch-manager-pass-123","role":"ROLE_BRANCH_MANAGER","branchId":%d}
				""".formatted(otherBranchManagerEmail, otherBranchId));
		String otherBranchManagerToken = login(otherBranchManagerEmail, "branch-manager-pass-123");
		JsonNode otherBranchOrder = postJson("/api/orders", otherBranchManagerToken, """
				{"branchId":%d,"customerId":%d,"paymentType":"CASH","items":[{"productId":%d,"quantity":1}]}
				""".formatted(otherBranchId, customerId, productId));

		mockMvc.perform(post("/api/refunds")
						.header("Authorization", bearer(cashierToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"orderId":%d,"productId":%d,"quantity":1,"returnToStock":false}
								""".formatted(otherBranchOrder.path("id").asLong(), productId)))
				.andExpect(status().isForbidden());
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

	@Test
	void shiftReportsCanSummarizeTheSameProductsForMultipleCashiers() throws Exception {
		StoreFixture fixture = createActiveStoreFixture();
		long productId = createProductWithInventory(fixture, fixture.branchId(), "SHIFT-" + UUID.randomUUID(), 20);
		long customerId = createCustomerId(fixture);
		String firstCashier = createCashierToken(fixture);
		String secondCashier = createCashierToken(fixture);

		for (String token : new String[]{firstCashier, secondCashier}) {
			postJson("/api/shift-reports/start", token, "{}");
			postJson("/api/orders", token, """
					{"branchId":%d,"customerId":%d,"paymentType":"CASH","items":[{"productId":%d,"quantity":1}]}
					""".formatted(fixture.branchId(), customerId, productId));
			mockMvc.perform(get("/api/shift-reports/current")
							.header("Authorization", bearer(token)))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.totalOrders").value(1))
					.andExpect(jsonPath("$.topSellingProducts[0].id").value(productId));
			mockMvc.perform(patch("/api/shift-reports/end")
							.header("Authorization", bearer(token)))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.paymentSummaries[0].type").value("CASH"))
					.andExpect(jsonPath("$.topSellingProducts[0].id").value(productId));
		}
	}

	@Test
	void storeOperatorsCanSellOnlyWithinTheirStoreAndBlockedStoresCannotSellOrStartShifts() throws Exception {
		StoreFixture fixture = createActiveStoreFixture();
		long productId = createProductWithInventory(fixture, fixture.branchId(), "SALE-" + UUID.randomUUID(), 20);
		long customerId = createCustomerId(fixture);
		String ownerToken = fixture.ownerToken();
		String managerToken = createStoreManagerToken(fixture);

		postJson("/api/orders", ownerToken, """
				{"branchId":%d,"customerId":%d,"paymentType":"CASH","items":[{"productId":%d,"quantity":1}]}
				""".formatted(fixture.branchId(), customerId, productId));
		postJson("/api/orders", managerToken, """
				{"branchId":%d,"customerId":%d,"paymentType":"CASH","items":[{"productId":%d,"quantity":1}]}
				""".formatted(fixture.branchId(), customerId, productId));

		StoreFixture otherStore = createActiveStoreFixture();
		mockMvc.perform(post("/api/orders")
						.header("Authorization", bearer(ownerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"branchId":%d,"customerId":%d,"paymentType":"CASH","items":[{"productId":%d,"quantity":1}]}
								""".formatted(otherStore.branchId(), customerId, productId)))
				.andExpect(status().isForbidden());

		String cashierToken = createCashierToken(fixture);
		postJson("/api/shift-reports/start", cashierToken, "{}");
		String adminToken = createPlatformAdminToken();
		mockMvc.perform(put("/api/stores/" + fixture.storeId() + "/moderate?storeStatus=BLOCKED")
						.header("Authorization", bearer(adminToken)))
				.andExpect(status().isOk());
		mockMvc.perform(post("/api/orders")
						.header("Authorization", bearer(cashierToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"branchId":%d,"customerId":%d,"paymentType":"CASH","items":[{"productId":%d,"quantity":1}]}
								""".formatted(fixture.branchId(), customerId, productId)))
				.andExpect(status().isForbidden());
		mockMvc.perform(post("/api/shift-reports/start")
						.header("Authorization", bearer(cashierToken)))
				.andExpect(status().isForbidden());
		mockMvc.perform(patch("/api/shift-reports/end")
						.header("Authorization", bearer(cashierToken)))
				.andExpect(status().isOk());
	}

	@Test
	void ordersRequireRegisteredCustomersAndOwnersDoNotNeedShifts() throws Exception {
		StoreFixture fixture = createActiveStoreFixture();
		long productId = createProductWithInventory(fixture, fixture.branchId(), "CUSTOMER-REQUIRED-" + UUID.randomUUID(), 3);

		mockMvc.perform(post("/api/orders")
						.header("Authorization", bearer(fixture.ownerToken()))
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"branchId":%d,"paymentType":"CASH","items":[{"productId":%d,"quantity":1}]}
								""".formatted(fixture.branchId(), productId)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("Select a registered customer before placing the order."));
		mockMvc.perform(get("/api/inventories/branch/" + fixture.branchId() + "/product/" + productId)
						.header("Authorization", bearer(fixture.ownerToken())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.quantity").value(3));

		long customerId = createCustomerId(fixture);
		mockMvc.perform(post("/api/orders")
						.header("Authorization", bearer(fixture.ownerToken()))
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"branchId":%d,"customerId":%d,"paymentType":"CASH","items":[{"productId":%d,"quantity":1}]}
								""".formatted(fixture.branchId(), customerId, productId)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.customer.id").value(customerId));
		mockMvc.perform(get("/api/inventories/branch/" + fixture.branchId() + "/product/" + productId)
						.header("Authorization", bearer(fixture.ownerToken())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.quantity").value(2));
	}

	@Test
	void cashiersNeedAnOpenShiftForSalesAndRefunds() throws Exception {
		StoreFixture fixture = createActiveStoreFixture();
		long productId = createProductWithInventory(fixture, fixture.branchId(), "SHIFT-REQUIRED-" + UUID.randomUUID(), 6);
		long customerId = createCustomerId(fixture);
		JsonNode ownerOrder = postJson("/api/orders", fixture.ownerToken(), """
				{"branchId":%d,"customerId":%d,"paymentType":"CASH","items":[{"productId":%d,"quantity":1}]}
				""".formatted(fixture.branchId(), customerId, productId));
		String cashierToken = createCashierToken(fixture);

		mockMvc.perform(post("/api/refunds")
						.header("Authorization", bearer(cashierToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"orderId":%d,"productId":%d,"quantity":1,"returnToStock":true}
								""".formatted(ownerOrder.path("id").asLong(), productId)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.message").value("Start your shift before making sales or refunds."));
		mockMvc.perform(post("/api/orders")
						.header("Authorization", bearer(cashierToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"branchId":%d,"customerId":%d,"paymentType":"CASH","items":[{"productId":%d,"quantity":1}]}
								""".formatted(fixture.branchId(), customerId, productId)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.message").value("Start your shift before making sales or refunds."));
		mockMvc.perform(get("/api/inventories/branch/" + fixture.branchId() + "/product/" + productId)
						.header("Authorization", bearer(cashierToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.quantity").value(5));

		postJson("/api/shift-reports/start", cashierToken, "{}");
		JsonNode cashierOrder = postJson("/api/orders", cashierToken, """
				{"branchId":%d,"customerId":%d,"paymentType":"CASH","items":[{"productId":%d,"quantity":1}]}
				""".formatted(fixture.branchId(), customerId, productId));
		mockMvc.perform(patch("/api/shift-reports/end")
						.header("Authorization", bearer(cashierToken)))
				.andExpect(status().isOk());

		mockMvc.perform(post("/api/refunds")
						.header("Authorization", bearer(cashierToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"orderId":%d,"productId":%d,"quantity":1,"returnToStock":true}
								""".formatted(cashierOrder.path("id").asLong(), productId)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.message").value("Start your shift before making sales or refunds."));
		mockMvc.perform(post("/api/orders")
						.header("Authorization", bearer(cashierToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"branchId":%d,"customerId":%d,"paymentType":"CASH","items":[{"productId":%d,"quantity":1}]}
								""".formatted(fixture.branchId(), customerId, productId)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.message").value("Start your shift before making sales or refunds."));
		mockMvc.perform(get("/api/inventories/branch/" + fixture.branchId() + "/product/" + productId)
						.header("Authorization", bearer(cashierToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.quantity").value(4));
	}

	@Test
	void cashiersCanStartAnotherShiftAfterClosingTheFirstOne() throws Exception {
		StoreFixture fixture = createActiveStoreFixture();
		String cashierToken = createCashierToken(fixture);
		JsonNode firstShift = postJson("/api/shift-reports/start", cashierToken, "{}");
		mockMvc.perform(post("/api/shift-reports/start")
						.header("Authorization", bearer(cashierToken)))
				.andExpect(status().isConflict());
		mockMvc.perform(patch("/api/shift-reports/end")
						.header("Authorization", bearer(cashierToken)))
				.andExpect(status().isOk());

		JsonNode secondShift = postJson("/api/shift-reports/start", cashierToken, "{}");
		assertTrue(secondShift.path("id").asLong() != firstShift.path("id").asLong());
		MvcResult currentShift = mockMvc.perform(get("/api/shift-reports/current")
						.header("Authorization", bearer(cashierToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(secondShift.path("id").asLong()))
				.andReturn();
		long cashierId = body(currentShift).path("cashierId").asLong();

		mockMvc.perform(patch("/api/shift-reports/end")
						.header("Authorization", bearer(cashierToken)))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/shift-reports/current")
						.header("Authorization", bearer(cashierToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(secondShift.path("id").asLong()))
				.andExpect(jsonPath("$.shiftEnd").isNotEmpty());
		mockMvc.perform(get("/api/shift-reports/cashier/" + cashierId + "/by-date?date=" + java.time.LocalDate.now())
						.header("Authorization", bearer(cashierToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(secondShift.path("id").asLong()));
	}

	@Test
	void branchDeletionPreservesUsersAndRejectsBranchesWithOperationalData() throws Exception {
		StoreFixture fixture = createActiveStoreFixture();
		long productId = createProductWithInventory(fixture, fixture.branchId(), "DELETE-" + UUID.randomUUID(), 5);
		long customerId = createCustomerId(fixture);
		String cashierEmail = "branch-delete-cashier-" + UUID.randomUUID() + "@example.test";
		postJson("/api/employees/branch/" + fixture.branchId(), fixture.ownerToken(), """
				{"fullName":"Branch Delete Cashier","email":"%s","password":"cashier-pass-123","role":"ROLE_BRANCH_CASHIER"}
				""".formatted(cashierEmail));
		String cashierToken = login(cashierEmail, "cashier-pass-123");
		postJson("/api/shift-reports/start", cashierToken, "{}");
		postJson("/api/orders", cashierToken, """
				{"branchId":%d,"customerId":%d,"paymentType":"CASH","items":[{"productId":%d,"quantity":1}]}
				""".formatted(fixture.branchId(), customerId, productId));

		MvcResult blockedDelete = mockMvc.perform(delete("/api/branches/" + fixture.branchId())
						.header("Authorization", bearer(fixture.ownerToken())))
				.andExpect(status().isConflict())
				.andReturn();
		String reason = body(blockedDelete).path("message").asText().toLowerCase();
		assertTrue(reason.contains("employee"));
		assertTrue(reason.contains("order"));
		assertTrue(reason.contains("inventory"));

		long emptyBranchId = createBranch(fixture, "Empty Branch");
		String managerEmail = "inactive-branch-manager-" + UUID.randomUUID() + "@example.test";
		JsonNode manager = postJson("/api/employees/store/" + fixture.storeId(), fixture.ownerToken(), """
				{"fullName":"Inactive Branch Manager","email":"%s","password":"manager-pass-123","role":"ROLE_BRANCH_MANAGER","branchId":%d}
				""".formatted(managerEmail, emptyBranchId));
		mockMvc.perform(delete("/api/employees/" + manager.path("id").asLong())
						.header("Authorization", bearer(fixture.ownerToken())))
				.andExpect(status().isOk());

		mockMvc.perform(delete("/api/branches/" + emptyBranchId)
						.header("Authorization", bearer(fixture.ownerToken())))
				.andExpect(status().isOk());
		User preservedManager = userRepository.findByEmail(managerEmail);
		assertNotNull(preservedManager);
		assertNull(preservedManager.getBranch());
		assertEquals(fixture.storeId(), preservedManager.getStore().getId());
	}

	@Test
	void userAccessDeletionAndLoginErrorsRespectAccountBoundaries() throws Exception {
		StoreFixture first = createActiveStoreFixture();
		StoreFixture second = createActiveStoreFixture();
		String managerToken = createStoreManagerToken(first);
		JsonNode owner = body(mockMvc.perform(get("/api/users/profile")
						.header("Authorization", bearer(first.ownerToken())))
				.andExpect(status().isOk()).andReturn());
		JsonNode otherOwner = body(mockMvc.perform(get("/api/users/profile")
						.header("Authorization", bearer(second.ownerToken())))
				.andExpect(status().isOk()).andReturn());

		mockMvc.perform(get("/api/users/" + owner.path("id").asLong())
						.header("Authorization", bearer(second.ownerToken())))
				.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/users/" + owner.path("id").asLong())
						.header("Authorization", bearer(first.ownerToken())))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/users/" + owner.path("id").asLong())
						.header("Authorization", bearer(createPlatformAdminToken())))
				.andExpect(status().isOk());
		mockMvc.perform(delete("/api/stores/" + first.storeId())
						.header("Authorization", bearer(managerToken)))
				.andExpect(status().isForbidden());
		mockMvc.perform(delete("/api/stores/" + first.storeId())
						.header("Authorization", bearer(first.ownerToken())))
				.andExpect(status().isConflict());
		assertNotNull(otherOwner.path("id"));

		MvcResult unknown = mockMvc.perform(post("/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"missing-%s@example.test","password":"same-password-123"}
								""".formatted(UUID.randomUUID())))
				.andExpect(status().isUnauthorized()).andReturn();
		MvcResult wrongPassword = mockMvc.perform(post("/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"%s","password":"wrong-password-123"}
								""".formatted(firstOwnerEmail(first))))
				.andExpect(status().isUnauthorized()).andReturn();
		assertEquals(body(unknown).path("message").asText(), body(wrongPassword).path("message").asText());
	}

	@Test
	void clientErrorsAndMissingInventoryUseCorrectHttpStatusesAndRoute() throws Exception {
		StoreFixture fixture = createActiveStoreFixture();
		long productId = createProductWithInventory(fixture, fixture.branchId(), "API-" + UUID.randomUUID(), 1);
		String token = fixture.ownerToken();

		mockMvc.perform(get("/api/orders/branch/" + fixture.branchId() + "?paymentType=NOT_A_PAYMENT")
						.header("Authorization", bearer(token)))
				.andExpect(status().isBadRequest());
		mockMvc.perform(get("/api/unknown-endpoint")
						.header("Authorization", bearer(token)))
				.andExpect(status().isNotFound());
		mockMvc.perform(get("/api/cutomers")
						.header("Authorization", bearer(token)))
				.andExpect(status().isNotFound());
		mockMvc.perform(get("/api/users/999999")
						.header("Authorization", bearer(token)))
				.andExpect(status().isNotFound());
		mockMvc.perform(delete("/api/stores")
						.header("Authorization", bearer(token)))
				.andExpect(status().isMethodNotAllowed());
		mockMvc.perform(get("/api/inventories/branch/" + fixture.branchId() + "/product/" + productId)
						.header("Authorization", bearer(token)))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/inventories/branch/" + fixture.branchId() + "/product/999999")
						.header("Authorization", bearer(token)))
				.andExpect(status().isNotFound());
	}

	@Test
	void productCustomerAndCategoryDeletionPreserveLinkedHistory() throws Exception {
		StoreFixture fixture = createActiveStoreFixture();
		String token = fixture.ownerToken();
		JsonNode category = postJson("/api/categories", token, """
				{"name":"History Category","storeId":%d}
				""".formatted(fixture.storeId()));
		String sku = "SOLD-" + UUID.randomUUID();
		JsonNode product = postJson("/api/products", token, """
				{"name":"Sold Product","sku":"%s","mrp":10,"sellingPrice":10,"categoryId":%d,"storeId":%d}
				""".formatted(sku, category.path("id").asLong(), fixture.storeId()));
		long productId = product.path("id").asLong();
		postJson("/api/inventories", token, """
				{"branchId":%d,"productId":%d,"quantity":3}
				""".formatted(fixture.branchId(), productId));
		JsonNode customer = postJson("/api/customers", token, """
				{"fullName":"Phone Search Customer","phone":"555-123-4567"}
				""");
		assertTrue(customer.path("createdAt").isTextual());
		String cashierToken = createCashierToken(fixture);
		postJson("/api/shift-reports/start", cashierToken, "{}");
		JsonNode order = postJson("/api/orders", cashierToken, """
				{"branchId":%d,"customerId":%d,"paymentType":"CASH","items":[{"productId":%d,"quantity":1}]}
				""".formatted(fixture.branchId(), customer.path("id").asLong(), productId));

		mockMvc.perform(get("/api/customers/search?q=123-4567")
						.header("Authorization", bearer(token)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].id").value(customer.path("id").asLong()));
		mockMvc.perform(delete("/api/customers/" + customer.path("id").asLong())
						.header("Authorization", bearer(token)))
				.andExpect(status().isConflict());
		mockMvc.perform(delete("/api/categories/" + category.path("id").asLong())
						.header("Authorization", bearer(token)))
				.andExpect(status().isConflict());
		mockMvc.perform(delete("/api/products/" + productId)
						.header("Authorization", bearer(token)))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/products/store/" + fixture.storeId())
						.header("Authorization", bearer(token)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[?(@.id == " + productId + ")]").doesNotExist());
		mockMvc.perform(get("/api/products/store/" + fixture.storeId() + "/search?keyword=Sold")
						.header("Authorization", bearer(token)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$").isEmpty());
		mockMvc.perform(get("/api/orders/" + order.path("id").asLong())
						.header("Authorization", bearer(token)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.items[0].productDto.name").value("Sold Product"));
		mockMvc.perform(post("/api/orders")
						.header("Authorization", bearer(cashierToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"branchId":%d,"customerId":%d,"paymentType":"CASH","items":[{"productId":%d,"quantity":1}]}
								""".formatted(fixture.branchId(), customer.path("id").asLong(), productId)))
				.andExpect(status().isNotFound());

		JsonNode unsold = postJson("/api/products", token, """
				{"name":"Never Sold","sku":"UNSOLD-%s","mrp":10,"sellingPrice":8,"categoryId":%d,"storeId":%d}
				""".formatted(UUID.randomUUID(), category.path("id").asLong(), fixture.storeId()));
		postJson("/api/inventories", token, """
				{"branchId":%d,"productId":%d,"quantity":2}
				""".formatted(fixture.branchId(), unsold.path("id").asLong()));
		mockMvc.perform(delete("/api/products/" + unsold.path("id").asLong())
						.header("Authorization", bearer(token)))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/inventories/branch/" + fixture.branchId() + "/product/" + unsold.path("id").asLong())
						.header("Authorization", bearer(token)))
				.andExpect(status().isNotFound());

		mockMvc.perform(post("/api/products")
						.header("Authorization", bearer(token))
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"name":"Missing prices","sku":"MISSING-%s","categoryId":%d,"storeId":%d}
								""".formatted(UUID.randomUUID(), category.path("id").asLong(), fixture.storeId())))
				.andExpect(status().isBadRequest());
		mockMvc.perform(post("/api/products")
						.header("Authorization", bearer(token))
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"name":"Invalid prices","sku":"INVALID-%s","mrp":5,"sellingPrice":6,"categoryId":%d,"storeId":%d}
								""".formatted(UUID.randomUUID(), category.path("id").asLong(), fixture.storeId())))
				.andExpect(status().isBadRequest());
	}

	@Test
	void refundRoundingAdjustsTheLastUnitAndLongValuesPersist() throws Exception {
		StoreFixture fixture = createActiveStoreFixture();
		String token = fixture.ownerToken();
		JsonNode category = postJson("/api/categories", token, """
				{"name":"Long Text Category","storeId":%d}
				""".formatted(fixture.storeId()));
		String longDescription = "d".repeat(900);
		String longImageUrl = "https://example.test/" + "i".repeat(900);
		JsonNode product = postJson("/api/products", token, """
				{"name":"Discounted Item","sku":"ROUND-%s","mrp":5,"sellingPrice":5,"description":"%s","image":"%s","categoryId":%d,"storeId":%d}
				""".formatted(UUID.randomUUID(), longDescription, longImageUrl, category.path("id").asLong(), fixture.storeId()));
		assertEquals(900, product.path("description").asText().length());
		assertEquals(longImageUrl.length(), product.path("image").asText().length());
		postJson("/api/inventories", token, """
				{"branchId":%d,"productId":%d,"quantity":2}
				""".formatted(fixture.branchId(), product.path("id").asLong()));
		long customerId = createCustomerId(fixture);
		String branchManagerToken = createBranchManagerToken(fixture);
		JsonNode order = postJson("/api/orders", branchManagerToken, """
				{"branchId":%d,"customerId":%d,"paymentType":"CASH","discountType":"RUPEES","discountValue":0.01,"items":[{"productId":%d,"quantity":2}]}
				""".formatted(fixture.branchId(), customerId, product.path("id").asLong()));
		String longReason = "r".repeat(700);
		postJson("/api/refunds", branchManagerToken, """
				{"orderId":%d,"productId":%d,"quantity":1,"returnToStock":false,"reason":"%s"}
				""".formatted(order.path("id").asLong(), product.path("id").asLong(), longReason));
		mockMvc.perform(post("/api/refunds")
						.header("Authorization", bearer(branchManagerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"orderId":%d,"productId":%d,"quantity":1,"returnToStock":false}
								""".formatted(order.path("id").asLong(), product.path("id").asLong())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.amount").value(4.99));
		mockMvc.perform(get("/api/refunds/order/" + order.path("id").asLong())
						.header("Authorization", bearer(branchManagerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].reason").value(longReason));
	}

	@Test
	void platformAdminCanViewStoreRecordsButCannotAccessStoreOperations() throws Exception {
		StoreFixture fixture = createActiveStoreFixture();
		String adminToken = createPlatformAdminToken();
		long productId = createProductWithInventory(fixture, fixture.branchId(), "ADMIN-" + UUID.randomUUID(), 2);

		mockMvc.perform(get("/api/stores/" + fixture.storeId())
						.header("Authorization", bearer(adminToken)))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/branches/store/" + fixture.storeId())
						.header("Authorization", bearer(adminToken)))
				.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/branches/" + fixture.branchId())
						.header("Authorization", bearer(adminToken)))
				.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/products/store/" + fixture.storeId())
						.header("Authorization", bearer(adminToken)))
				.andExpect(status().isForbidden());
		mockMvc.perform(put("/api/stores/" + fixture.storeId() + "/moderate?storeStatus=BLOCKED")
						.header("Authorization", bearer(fixture.ownerToken())))
				.andExpect(status().isForbidden());
		mockMvc.perform(delete("/api/branches/" + fixture.branchId())
						.header("Authorization", bearer(adminToken)))
				.andExpect(status().isForbidden());
		mockMvc.perform(delete("/api/stores/" + fixture.storeId())
						.header("Authorization", bearer(adminToken)))
				.andExpect(status().isForbidden());
		assertTrue(productId > 0);
	}

	@Test
	void onlyStoreOwnerCanDeleteBranches() throws Exception {
		StoreFixture fixture = createActiveStoreFixture();
		String managerToken = createStoreManagerToken(fixture);
		Store store = storeRepository.findById(fixture.storeId()).orElseThrow();
		User manager = userRepository.findByStore(store).stream()
				.filter(user -> user.getRole() == UserRole.ROLE_STORE_MANAGER)
				.findFirst()
				.orElseThrow();

		mockMvc.perform(delete("/api/branches/" + fixture.branchId())
						.header("Authorization", bearer(managerToken)))
				.andExpect(status().isForbidden());
		mockMvc.perform(delete("/api/branches/" + fixture.branchId())
						.header("Authorization", bearer(fixture.ownerToken())))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/branches/" + fixture.branchId())
						.header("Authorization", bearer(fixture.ownerToken())))
				.andExpect(status().isNotFound());
		mockMvc.perform(delete("/api/stores/" + fixture.storeId())
						.header("Authorization", bearer(fixture.ownerToken())))
				.andExpect(status().isOk());
		User deactivatedManager = userRepository.findById(manager.getId()).orElseThrow();
		assertEquals(Boolean.FALSE, deactivatedManager.getActive());
		assertNull(deactivatedManager.getStore());
		assertNull(deactivatedManager.getBranch());
	}

	@Test
	void storeDeletionRequiresStoreCatalogDataToBeRemoved() throws Exception {
		StoreFixture fixture = createActiveStoreFixture();
		JsonNode category = postJson("/api/categories", fixture.ownerToken(), """
				{"name":"Retained Category","storeId":%d}
				""".formatted(fixture.storeId()));
		postJson("/api/products", fixture.ownerToken(), """
				{"name":"Retained Product","sku":"RETAINED-%s","mrp":20,"sellingPrice":10,"categoryId":%d,"storeId":%d}
				""".formatted(UUID.randomUUID(), category.path("id").asLong(), fixture.storeId()));

		mockMvc.perform(delete("/api/branches/" + fixture.branchId())
						.header("Authorization", bearer(fixture.ownerToken())))
				.andExpect(status().isOk());
		mockMvc.perform(delete("/api/stores/" + fixture.storeId())
						.header("Authorization", bearer(fixture.ownerToken())))
				.andExpect(status().isConflict());
		assertTrue(storeRepository.existsById(fixture.storeId()));
	}

	@Test
	void cashierDiscountsAreLimitedToTenPercentInBothForms() throws Exception {
		StoreFixture fixture = createActiveStoreFixture();
		long productId = createProductWithInventory(fixture, fixture.branchId(), "DISCOUNT-" + UUID.randomUUID(), 10);
		long customerId = createCustomerId(fixture);
		String cashierToken = createCashierToken(fixture);
		String managerToken = createStoreManagerToken(fixture);
		postJson("/api/shift-reports/start", cashierToken, "{}");

		postJson("/api/orders", cashierToken, """
				{"branchId":%d,"customerId":%d,"paymentType":"CASH","discountType":"PERCENTAGE","discountValue":10,"items":[{"productId":%d,"quantity":1}]}
				""".formatted(fixture.branchId(), customerId, productId));
		mockMvc.perform(post("/api/orders")
						.header("Authorization", bearer(cashierToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"branchId":%d,"customerId":%d,"paymentType":"CASH","discountType":"PERCENTAGE","discountValue":10.01,"items":[{"productId":%d,"quantity":1}]}
								""".formatted(fixture.branchId(), customerId, productId)))
				.andExpect(status().isForbidden());
		mockMvc.perform(post("/api/orders")
						.header("Authorization", bearer(cashierToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"branchId":%d,"customerId":%d,"paymentType":"CASH","discountType":"RUPEES","discountValue":1.01,"items":[{"productId":%d,"quantity":1}]}
								""".formatted(fixture.branchId(), customerId, productId)))
				.andExpect(status().isForbidden());
		postJson("/api/orders", managerToken, """
				{"branchId":%d,"customerId":%d,"paymentType":"CASH","discountType":"PERCENTAGE","discountValue":20,"items":[{"productId":%d,"quantity":1}]}
				""".formatted(fixture.branchId(), customerId, productId));
		mockMvc.perform(get("/api/inventories/branch/" + fixture.branchId() + "/product/" + productId)
						.header("Authorization", bearer(fixture.ownerToken())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.quantity").value(8));
	}

	@Test
	void cashiersCannotDeleteCustomers() throws Exception {
		StoreFixture fixture = createActiveStoreFixture();
		JsonNode customer = postJson("/api/customers", fixture.ownerToken(), """
				{"fullName":"Protected Customer"}
				""");
		String cashierToken = createCashierToken(fixture);
		mockMvc.perform(delete("/api/customers/" + customer.path("id").asLong())
						.header("Authorization", bearer(cashierToken)))
				.andExpect(status().isForbidden());

		String branchManagerToken = createBranchManagerToken(fixture);
		mockMvc.perform(delete("/api/customers/" + customer.path("id").asLong())
						.header("Authorization", bearer(branchManagerToken)))
				.andExpect(status().isOk());
	}

	@Test
	void cashiersCanOnlyReadTheirOwnShiftReports() throws Exception {
		StoreFixture fixture = createActiveStoreFixture();
		String firstCashierToken = createCashierToken(fixture);
		String secondCashierToken = createCashierToken(fixture);
		postJson("/api/shift-reports/start", firstCashierToken, "{}");
		postJson("/api/shift-reports/start", secondCashierToken, "{}");
		JsonNode firstReport = body(mockMvc.perform(get("/api/shift-reports/current")
						.header("Authorization", bearer(firstCashierToken)))
				.andExpect(status().isOk()).andReturn());
		JsonNode secondReport = body(mockMvc.perform(get("/api/shift-reports/current")
						.header("Authorization", bearer(secondCashierToken)))
				.andExpect(status().isOk()).andReturn());
		long firstCashierId = firstReport.path("cashierId").asLong();
		long secondCashierId = secondReport.path("cashierId").asLong();
		String today = java.time.LocalDate.now().toString();

		mockMvc.perform(get("/api/shift-reports/branch/" + fixture.branchId())
						.header("Authorization", bearer(firstCashierToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].cashierId").value(firstCashierId));
		mockMvc.perform(get("/api/shift-reports/cashier/" + firstCashierId)
						.header("Authorization", bearer(firstCashierToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1));
		mockMvc.perform(get("/api/shift-reports/cashier/" + secondCashierId)
						.header("Authorization", bearer(firstCashierToken)))
				.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/shift-reports/" + firstReport.path("id").asLong())
						.header("Authorization", bearer(firstCashierToken)))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/shift-reports/" + secondReport.path("id").asLong())
						.header("Authorization", bearer(firstCashierToken)))
				.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/shift-reports/cashier/" + firstCashierId + "/by-date?date=" + today)
						.header("Authorization", bearer(firstCashierToken)))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/shift-reports/cashier/" + secondCashierId + "/by-date?date=" + today)
						.header("Authorization", bearer(firstCashierToken)))
				.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/shift-reports/branch/" + fixture.branchId())
						.header("Authorization", bearer(fixture.ownerToken())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2));
	}

	@Test
	void branchManagerLinksFollowMovesAndDeactivationAndPreventDuplicates() throws Exception {
		StoreFixture fixture = createActiveStoreFixture();
		long secondBranchId = createBranch(fixture, "Second Manager Branch");
		String firstManagerEmail = "branch-manager-" + UUID.randomUUID() + "@example.test";
		JsonNode firstManager = postJson("/api/employees/store/" + fixture.storeId(), fixture.ownerToken(), """
				{"fullName":"Branch Manager One","email":"%s","password":"manager-pass-123","role":"ROLE_BRANCH_MANAGER","branchId":%d}
				""".formatted(firstManagerEmail, fixture.branchId()));
		assertTrue(firstManager.path("createdAt").isTextual());

		mockMvc.perform(post("/api/employees/store/" + fixture.storeId())
						.header("Authorization", bearer(fixture.ownerToken()))
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"fullName":"Branch Manager Two","email":"duplicate-%s@example.test","password":"manager-pass-123","role":"ROLE_BRANCH_MANAGER","branchId":%d}
								""".formatted(UUID.randomUUID(), fixture.branchId())))
				.andExpect(status().isConflict());

		mockMvc.perform(put("/api/employees/" + firstManager.path("id").asLong())
						.header("Authorization", bearer(fixture.ownerToken()))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"branchId\":" + secondBranchId + "}"))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/branches/" + fixture.branchId())
						.header("Authorization", bearer(fixture.ownerToken())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.manager").doesNotExist());
		mockMvc.perform(get("/api/branches/" + secondBranchId)
						.header("Authorization", bearer(fixture.ownerToken())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.manager.id").value(firstManager.path("id").asLong()));

		mockMvc.perform(delete("/api/employees/" + firstManager.path("id").asLong())
						.header("Authorization", bearer(fixture.ownerToken())))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/branches/" + secondBranchId)
						.header("Authorization", bearer(fixture.ownerToken())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.manager").doesNotExist());
	}

	@Test
	void shiftReportDateParameterAcceptsDateOnlyValues() throws Exception {
		StoreFixture fixture = createActiveStoreFixture();
		String cashierEmail = "date-cashier-" + UUID.randomUUID() + "@example.test";
		JsonNode cashier = postJson("/api/employees/branch/" + fixture.branchId(), fixture.ownerToken(), """
				{"fullName":"Date Cashier","email":"%s","password":"cashier-pass-123","role":"ROLE_BRANCH_CASHIER"}
				""".formatted(cashierEmail));
		String cashierToken = login(cashierEmail, "cashier-pass-123");
		mockMvc.perform(post("/api/shift-reports/start")
						.header("Authorization", bearer(cashierToken)))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/shift-reports/cashier/" + cashier.path("id").asLong()
						+ "/by-date?date=" + java.time.LocalDate.now())
						.header("Authorization", bearer(fixture.ownerToken())))
				.andExpect(status().isOk());
	}

	@Test
	void storeStaffCanChangeTheirOwnPassword() throws Exception {
		StoreFixture fixture = createActiveStoreFixture();
		String cashierToken = createCashierToken(fixture);

		mockMvc.perform(patch("/api/users/profile/password")
						.header("Authorization", bearer(cashierToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"currentPassword":"cashier-pass-123","newPassword":"cashier-new-pass-123"}
								"""))
				.andExpect(status().isNoContent());
		mockMvc.perform(post("/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"%s","password":"cashier-pass-123"}
								""".formatted(currentUserEmail(cashierToken))))
				.andExpect(status().isUnauthorized());
		mockMvc.perform(post("/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"%s","password":"cashier-new-pass-123"}
								""".formatted(currentUserEmail(cashierToken))))
				.andExpect(status().isOk());
	}

	@Test
	void deactivatedEmployeesCanBeReactivatedWithoutDuplicatingBranchManagers() throws Exception {
		StoreFixture fixture = createActiveStoreFixture();
		String cashierEmail = "reactivate-cashier-" + UUID.randomUUID() + "@example.test";
		JsonNode cashier = postJson("/api/employees/branch/" + fixture.branchId(), fixture.ownerToken(), """
				{"fullName":"Reactivatable Cashier","email":"%s","password":"cashier-pass-123","role":"ROLE_BRANCH_CASHIER"}
				""".formatted(cashierEmail));
		mockMvc.perform(delete("/api/employees/" + cashier.path("id").asLong())
						.header("Authorization", bearer(fixture.ownerToken())))
				.andExpect(status().isOk());
		StoreFixture otherStore = createActiveStoreFixture();
		mockMvc.perform(patch("/api/employees/" + cashier.path("id").asLong() + "/reactivate")
						.header("Authorization", bearer(otherStore.ownerToken())))
				.andExpect(status().isForbidden());
		mockMvc.perform(patch("/api/employees/" + cashier.path("id").asLong() + "/reactivate")
						.header("Authorization", bearer(fixture.ownerToken())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.active").value(true));
		assertNotNull(login(cashierEmail, "cashier-pass-123"));

		String inactiveManagerEmail = "reactivate-manager-" + UUID.randomUUID() + "@example.test";
		JsonNode inactiveManager = postJson("/api/employees/store/" + fixture.storeId(), fixture.ownerToken(), """
				{"fullName":"Inactive Manager","email":"%s","password":"manager-pass-123","role":"ROLE_BRANCH_MANAGER","branchId":%d}
				""".formatted(inactiveManagerEmail, fixture.branchId()));
		mockMvc.perform(delete("/api/employees/" + inactiveManager.path("id").asLong())
						.header("Authorization", bearer(fixture.ownerToken())))
				.andExpect(status().isOk());
		mockMvc.perform(patch("/api/employees/" + inactiveManager.path("id").asLong() + "/reactivate")
						.header("Authorization", bearer(fixture.ownerToken())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.active").value(true));
		mockMvc.perform(get("/api/branches/" + fixture.branchId())
						.header("Authorization", bearer(fixture.ownerToken())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.manager.id").value(inactiveManager.path("id").asLong()));
		mockMvc.perform(delete("/api/employees/" + inactiveManager.path("id").asLong())
						.header("Authorization", bearer(fixture.ownerToken())))
				.andExpect(status().isOk());
		postJson("/api/employees/store/" + fixture.storeId(), fixture.ownerToken(), """
				{"fullName":"Replacement Manager","email":"replacement-%s@example.test","password":"manager-pass-123","role":"ROLE_BRANCH_MANAGER","branchId":%d}
				""".formatted(UUID.randomUUID(), fixture.branchId()));
		mockMvc.perform(patch("/api/employees/" + inactiveManager.path("id").asLong() + "/reactivate")
						.header("Authorization", bearer(fixture.ownerToken())))
				.andExpect(status().isConflict());
	}

	private StoreFixture createActiveStoreFixture() throws Exception {
		String ownerEmail = "owner-" + UUID.randomUUID() + "@example.test";
		String ownerToken = postJson("/auth/signup", null, """
				{"fullName":"Fixture Owner","email":"%s","password":"owner-password-123"}
				""".formatted(ownerEmail)).path("jwt").asText();
		JsonNode storeResponse = postJson("/api/stores", ownerToken,
				"{\"brand\":\"Fixture Store\",\"storeType\":\"Retail\"}");
		long storeId = storeResponse.path("id").asLong();
		Store store = storeRepository.findById(storeId).orElseThrow();
		store.setStatus(StoreStatus.ACTIVE);
		storeRepository.save(store);
		long branchId = createBranch(new StoreFixture(ownerToken, storeId, 0), "Fixture Branch");
		return new StoreFixture(ownerToken, storeId, branchId);
	}

	private long createBranch(StoreFixture fixture, String name) throws Exception {
		return postJson("/api/branches", fixture.ownerToken(), """
				{"name":"%s","address":"Fixture Street","storeId":%d,"workingDays":["Monday"]}
				""".formatted(name, fixture.storeId())).path("id").asLong();
	}

	private long createProductWithInventory(StoreFixture fixture, long branchId, String sku, int quantity)
			throws Exception {
		JsonNode category = postJson("/api/categories", fixture.ownerToken(), """
				{"name":"Fixture Category","storeId":%d}
				""".formatted(fixture.storeId()));
		JsonNode product = postJson("/api/products", fixture.ownerToken(), """
				{"name":"Fixture Product","sku":"%s","mrp":20,"sellingPrice":10,"categoryId":%d,"storeId":%d}
				""".formatted(sku, category.path("id").asLong(), fixture.storeId()));
		postJson("/api/inventories", fixture.ownerToken(), """
				{"branchId":%d,"productId":%d,"quantity":%d}
				""".formatted(branchId, product.path("id").asLong(), quantity));
		return product.path("id").asLong();
	}

	private String createCashierToken(StoreFixture fixture) throws Exception {
		String email = "cashier-" + UUID.randomUUID() + "@example.test";
		postJson("/api/employees/branch/" + fixture.branchId(), fixture.ownerToken(), """
				{"fullName":"Fixture Cashier","email":"%s","password":"cashier-pass-123","role":"ROLE_BRANCH_CASHIER"}
				""".formatted(email));
		return login(email, "cashier-pass-123");
	}

	private long createCustomerId(StoreFixture fixture) throws Exception {
		JsonNode customer = postJson("/api/customers", fixture.ownerToken(), """
				{"fullName":"Fixture Customer %s"}
				""".formatted(UUID.randomUUID()));
		return customer.path("id").asLong();
	}

	private String createStoreManagerToken(StoreFixture fixture) throws Exception {
		String email = "manager-" + UUID.randomUUID() + "@example.test";
		postJson("/api/employees/store/" + fixture.storeId(), fixture.ownerToken(), """
				{"fullName":"Fixture Manager","email":"%s","password":"manager-pass-123","role":"ROLE_STORE_MANAGER"}
				""".formatted(email));
		return login(email, "manager-pass-123");
	}

	private String createBranchManagerToken(StoreFixture fixture) throws Exception {
		String email = "branch-manager-" + UUID.randomUUID() + "@example.test";
		postJson("/api/employees/store/" + fixture.storeId(), fixture.ownerToken(), """
				{"fullName":"Fixture Branch Manager","email":"%s","password":"branch-manager-pass-123","role":"ROLE_BRANCH_MANAGER","branchId":%d}
				""".formatted(email, fixture.branchId()));
		return login(email, "branch-manager-pass-123");
	}

	private String createPlatformAdminToken() throws Exception {
		String email = "admin-" + UUID.randomUUID() + "@example.test";
		User admin = new User();
		admin.setFullName("Fixture Admin");
		admin.setEmail(email);
		admin.setRole(UserRole.ROLE_ADMIN);
		admin.setPassword(passwordEncoder.encode("admin-password-123"));
		admin.setActive(true);
		userRepository.save(admin);
		return login(email, "admin-password-123");
	}

	private String login(String email, String password) throws Exception {
		return postJson("/auth/login", null, """
				{"email":"%s","password":"%s"}
				""".formatted(email, password)).path("jwt").asText();
	}

	private String firstOwnerEmail(StoreFixture fixture) throws Exception {
		MvcResult profile = mockMvc.perform(get("/api/users/profile")
						.header("Authorization", bearer(fixture.ownerToken())))
				.andExpect(status().isOk()).andReturn();
		return body(profile).path("email").asText();
	}

	private String currentUserEmail(String token) throws Exception {
		MvcResult profile = mockMvc.perform(get("/api/users/profile")
						.header("Authorization", bearer(token)))
				.andExpect(status().isOk()).andReturn();
		return body(profile).path("email").asText();
	}

	private record StoreFixture(String ownerToken, long storeId, long branchId) {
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
