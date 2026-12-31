package com.kshitij.aicodereview;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayOutputStream;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(properties = {
        "app.jwt.secret=test-only-jwt-secret-for-integration-tests",
        "spring.ai.model.chat=none",
        "spring.ai.openai.api-key="
})
@AutoConfigureMockMvc
class ReviewApiCompletionTests {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void swaggerUiAndOpenApiDescribeBackendContract() throws Exception {
        MvcResult swaggerLanding = mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        String swaggerTarget = java.util.Objects.requireNonNull(swaggerLanding.getResponse().getRedirectedUrl());
        mockMvc.perform(get(swaggerTarget))
                .andExpect(status().isOk());

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/auth/register'].post").exists())
                .andExpect(jsonPath("$.paths['/api/auth/login'].post").exists())
                .andExpect(jsonPath("$.paths['/api/auth/forgot-password'].post").exists())
                .andExpect(jsonPath("$.paths['/api/auth/reset-password'].post").exists())
                .andExpect(jsonPath("$.paths['/api/auth/logout'].post").exists())
                .andExpect(jsonPath("$.paths['/api/users/me'].get").exists())
                .andExpect(jsonPath("$.paths['/api/users/me'].put").exists())
                .andExpect(jsonPath("$.paths['/api/reviews'].post").exists())
                .andExpect(jsonPath("$.paths['/api/reviews'].get").exists())
                .andExpect(jsonPath("$.paths['/api/reviews/zip'].post").exists())
                .andExpect(jsonPath("$.paths['/api/reviews/github'].post").exists())
                .andExpect(jsonPath("$.paths['/api/reviews/{reviewId}/status'].get").exists())
                .andExpect(jsonPath("$.paths['/api/reviews/{reviewId}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/reviews/{reviewId}'].delete").exists())
                .andExpect(jsonPath("$.paths['/api/reviews/{reviewId}/export'].get").exists())
                .andExpect(jsonPath("$.paths['/api/ai/reviews'].post").exists())
                .andExpect(jsonPath("$.components.schemas.ReviewHistoryResponse.properties.content.type")
                        .value("array"))
                .andExpect(jsonPath("$.components.schemas.ReviewDetailsResponse.properties.status.enum[0]")
                        .value("PENDING"))
                .andExpect(jsonPath("$.components.schemas.ReviewDetailsResponse.properties.status.enum[3]")
                        .value("PARTIAL"))
                .andExpect(jsonPath("$.components.schemas.ApiError.properties.status.type").value("integer"))
                .andExpect(jsonPath("$.paths['/api/reviews/{reviewId}/export'].get.responses.200.content['application/pdf'].schema.format")
                        .value("binary"))
                .andExpect(jsonPath("$.paths['/api/reviews/{reviewId}'].get.responses.401.content['application/json'].schema.$ref")
                        .value("#/components/schemas/ApiError"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"));
    }

    @Test
    void passwordResetRoutesArePublicAndReturnEnumerationSafeResponses() throws Exception {
        mockMvc.perform(post("/api/auth/forgot-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(java.util.Map.of("email", "unknown@example.com"))))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.message").value("If an account exists and email delivery is available, password reset instructions will be sent."));

        mockMvc.perform(post("/api/auth/reset-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(java.util.Map.of(
                        "token", "invalid-token", "newPassword", "NewPassword123"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Password reset token is invalid or has expired"));
    }

    @Test
    void allReviewManagementRoutesEnforceUserOwnership() throws Exception {
        String ownerToken = register("owner");
        String otherToken = register("other");
        String uniqueTitle = "ownership-check-" + UUID.randomUUID();
        String request = objectMapper.writeValueAsString(java.util.Map.of(
                "filename", "Boundary.py", "title", uniqueTitle, "code", "def check():\n    return True\n"));
        MvcResult submitted = mockMvc.perform(post("/api/reviews")
                .header("Authorization", bearer(ownerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(request))
                .andExpect(status().isCreated())
                .andReturn();
        String reviewId = objectMapper.readTree(submitted.getResponse().getContentAsString())
                .path("id").asText();

        awaitTerminal(ownerToken, reviewId);
        mockMvc.perform(get("/api/reviews/{reviewId}/status", reviewId)
                .header("Authorization", bearer(otherToken)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/reviews/{reviewId}", reviewId)
                .header("Authorization", bearer(otherToken)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/reviews/{reviewId}/export", reviewId)
                .param("format", "markdown")
                .header("Authorization", bearer(otherToken)))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/reviews/{reviewId}", reviewId)
                .header("Authorization", bearer(otherToken)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/reviews").param("title", uniqueTitle)
                .header("Authorization", bearer(otherToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/api/reviews/{reviewId}", reviewId)
                .header("Authorization", bearer(ownerToken)))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/reviews/{reviewId}", reviewId)
                .header("Authorization", bearer(ownerToken)))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/reviews/{reviewId}", reviewId)
                .header("Authorization", bearer(ownerToken)))
                .andExpect(status().isNotFound());
    }

    @Test
    void acceptsMultipartFilesAndFilteredZipProjects() throws Exception {
        String token = register("submission");
        MockMultipartFile javaFile = new MockMultipartFile(
                "files", "Hello.java", "text/plain", "class Hello {}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        MockMultipartFile pythonFile = new MockMultipartFile(
                "files", "hello.py", "text/plain", "def hello():\n    return 'hi'\n"
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        MvcResult upload = mockMvc.perform(multipart("/api/reviews")
                .file(javaFile).file(pythonFile)
                .param("title", "multipart-" + UUID.randomUUID())
                .header("Authorization", bearer(token)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.acceptedFileCount").value(2))
                .andReturn();
        String uploadedReviewId = objectMapper.readTree(upload.getResponse().getContentAsString())
                .path("id").asText();
        awaitTerminal(token, uploadedReviewId);

        byte[] zip = zipWithSources();
        MockMultipartFile archive = new MockMultipartFile("file", "project.zip", "application/zip", zip);
        MvcResult zipped = mockMvc.perform(multipart("/api/reviews/zip")
                .file(archive)
                .param("title", "zip-" + UUID.randomUUID())
                .header("Authorization", bearer(token)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.acceptedFileCount").value(1))
                .andReturn();
        String zippedReviewId = objectMapper.readTree(zipped.getResponse().getContentAsString())
                .path("id").asText();
        awaitTerminal(token, zippedReviewId);
        mockMvc.perform(get("/api/reviews/{reviewId}", zippedReviewId)
                .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.files.length()").value(1))
                .andExpect(jsonPath("$.files[0].relativePath").value("src/App.py"));
    }

    @Test
    void malformedHistoryAndReportParametersReturnBadRequest() throws Exception {
        String token = register("invalid-query");
        mockMvc.perform(get("/api/reviews").param("sort", "failureReason")
                .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.path").value("/api/reviews"));
        mockMvc.perform(get("/api/reviews").param("status", "NOT_A_STATUS")
                .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/reviews/{reviewId}/export", UUID.randomUUID())
                .param("format", "docx")
                .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest());
    }

    private String register(String prefix) throws Exception {
        String email = prefix + "-" + UUID.randomUUID() + "@example.com";
        String body = objectMapper.writeValueAsString(java.util.Map.of(
                "name", prefix, "email", email, "password", "StrongPassword123"));
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("accessToken").asText();
    }

    private void awaitTerminal(String token, String reviewId) throws Exception {
        for (int attempt = 0; attempt < 100; attempt++) {
            MvcResult result = mockMvc.perform(get("/api/reviews/{reviewId}/status", reviewId)
                    .header("Authorization", bearer(token)))
                    .andExpect(status().isOk())
                    .andReturn();
            JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
            String currentStatus = response.path("status").asText();
            if ("COMPLETED".equals(currentStatus) || "PARTIAL".equals(currentStatus)
                    || "FAILED".equals(currentStatus)) {
                return;
            }
            Thread.sleep(100);
        }
        throw new AssertionError("Review did not reach a terminal state");
    }

    private byte[] zipWithSources() throws Exception {
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream(); ZipOutputStream archive = new ZipOutputStream(bytes)) {
            archive.putNextEntry(new ZipEntry("src/App.py"));
            archive.write("def app():\n    return 1\n".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            archive.closeEntry();
            archive.putNextEntry(new ZipEntry("README.md"));
            archive.write("Not analyzed".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            archive.closeEntry();
            return bytes.toByteArray();
        }
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}









