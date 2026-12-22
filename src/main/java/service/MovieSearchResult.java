package service;

import model.ApiMovie;

public class MovieSearchResult {

    private final MovieSearchStatus status;
    private final ApiMovie movie;

    public MovieSearchResult(MovieSearchStatus status, ApiMovie movie) {
        this.status = status;
        this.movie = movie;
    }

    public MovieSearchStatus getStatus() {
        return status;
    }

    public ApiMovie getMovie() {
        return movie;
    }
}