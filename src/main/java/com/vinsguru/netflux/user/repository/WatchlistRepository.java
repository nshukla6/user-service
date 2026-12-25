package com.vinsguru.netflux.user.repository;

import com.vinsguru.netflux.user.entity.WatchlistItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface WatchlistRepository extends JpaRepository<WatchlistItem, Long> {

    @Query("SELECT w.movieId FROM WatchlistItem w WHERE w.userId = :userId ORDER BY w.id DESC")
    List<Long> findMovieIds(Long userId);

    // Atomic, so repeated or simultaneous adds never fail or create a second row
    @Modifying
    @Query(value = "INSERT INTO watchlist (user_id, movie_id) VALUES (:userId, :movieId) ON CONFLICT DO NOTHING",
           nativeQuery = true)
    void addIfAbsent(Long userId, Long movieId);

    void deleteByUserIdAndMovieId(Long userId, Long movieId);

}
