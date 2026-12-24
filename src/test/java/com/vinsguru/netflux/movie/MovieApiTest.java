package com.vinsguru.netflux.movie;

import com.vinsguru.netflux.movie.dto.MovieDetails;
import com.vinsguru.netflux.movie.dto.MovieSummary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.ProblemDetail;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
@AutoConfigureRestTestClient
@Sql(scripts = "/sql/insert-movies.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
@Sql(scripts = "/sql/delete-movies.sql", executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD)
class MovieApiTest {

    @Autowired
    RestTestClient restTestClient;

    @Test
    @DisplayName("Should return all movie details by ID")
    void shouldReturnMovieDetails() {
        var movie = restTestClient.get()
                .uri("/api/movies/{id}", 1)
                .exchange()
                .expectStatus().isOk()
                .expectBody(MovieDetails.class)
                .returnResult()
                .getResponseBody();

        var expected = new MovieDetails(
                1L,
                "The Matrix",
                8.2,
                25000,
                LocalDate.of(1999, 3, 31),
                463517383L,
                136,
                "/matrix-backdrop.jpg",
                63000000L,
                "https://example.com/matrix",
                "A hacker learns the truth about reality.",
                85.5,
                "/matrix-poster.jpg",
                List.of("Action", "Science Fiction"),
                List.of("dystopia", "simulation")
        );
        assertThat(movie).isEqualTo(expected);
    }

    @Test
    @DisplayName("Should return 404 ProblemDetail when ID does not exist")
    void shouldReturn404WhenNotFound() {
        var problem = restTestClient.get()
                .uri("/api/movies/{id}", 9999)
                .exchange()
                .expectStatus().isNotFound()
                .expectBody(ProblemDetail.class)
                .returnResult()
                .getResponseBody();

        assertThat(problem.getStatus()).isEqualTo(404);
        assertThat(problem.getTitle()).isEqualTo("Not Found");
        assertThat(problem.getDetail()).isEqualTo("Movie not found: 9999");
    }

    @Test
    @DisplayName("Should return all summary fields")
    void shouldReturnSummaryFields() {
        var movies = getMovies("/api/movies/batch?ids=1");

        var expected = new MovieSummary(
                1L,
                "The Matrix",
                "/matrix-poster.jpg",
                "/matrix-backdrop.jpg",
                8.2,
                LocalDate.of(1999, 3, 31),
                List.of("Action", "Science Fiction")
        );
        assertThat(movies).containsExactly(expected);
    }

    @Test
    @DisplayName("Should return batch in requested order without duplicates or missing IDs")
    void shouldReturnBatchInRequestedOrder() {
        assertThat(getIds("/api/movies/batch?ids=4,9999,1,4,2")).containsExactly(4L, 1L, 2L);
    }

    @Test
    @DisplayName("Should return empty list when no batch ID exists")
    void shouldReturnEmptyBatch() {
        assertThat(getIds("/api/movies/batch?ids=9998,9999")).isEmpty();
    }

    @Test
    @DisplayName("Should accept 100 batch IDs and reject 101")
    void shouldEnforceBatchSize() {
        assertThat(getIds("/api/movies/batch?ids=" + idRange(100))).hasSize(100);
        assertBadRequest("/api/movies/batch?ids=" + idRange(101));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/api/movies/abc",
            "/api/movies/batch",
            "/api/movies/batch?ids=",
            "/api/movies/batch?ids=1,,2",
            "/api/movies/batch?ids=1,abc",
            "/api/movies/popular?limit=abc",
            "/api/movies/latest?limit=abc",
            "/api/movies/search?title=matrix&limit=abc",
            "/api/movies/search",
            "/api/movies/search?limit=10",
            "/api/movies/search?title=&genre="
    })
    @DisplayName("Should return 400 ProblemDetail for invalid input")
    void shouldReturn400ForInvalidInput(String uri) {
        assertBadRequest(uri);
    }

    @Test
    @DisplayName("Should return popular movies by vote count, excluding movies without one")
    void shouldReturnPopularMovies() {
        var ids = getIds("/api/movies/popular?limit=100");

        assertThat(ids).startsWith(4L, 1L, 2L, 9L, 8L, 7L, 6L, 5L);
        assertThat(ids).doesNotContain(3L);
    }

    @Test
    @DisplayName("Should return latest movies by release date, excluding undated and unreleased movies")
    void shouldReturnLatestMovies() {
        var ids = getIds("/api/movies/latest?limit=100");

        assertThat(ids).startsWith(9L, 5L, 4L, 2L, 3L, 1L, 6L);
        assertThat(ids).doesNotContain(7L, 8L);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/api/movies/popular?",
            "/api/movies/latest?",
            "/api/movies/search?genre=Filler&"
    })
    @DisplayName("Should default the limit to 20 and clamp it between 1 and 100")
    void shouldApplyLimit(String uri) {
        assertThat(getIds(uri)).hasSize(20);
        assertThat(getIds(uri + "limit=5")).hasSize(5);
        assertThat(getIds(uri + "limit=0")).hasSize(1);
        assertThat(getIds(uri + "limit=-5")).hasSize(1);
        assertThat(getIds(uri + "limit=500")).hasSize(100);
    }

    @Test
    @DisplayName("Should match title partially ignoring case, with missing vote counts last")
    void shouldSearchByTitle() {
        assertThat(getIds("/api/movies/search?title=mATRix")).containsExactly(1L, 2L, 3L);
    }

    @Test
    @DisplayName("Should match LIKE wildcards in title literally")
    void shouldMatchWildcardsLiterally() {
        assertThat(getIds("/api/movies/search?title={title}", "100%")).containsExactly(5L);
        assertThat(getIds("/api/movies/search?title={title}", "_")).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({
            "Romance, 2",
            "romance, 0",
            "Roman, 0"
    })
    @DisplayName("Should match genre exactly and case-sensitively")
    void shouldSearchByGenre(String genre, int expectedSize) {
        assertThat(getIds("/api/movies/search?genre={genre}", genre)).hasSize(expectedSize);
    }

    @Test
    @DisplayName("Should combine title and genre with AND")
    void shouldCombineFilters() {
        assertThat(getIds("/api/movies/search?title=matrix&genre=Thriller")).containsExactly(2L);
    }

    @Test
    @DisplayName("Should ignore a blank title when genre is provided")
    void shouldIgnoreBlankTitle() {
        assertThat(getIds("/api/movies/search?title={title}&genre=Romance", " ")).containsExactly(6L, 5L);
    }

    private List<MovieSummary> getMovies(String uri, Object... uriVariables) {
        return restTestClient.get()
                .uri(uri, uriVariables)
                .exchange()
                .expectStatus().isOk()
                .expectBody(new ParameterizedTypeReference<List<MovieSummary>>() {})
                .returnResult()
                .getResponseBody();
    }

    private List<Long> getIds(String uri, Object... uriVariables) {
        return getMovies(uri, uriVariables)
                .stream()
                .map(MovieSummary::id)
                .toList();
    }

    private void assertBadRequest(String uri) {
        var problem = restTestClient.get()
                .uri(uri)
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody(ProblemDetail.class)
                .returnResult()
                .getResponseBody();

        assertThat(problem.getStatus()).isEqualTo(400);
        assertThat(problem.getTitle()).isEqualTo("Bad Request");
        assertThat(problem.getDetail()).isEqualTo("Validation failed");
    }

    // comma-separated IDs of existing filler movies
    private String idRange(int count) {
        return LongStream.rangeClosed(1001, 1000 + count)
                .mapToObj(String::valueOf)
                .collect(Collectors.joining(","));
    }

}
