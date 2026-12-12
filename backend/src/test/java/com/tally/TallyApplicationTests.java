package com.tally;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class TallyApplicationTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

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

		JsonNode branch = postJson("/api/branches", ownerToken, """
								{"name":"Main Branch","address":"1 Test Street","storeId":%d}
								""".formatted(storeId));
		long branchId = branch.path("id").asLong();

		JsonNode category = postJson("/api/categories", ownerToken, """
								{"name":"Drinks","storeId":%d}
								""".formatted(storeId));

		JsonNode product = postJson("/api/products", ownerToken, """
								{"name":"Water","sku":"INT-%s","mrp":20,"sellingPrice":15,"categoryId":%d,"storeId":%d}
								""".formatted(UUID.randomUUID(), category.path("id").asLong(), storeId));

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

		JsonNode order = postJson("/api/orders", cashierToken, """
								{"paymentType":"CASH","customerId":%d,"items":[{"productId":%d,"quantity":2}]}
								""".formatted(customer.path("id").asLong(), product.path("id").asLong()));
		assertEquals(30.0, order.path("totalAmount").asDouble());
		assertEquals("COMPLETED", order.path("status").asText());

		mockMvc.perform(get("/api/inventories/branch/" + branchId)
						.header("Authorization", bearer(cashierToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].quantity").value(2));

		mockMvc.perform(get("/api/orders/branch/" + branchId)
						.header("Authorization", bearer(cashierToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].customer.fullName").value("Taylor Customer"));

		assertEquals(storeId, branch.path("storeId").asLong());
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
