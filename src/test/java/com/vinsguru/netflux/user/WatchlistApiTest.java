package com.vinsguru.netflux.user;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
@AutoConfigureRestTestClient
@Sql(scripts = "/sql/insert-users.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
@Sql(scripts = "/sql/delete-users.sql", executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD)
class WatchlistApiTest {

    private static final String WATCHLIST_URI = "/api/users/watchlist";
    private static final String USER_ID_HEADER = "X-User-Id";
    private static final String UNKNOWN_USER = "9999";

    @Autowired
    RestTestClient restTestClient;

    @Test
    @DisplayName("Should return an empty watchlist for a new user")
    void shouldReturnEmptyWatchlist() {
        assertThat(getMovieIds("1")).isEmpty();
    }

    @Test
    @DisplayName("Should add movies and return the most recently added first")
    void shouldAddMovies() {
        addMovie("1", 456);
        addMovie("1", 123);
        addMovie("1", 789);

        assertThat(getMovieIds("1")).containsExactly(789L, 123L, 456L);
    }

    @Test
    @DisplayName("Should keep a single entry when the same movie is added twice")
    void shouldIgnoreDuplicateMovie() {
        addMovie("1", 123);
        addMovie("1", 456);
        addMovie("1", 123);

        assertThat(getMovieIds("1")).containsExactly(456L, 123L);
    }

    @Test
    @DisplayName("Should remove a movie and return 204 even when it is absent")
    void shouldRemoveMovie() {
        addMovie("1", 123);
        addMovie("1", 456);

        remove("1", "123").expectStatus().isNoContent();
        remove("1", "123").expectStatus().isNoContent();

        assertThat(getMovieIds("1")).containsExactly(456L);
    }

    @Test
    @DisplayName("Should keep the watchlists of different users separate")
    void shouldSeparateUsers() {
        addMovie("1", 123);
        addMovie("2", 123);

        remove("1", "123").expectStatus().isNoContent();

        assertThat(getMovieIds("1")).isEmpty();
        assertThat(getMovieIds("2")).containsExactly(123L);
    }

    @Test
    @DisplayName("Should return 401 when the user ID header is missing")
    void shouldReturn401WhenHeaderIsMissing() {
        assertUnauthorized(restTestClient.get().uri(WATCHLIST_URI).exchange());
        assertUnauthorized(restTestClient.post()
                .uri(WATCHLIST_URI)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"movieId\": 123}")
                .exchange());
        assertUnauthorized(restTestClient.delete().uri(WATCHLIST_URI + "/{movieId}", 123).exchange());
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "1.5", ""})
    @DisplayName("Should return 401 when the user ID header is not a valid number")
    void shouldReturn401WhenHeaderIsInvalid(String userId) {
        assertUnauthorized(get(userId));
        assertUnauthorized(add(userId, "{\"movieId\": 123}"));
        assertUnauthorized(remove(userId, "123"));
    }

    @Test
    @DisplayName("Should return 404 when adding a movie for an unknown user")
    void shouldReturn404WhenAddingForUnknownUser() {
        assertProblem(add(UNKNOWN_USER, "{\"movieId\": 123}"), HttpStatus.NOT_FOUND, "User not found: 9999");
    }

    @Test
    @DisplayName("Should return an empty list and 204 on delete for an unknown user")
    void shouldAllowReadAndDeleteForUnknownUser() {
        assertThat(getMovieIds(UNKNOWN_USER)).isEmpty();
        remove(UNKNOWN_USER, "123").expectStatus().isNoContent();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"movieId\": null}",
            "{\"movieId\": 0}",
            "{\"movieId\": -1}",
            "{\"movieId\": 1.7}",
            "{\"movieId\": \"abc\"}"
    })
    @DisplayName("Should return 400 when adding an invalid movie ID")
    void shouldReturn400WhenAddingInvalidMovie(String body) {
        assertProblem(add("1", body), HttpStatus.BAD_REQUEST, "Validation failed");
    }

    @Test
    @DisplayName("Should return 400 when removing a non-numeric movie ID")
    void shouldReturn400WhenRemovingInvalidMovie() {
        assertProblem(remove("1", "abc"), HttpStatus.BAD_REQUEST, "Validation failed");
    }

    private void addMovie(String userId, long movieId) {
        add(userId, "{\"movieId\": %d}".formatted(movieId))
                .expectStatus().isCreated()
                .expectBody().isEmpty();
    }

    private List<Long> getMovieIds(String userId) {
        return get(userId)
                .expectStatus().isOk()
                .expectBody(new ParameterizedTypeReference<List<Long>>() {})
                .returnResult()
                .getResponseBody();
    }

    private RestTestClient.ResponseSpec get(String userId) {
        return restTestClient.get()
                .uri(WATCHLIST_URI)
                .header(USER_ID_HEADER, userId)
                .exchange();
    }

    private RestTestClient.ResponseSpec add(String userId, String body) {
        return restTestClient.post()
                .uri(WATCHLIST_URI)
                .header(USER_ID_HEADER, userId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange();
    }

    private RestTestClient.ResponseSpec remove(String userId, String movieId) {
        return restTestClient.delete()
                .uri(WATCHLIST_URI + "/{movieId}", movieId)
                .header(USER_ID_HEADER, userId)
                .exchange();
    }

    private void assertUnauthorized(RestTestClient.ResponseSpec response) {
        assertProblem(response, HttpStatus.UNAUTHORIZED, "Missing or invalid X-User-Id header");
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
