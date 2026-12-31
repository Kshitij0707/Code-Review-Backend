package com.kshitij.aicodereview;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.http.client.ClientHttpRequestFactorySettings;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest(properties = {
		"app.jwt.secret=test-only-jwt-secret-for-integration-tests",
		"spring.ai.model.chat=none",
		"spring.ai.openai.api-key="
})
@AutoConfigureMockMvc
class AiCodeReviewApplicationTests {

	@Autowired
	private MockMvc mockMvc;
	@Autowired
	private ObjectMapper objectMapper;

	@Test
	void contextLoads() {
	}

	@Test
	void configuresSupportedOpenAiTemperatureAndThreeMinuteHttpReadTimeout(
				@Autowired org.springframework.core.env.Environment environment,
				@Autowired ClientHttpRequestFactorySettings httpClientSettings) {
		org.junit.jupiter.api.Assertions.assertEquals("1",
				environment.getProperty("spring.ai.openai.chat.options.temperature"));
		org.junit.jupiter.api.Assertions.assertEquals("1",
				environment.getProperty("spring.ai.retry.max-attempts"));
		org.junit.jupiter.api.Assertions.assertEquals(Duration.ofMillis(180_000), httpClientSettings.readTimeout());
	}

	@Test
	void applicationRestClientBuilderHonorsReadTimeoutBeyondFiveSeconds(
			@Autowired RestClient.Builder restClientBuilder) throws Exception {
		HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/delayed", exchange -> {
			try {
				Thread.sleep(5_500);
				byte[] response = "ok".getBytes(java.nio.charset.StandardCharsets.UTF_8);
				exchange.sendResponseHeaders(200, response.length);
				exchange.getResponseBody().write(response);
			} catch (InterruptedException exception) {
				Thread.currentThread().interrupt();
			} finally {
				exchange.close();
			}
		});
		server.start();
		try {
			String response = restClientBuilder.clone()
					.baseUrl("http://127.0.0.1:" + server.getAddress().getPort())
					.build()
					.get()
					.uri("/delayed")
					.retrieve()
					.body(String.class);
			org.junit.jupiter.api.Assertions.assertEquals("ok", response);
		} finally {
			server.stop(0);
		}
	}

	@Test
	void openApiDocumentIsAvailable() throws Exception {
		mockMvc.perform(get("/v3/api-docs"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.info.title").value("AI Code Review API"))
				.andExpect(jsonPath("$.paths['/api/auth/register'].post").exists())
				.andExpect(jsonPath("$.paths['/api/reviews/zip'].post").exists())
				.andExpect(jsonPath("$.paths['/api/reviews/github'].post").exists())
				.andExpect(jsonPath("$.paths['/api/reviews/{reviewId}/status'].get").exists())
				.andExpect(jsonPath("$.paths['/api/reviews/{reviewId}'].get").exists())
				.andExpect(jsonPath("$.paths['/api/reviews'].get").exists())
				.andExpect(jsonPath("$.paths['/api/reviews/{reviewId}'].delete").exists())
				.andExpect(jsonPath("$.paths['/api/reviews/{reviewId}/export'].get").exists())
				.andExpect(jsonPath("$.paths['/api/ai/reviews'].post").exists())
				.andExpect(jsonPath("$.paths['/api/users/me'].get").exists())
				.andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"));
	}

	@Test
	void registrationLoginProfileAndLogoutFlow() throws Exception {
		String email = "auth-" + UUID.randomUUID() + "@example.com";
		String password = "StrongPassword123";
		String registration = objectMapper.writeValueAsString(java.util.Map.of(
				"name", "Integration User", "email", email, "password", password));

		MvcResult registrationResult = mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON).content(registration))
				.andExpect(status().isCreated())
				.andReturn();
		String accessToken = objectMapper.readTree(registrationResult.getResponse().getContentAsString())
				.path("accessToken").asText();

		mockMvc.perform(get("/api/users/me"))
				.andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/users/me").header("Authorization", "Bearer " + accessToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.email").value(email));

		mockMvc.perform(post("/api/auth/logout").header("Authorization", "Bearer " + accessToken))
				.andExpect(status().isNoContent());
		mockMvc.perform(get("/api/users/me").header("Authorization", "Bearer " + accessToken))
				.andExpect(status().isUnauthorized());

		MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(java.util.Map.of("email", email, "password", password))))
				.andExpect(status().isOk())
				.andReturn();
		JsonNode loginResponse = objectMapper.readTree(loginResult.getResponse().getContentAsString());
		mockMvc.perform(get("/api/users/me")
				.header("Authorization", "Bearer " + loginResponse.path("accessToken").asText()))
				.andExpect(status().isOk());
	}

	@Test
	void submittedReviewProcessesAsynchronouslyAndPersistsPartialResultsWithoutLiveAi() throws Exception {
		String email = "review-" + UUID.randomUUID() + "@example.com";
		String password = "StrongPassword123";
		String registration = objectMapper.writeValueAsString(java.util.Map.of(
				"name", "Review User", "email", email, "password", password));
		MvcResult registrationResult = mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON).content(registration))
				.andExpect(status().isCreated()).andReturn();
		String accessToken = objectMapper.readTree(registrationResult.getResponse().getContentAsString())
				.path("accessToken").asText();
		String submission = objectMapper.writeValueAsString(java.util.Map.of(
				"filename", "Main.java", "code", "class Main { void run() {} }"));
		MvcResult submissionResult = mockMvc.perform(post("/api/reviews")
				.header("Authorization", "Bearer " + accessToken)
				.contentType(MediaType.APPLICATION_JSON).content(submission))
				.andExpect(status().isCreated()).andReturn();
		String reviewId = objectMapper.readTree(submissionResult.getResponse().getContentAsString())
				.path("id").asText();

		JsonNode reviewStatus = null;
		for (int attempt = 0; attempt < 100; attempt++) {
			MvcResult statusResult = mockMvc.perform(get("/api/reviews/{reviewId}/status", reviewId)
					.header("Authorization", "Bearer " + accessToken))
					.andExpect(status().isOk()).andReturn();
			reviewStatus = objectMapper.readTree(statusResult.getResponse().getContentAsString());
			String currentStatus = reviewStatus.path("status").asText();
			if ("COMPLETED".equals(currentStatus) || "PARTIAL".equals(currentStatus)
					|| "FAILED".equals(currentStatus)) {
				break;
			}
			Thread.sleep(100);
		}
		org.junit.jupiter.api.Assertions.assertNotNull(reviewStatus);
		org.junit.jupiter.api.Assertions.assertEquals("PARTIAL", reviewStatus.path("status").asText());

		mockMvc.perform(get("/api/reviews/{reviewId}", reviewId)
				.header("Authorization", "Bearer " + accessToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.complexity.totalFiles").value(1))
				.andExpect(jsonPath("$.files[0].relativePath").value("Main.java"))
				.andExpect(jsonPath("$.engines[?(@.engine == 'COMPLEXITY')]").isNotEmpty())
				.andExpect(jsonPath("$.engines[?(@.engine == 'AI_REVIEW' && @.status == 'FAILED')]").isNotEmpty());

		mockMvc.perform(get("/api/reviews").param("title", "Main").param("status", "PARTIAL")
				.header("Authorization", "Bearer " + accessToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].id").value(reviewId));
		mockMvc.perform(get("/api/reviews/{reviewId}/export", reviewId).param("format", "markdown")
				.header("Authorization", "Bearer " + accessToken))
				.andExpect(status().isOk())
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
						.string("Content-Disposition", org.hamcrest.Matchers.containsString(".markdown")))
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
						.string(org.hamcrest.Matchers.containsString("Main.java")));
		mockMvc.perform(get("/api/reviews/{reviewId}/export", reviewId).param("format", "html")
				.header("Authorization", "Bearer " + accessToken))
				.andExpect(status().isOk())
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
						.contentTypeCompatibleWith("text/html"));
		mockMvc.perform(get("/api/reviews/{reviewId}/export", reviewId).param("format", "pdf")
				.header("Authorization", "Bearer " + accessToken))
				.andExpect(status().isOk())
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
						.contentTypeCompatibleWith("application/pdf"));
		mockMvc.perform(delete("/api/reviews/{reviewId}", reviewId)
				.header("Authorization", "Bearer " + accessToken))
				.andExpect(status().isNoContent());
		mockMvc.perform(get("/api/reviews/{reviewId}", reviewId)
				.header("Authorization", "Bearer " + accessToken))
				.andExpect(status().isNotFound());
	}

}
