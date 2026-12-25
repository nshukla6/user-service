package com.vinsguru.netflux.user.service;

import com.vinsguru.netflux.user.dto.WatchlistRequest;
import com.vinsguru.netflux.user.exceptions.UserNotFoundException;
import com.vinsguru.netflux.user.repository.UserRepository;
import com.vinsguru.netflux.user.repository.WatchlistRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class WatchlistService {

    private final UserRepository userRepository;
    private final WatchlistRepository watchlistRepository;

    public WatchlistService(UserRepository userRepository, WatchlistRepository watchlistRepository) {
        this.userRepository = userRepository;
        this.watchlistRepository = watchlistRepository;
    }

    public List<Long> getMovieIds(Long userId) {
        return watchlistRepository.findMovieIds(userId);
    }

    @Transactional
    public void add(Long userId, WatchlistRequest request) {
        if (!userRepository.existsById(userId)) {
            throw new UserNotFoundException(userId);
        }
        watchlistRepository.addIfAbsent(userId, request.movieId());
    }

    @Transactional
    public void remove(Long userId, Long movieId) {
        watchlistRepository.deleteByUserIdAndMovieId(userId, movieId);
    }

}
