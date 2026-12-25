package com.vinsguru.netflux.user;

import com.vinsguru.netflux.user.dto.LoginRequest;
import com.vinsguru.netflux.user.dto.LoginResponse;
import com.vinsguru.netflux.user.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
@AutoConfigureRestTestClient
@Sql(scripts = "/sql/delete-users.sql", executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD)
class AuthApiTest {

    @Autowired
    RestTestClient restTestClient;

    @Autowired
    UserRepository userRepository;

    @Test
    @DisplayName("Should register a user and store a BCrypt hash of the password")
    void shouldRegister() {
        register("sam", "secret", "Sam")
                .expectStatus().isCreated()
                .expectBody().isEmpty();

        var user = userRepository.findByUsername("sam").orElseThrow();
        assertThat(user.getName()).isEqualTo("Sam");
        assertThat(user.getPassword()).isNotEqualTo("secret");
        assertThat(new BCryptPasswordEncoder().matches("secret", user.getPassword())).isTrue();
    }

    @Test
    @DisplayName("Should return 409 when the username already exists")
    void shouldReturn409ForDuplicateUsername() {
        register("sam", "secret", "Sam").expectStatus().isCreated();

        assertProblem(register("sam", "other", "Other"), HttpStatus.CONFLICT, "Username already exists: sam");
    }

    @Test
    @DisplayName("Should treat usernames as case-sensitive")
    void shouldTreatUsernamesAsCaseSensitive() {
        register("sam", "secret", "Sam").expectStatus().isCreated();
        assertInvalidCredentials("SAM", "secret");

        register("SAM", "other", "Other Sam").expectStatus().isCreated();
        assertThat(login("SAM", "other").name()).isEqualTo("Other Sam");
        assertThat(login("sam", "secret").name()).isEqualTo("Sam");
    }

    @ParameterizedTest
    @MethodSource("invalidRegistrations")
    @DisplayName("Should return 400 for invalid registration fields")
    void shouldReturn400ForInvalidRegistration(String username, String password, String name) {
        assertBadRequest(register(username, password, name));
        assertThat(userRepository.count()).isZero();
    }

    static Stream<Arguments> invalidRegistrations() {
        return Stream.of(
                Arguments.of(" ", "secret", "Sam"),
                Arguments.of("sam", " ", "Sam"),
                Arguments.of("sam", "secret", " "),
                Arguments.of("a".repeat(51), "secret", "Sam"),
                Arguments.of("sam", "secret", "a".repeat(101)),
                Arguments.of("sam", "a".repeat(73), "Sam"),
                // 37 characters, 74 bytes
                Arguments.of("sam", "é".repeat(37), "Sam")
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"password\": \"secret\", \"name\": \"Sam\"}",
            "{\"username\": \"sam\", \"name\": \"Sam\"}",
            "{\"username\": \"sam\", \"password\": \"secret\"}",
            "{\"username\": \"a\\u0000b\", \"password\": \"secret\", \"name\": \"Sam\"}",
            "{\"username\": \"sam\", \"password\": \"secret\", \"name\": \"a\\u0000b\"}",
            "{ not json"
    })
    @DisplayName("Should return 400 for missing registration fields, NUL characters and malformed JSON")
    void shouldReturn400ForIncompleteRegistration(String body) {
        assertBadRequest(post("/api/users/register", body));
    }

    @ParameterizedTest
    @ValueSource(strings = {"a", "é"})
    @DisplayName("Should accept values exactly at the limits")
    void shouldAcceptValuesAtTheLimits(String character) {
        var username = character.repeat(50);
        var password = character.equals("a") ? "a".repeat(72) : "é".repeat(36);
        var name = character.repeat(100);

        register(username, password, name).expectStatus().isCreated();

        assertThat(login(username, password).name()).isEqualTo(name);
    }

