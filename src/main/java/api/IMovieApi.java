package api;

import model.ApiMovie;

import java.io.IOException;

public interface IMovieApi {

    ApiMovie searchMovie(String title)
            throws IOException, InterruptedException;
}