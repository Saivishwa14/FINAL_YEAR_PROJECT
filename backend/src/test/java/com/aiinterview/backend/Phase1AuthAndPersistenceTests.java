package com.aiinterview.backend;

import com.aiinterview.backend.dto.LoginRequest;
import com.aiinterview.backend.dto.RegisterRequest;
import com.aiinterview.backend.entity.Interview;
import com.aiinterview.backend.entity.User;
import com.aiinterview.backend.repository.InterviewRepository;
import com.aiinterview.backend.repository.UserRepository;
import com.aiinterview.backend.security.JwtUtil;
import com.aiinterview.backend.security.UserDetailsServiceImpl;
import com.aiinterview.backend.service.UserService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.file.Path;
import java.util.Date;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
class Phase1AuthAndPersistenceTests {

    @TempDir
    static Path sharedTestDir;

    @DynamicPropertySource
    static void configureTestDb(DynamicPropertyRegistry registry) {
        String dbPath = sharedTestDir.resolve("phase1_test_db").toAbsolutePath().toString().replace("\\", "/");
        registry.add("spring.datasource.url", () -> "jdbc:h2:file:" + dbPath + ";DB_CLOSE_ON_EXIT=TRUE");
    }

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private InterviewRepository interviewRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Value("${jwt.secret}")
    private String jwtSecret;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private MockMvc mockMvc() {
        return MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void researchWorkflowPreservesInterviewOwnershipAndPublicSharing() throws Exception {
        MockMvc mvc = mockMvc();
        userRepository.save(User.builder().username("study_candidate").email("study_candidate@example.test")
                .password(passwordEncoder.encode("test-password")).role("ROLE_USER").build());
        userRepository.save(User.builder().username("study_rater").email("study_rater@example.test")
                .password(passwordEncoder.encode("test-password")).role("ROLE_RATER").build());
        var owner = org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("study_candidate");
        var rater = org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                .user("study_rater").roles("RATER");
        var admin = org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                .user("study_admin").roles("ADMIN");

        mvc.perform(post("/api/interviews/start").with(owner).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/users/company").with(owner).contentType(MediaType.APPLICATION_JSON)
                .content("{\"company\":\"Amazon\",\"role\":\"TCS Ninja\"}")).andExpect(status().isBadRequest());
        mvc.perform(put("/api/users/company").with(owner).contentType(MediaType.APPLICATION_JSON)
                .content("{\"company\":\"Amazon\",\"role\":\"Software Development Engineer\"}")).andExpect(status().isOk());

        var start = mvc.perform(post("/api/interviews/start").with(owner).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"HR\",\"subject\":\"Teamwork\",\"studyTag\":\"pre\",\"language\":\"en-US\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.interview.language").value("en-IN"))
                .andExpect(jsonPath("$.questions[0].questionText").value("Tell me about yourself and your academic background."))
                .andExpect(jsonPath("$.questions[0].generationFallback").value(false))
                .andExpect(jsonPath("$.interview.user").doesNotExist()).andReturn();
        var started = objectMapper.readTree(start.getResponse().getContentAsString());
        long id = started.path("interview").path("id").asLong();
        long questionId = started.path("questions").path(0).path("id").asLong();
        String session = "/api/interviews/" + id;
        String submission = objectMapper.writeValueAsString(Map.of("questionId", questionId,
                "answer", "During a release, I had to fix a defect. I implemented a test. As a result, the issue was resolved.",
                "speech", Map.of("fillerRate", 2, "wordsPerMinute", 130)));
        for (int retry = 0; retry < 2; retry++) {
            mvc.perform(post(session + "/submit-answer").with(owner).contentType(MediaType.APPLICATION_JSON).content(submission))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.rubricJson").isString()).andExpect(jsonPath("$.starJson").isString());
        }
        mvc.perform(get(session + "/feedback").with(owner))
                .andExpect(status().isOk()).andExpect(jsonPath("$.questions.length()").value(2))
                .andExpect(jsonPath("$.referenceAnswers").isEmpty())
                .andExpect(jsonPath("$.questions[0].sampleAnswer").doesNotExist())
                .andExpect(jsonPath("$.questions[1].questionText").value("What are your strengths and weaknesses?"));
        mvc.perform(get(session + "/feedback").with(rater)).andExpect(status().isForbidden());
        mvc.perform(post(session + "/complete").with(owner)).andExpect(status().isOk());
        mvc.perform(get(session + "/feedback").with(owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.referenceAnswers['" + questionId + "']").isString());
        mvc.perform(post(session + "/survey").with(owner).contentType(MediaType.APPLICATION_JSON)
                .content("{\"scores\":[1,2,3,4,5]}")).andExpect(status().isNoContent());
        mvc.perform(get("/api/validation/questions").with(owner)).andExpect(status().isForbidden());
        mvc.perform(get("/api/validation/questions").with(rater))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].score").doesNotExist());
        mvc.perform(post("/api/validation/questions/" + questionId).with(rater).contentType(MediaType.APPLICATION_JSON)
                .content("{\"raterName\":\"Study rater\",\"scores\":[6,7,8,9]}")).andExpect(status().isOk());
        mvc.perform(get("/api/validation/report").with(rater))
                .andExpect(status().isOk()).andExpect(jsonPath("$.relevance.n").value(1));
        mvc.perform(get("/api/metrics/questions.csv").with(owner)).andExpect(status().isForbidden());
        mvc.perform(get("/api/metrics/questions.csv").with(admin)).andExpect(status().isOk());
        mvc.perform(get("/api/metrics/surveys.csv").with(admin)).andExpect(status().isOk());

        var share = mvc.perform(post(session + "/share").with(owner)).andExpect(status().isOk()).andReturn();
        String token = objectMapper.readTree(share.getResponse().getContentAsString()).path("token").asText();
        mvc.perform(get("/api/shared/" + token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.interview.user").doesNotExist())
                .andExpect(jsonPath("$.interview.shareDigest").doesNotExist())
                .andExpect(jsonPath("$.interview.surveyJson").doesNotExist())
                .andExpect(jsonPath("$.recordings").doesNotExist());
        mvc.perform(delete(session + "/share").with(owner)).andExpect(status().isNoContent());
        mvc.perform(get("/api/shared/" + token)).andExpect(status().isNotFound());

        mvc.perform(get("/api/me/privacy").with(owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.storeRecordings").value(false));
        mvc.perform(put("/api/me/privacy").with(owner).contentType(MediaType.APPLICATION_JSON)
                .content("{\"mediaConsent\":true,\"storeRecordings\":true}")).andExpect(status().isOk());
        mvc.perform(multipart("/api/me/recordings/" + questionId).file(
                        new org.springframework.mock.web.MockMultipartFile("file", "clip.webm", "video/webm", new byte[]{1, 2})).with(owner))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/me/export").with(owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.recordings.length()").value(1)).andExpect(jsonPath("$.profile.password").doesNotExist());
        var clipId = java.util.UUID.randomUUID();
        var clip = new org.springframework.mock.web.MockMultipartFile("file", "session.webm", "video/webm", new byte[]{3, 4, 5});
        for (int retry = 0; retry < 2; retry++) {
            mvc.perform(multipart("/api/me/session-recordings/" + id + "/" + clipId).file(clip).with(owner))
                    .andExpect(status().isNoContent());
        }
        mvc.perform(get("/api/me/session-recordings/interviews/" + id).with(owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].contents").doesNotExist());
        mvc.perform(get("/api/me/session-recordings/" + clipId).with(owner)).andExpect(status().isOk())
                .andExpect(content().bytes(new byte[]{3, 4, 5}));
        mvc.perform(get("/api/me/session-recordings/" + clipId).with(rater)).andExpect(status().isNotFound());
        mvc.perform(get("/api/me/session-recordings").with(owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].interviewId").value(id));
        mvc.perform(get("/api/me/session-recordings").with(rater)).andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
        mvc.perform(delete("/api/me/data").with(owner)).andExpect(status().isNoContent());
        mvc.perform(get("/api/me/export").with(owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.interviews").isEmpty()).andExpect(jsonPath("$.recordings").isEmpty())
                .andExpect(jsonPath("$.sessionRecordings").isEmpty());
    }

    @Test
    void healthEndpointIsPublicAndProtectedEndpointsRequireAuth() throws Exception {
        MockMvc mvc = mockMvc();

        mvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").exists());

        mvc.perform(get("/h2-console"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void registerLoginProfileValidationAndAccessControl() throws Exception {
        MockMvc mvc = mockMvc();
        String suffix = String.valueOf(System.nanoTime());
        String username = "alice_" + suffix;
        String email = "Alice_" + suffix + "@example.com";

        // Invalid input returns clear validation error
        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "ab",
                                "email", "not-an-email",
                                "password", "123"
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());

        // Valid registration succeeds
        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", username,
                                "email", email,
                                "password", "secret123"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value(username))
                .andExpect(jsonPath("$.email").value(email.toLowerCase()));

        // Password stored as BCrypt hash
        User savedUser = userRepository.findByUsernameIgnoreCase(username).orElseThrow();
        assertNotEquals("secret123", savedUser.getPassword());
        assertTrue(passwordEncoder.matches("secret123", savedUser.getPassword()));

        // Duplicate email rejected (case-insensitive)
        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "other_" + suffix,
                                "email", email.toLowerCase(),
                                "password", "secret123"
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Email is already registered"));

        // Login returns JWT token
        MvcResult loginResult = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", username,
                                "password", "secret123"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.username").value(username))
                .andReturn();

        JsonNode loginJson = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        String token = loginJson.get("token").asText();

        // /api/users/me returns profile without password
        mvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(username))
                .andExpect(jsonPath("$.email").value(email.toLowerCase()))
                .andExpect(jsonPath("$.password").doesNotExist());

        // Expired token is rejected with 401
        String expiredToken = Jwts.builder()
                .subject(username)
                .issuedAt(new Date(System.currentTimeMillis() - 120_000))
                .expiration(new Date(System.currentTimeMillis() - 60_000))
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtSecret)))
                .compact();

        mvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized());

        // Cross-user interview access is blocked (403)
        Interview aliceInterview = interviewRepository.save(Interview.builder()
                .user(savedUser)
                .type("HR")
                .subject("General")
                .status("STARTED")
                .build());

        String bobUsername = "bob_" + suffix;
        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", bobUsername,
                                "email", "bob_" + suffix + "@example.com",
                                "password", "secret123"
                        ))))
                .andExpect(status().isCreated());