    @Test
    @DisplayName("Should return the name and a signed token containing only sub and iat")
    void shouldLogin() {
        register("sam", "secret", "Sam").expectStatus().isCreated();

        var response = login("sam", "secret");

        var decoder = NimbusJwtDecoder.withPublicKey((RSAPublicKey) TestRsaKey.KEY_PAIR.getPublic()).build();
        var jwt = decoder.decode(response.token());
        var userId = userRepository.findByUsername("sam").orElseThrow().getId();
        assertThat(response.name()).isEqualTo("Sam");
        assertThat(jwt.getHeaders()).containsEntry("alg", "RS256");
        assertThat(jwt.getClaims()).containsOnlyKeys("sub", "iat");
        assertThat(jwt.getSubject()).isEqualTo(userId.toString());
        assertThat(jwt.getIssuedAt()).isCloseTo(Instant.now(), within(Duration.ofMinutes(1)));
    }

    @Test
    @DisplayName("Should return the same 401 for an unknown username and a wrong password")
    void shouldReturn401ForInvalidCredentials() {
        register("sam", "secret", "Sam").expectStatus().isCreated();

        assertInvalidCredentials("unknown", "secret");
        assertInvalidCredentials("sam", "wrong");
    }

    @Test
    @DisplayName("Should return 401 when extra characters follow a 72-byte password")
    void shouldReturn401ForPasswordOverLimit() {
        var password = "a".repeat(72);
        register("sam", password, "Sam").expectStatus().isCreated();

        assertInvalidCredentials("sam", password + "b");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"username\": \"sam\"}",
            "{\"password\": \"secret\"}",
            "{\"username\": \" \", \"password\": \"secret\"}",
            "{\"username\": \"sam\", \"password\": \" \"}",
            "{\"username\": \"a\\u0000b\", \"password\": \"secret\"}"
    })
    @DisplayName("Should return 400 for blank, missing or invalid login fields")
    void shouldReturn400ForInvalidLogin(String body) {
        assertBadRequest(post("/api/users/login", body));
    }

    @Test
    @DisplayName("Should return 405 ProblemDetail with the allowed method")
    void shouldReturn405ForUnsupportedMethod() {
        var problem = restTestClient.get()
                .uri("/api/users/login")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.METHOD_NOT_ALLOWED)
                .expectHeader().valueEquals("Allow", "POST")
                .expectBody(ProblemDetail.class)
                .returnResult()
                .getResponseBody();

        assertThat(problem.getStatus()).isEqualTo(405);
    }

    @Test
    @DisplayName("Should return 415 ProblemDetail when the body is not JSON")
    void shouldReturn415ForUnsupportedMediaType() {
        var problem = restTestClient.post()
                .uri("/api/users/login")
                .contentType(MediaType.TEXT_PLAIN)
                .body("text")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                .expectBody(ProblemDetail.class)
                .returnResult()
                .getResponseBody();

        assertThat(problem.getStatus()).isEqualTo(415);
    }

    private RestTestClient.ResponseSpec register(String username, String password, String name) {
        return post("/api/users/register", Map.of("username", username, "password", password, "name", name));
    }

    private LoginResponse login(String username, String password) {
        return post("/api/users/login", new LoginRequest(username, password))
                .expectStatus().isOk()
                .expectBody(LoginResponse.class)
                .returnResult()
                .getResponseBody();
    }

    private RestTestClient.ResponseSpec post(String uri, Object body) {
        return restTestClient.post()
                .uri(uri)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange();
    }

    private void assertInvalidCredentials(String username, String password) {
        assertProblem(
                post("/api/users/login", new LoginRequest(username, password)),
                HttpStatus.UNAUTHORIZED,
                "Invalid username or password"
        );
    }

    private void assertBadRequest(RestTestClient.ResponseSpec response) {
        assertProblem(response, HttpStatus.BAD_REQUEST, "Validation failed");
    }

    private void assertProblem(RestTestClient.ResponseSpec response, HttpStatus status, String detail) {
        var problem = response
                .expectStatus().isEqualTo(status)
                .expectBody(ProblemDetail.class)
                .returnResult()
                .getResponseBody();

        assertThat(problem.getStatus()).isEqualTo(status.value());
        assertThat(problem.getTitle()).isEqualTo(status.getReasonPhrase());
        assertThat(problem.getDetail()).isEqualTo(detail);
    }

}