        MvcResult bobLogin = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", bobUsername,
                                "password", "secret123"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        String bobToken = objectMapper.readTree(bobLogin.getResponse().getContentAsString()).get("token").asText();

        mvc.perform(get("/api/interviews/" + aliceInterview.getId() + "/feedback")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void fileBasedH2PersistsAccountAndTokenAcrossApplicationRestart(@TempDir Path tempDir) {
        String dbUrl = "jdbc:h2:file:" + tempDir.resolve("restart_db").toAbsolutePath().toString().replace("\\", "/") + ";DB_CLOSE_ON_EXIT=TRUE";
        String fixedSecret = "cmVzdGFydC1wZXJzaXN0ZW5jZS10ZXN0LWp3dC1zZWNyZXQta2V5LTMydi1ieXRlcw==";
        String token;

        try (ConfigurableApplicationContext ctx1 = new SpringApplicationBuilder(BackendApplication.class)
                .web(WebApplicationType.NONE)
                .run(
                        "--spring.datasource.url=" + dbUrl,
                        "--spring.jpa.hibernate.ddl-auto=update",
                        "--jwt.secret=" + fixedSecret
                )) {
            UserService userService1 = ctx1.getBean(UserService.class);

            RegisterRequest reg = new RegisterRequest();
            reg.setUsername("persist_user");
            reg.setEmail("persist@example.com");
            reg.setPassword("password123");
            User created = userService1.registerUser(reg);
            created.setTargetCompany("TCS");
            created.setTargetRole("TCS Digital");
            userService1.save(created);

            LoginRequest login = new LoginRequest();
            login.setUsername("persist_user");
            login.setPassword("password123");
            token = userService1.loginUser(login);
            assertNotNull(token);
        }

        // Restart Spring context pointing to the exact same file DB and JWT secret
        try (ConfigurableApplicationContext ctx2 = new SpringApplicationBuilder(BackendApplication.class)
                .web(WebApplicationType.NONE)
                .run(
                        "--spring.datasource.url=" + dbUrl,
                        "--spring.jpa.hibernate.ddl-auto=update",
                        "--jwt.secret=" + fixedSecret
                )) {
            UserService userService2 = ctx2.getBean(UserService.class);
            JwtUtil jwtUtil2 = ctx2.getBean(JwtUtil.class);
            UserDetailsServiceImpl uds2 = ctx2.getBean(UserDetailsServiceImpl.class);

            User persisted = userService2.findByUsername("persist_user").orElseThrow();
            assertEquals("persist@example.com", persisted.getEmail());
            assertEquals("TCS", persisted.getTargetCompany());
            assertEquals("TCS Digital", persisted.getTargetRole());

            UserDetails loadedDetails = uds2.loadUserByUsername("persist_user");
            assertTrue(jwtUtil2.validateToken(token, loadedDetails));

            LoginRequest login2 = new LoginRequest();
            login2.setUsername("persist_user");
            login2.setPassword("password123");
            assertNotNull(userService2.loginUser(login2));
        }
    }
}
