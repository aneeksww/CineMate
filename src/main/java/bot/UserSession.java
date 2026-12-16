package bot;

import model.ApiMovie;

public class UserSession {
    private String state;
    private Integer tempMovieId;
    private Integer tempRating;
    private ApiMovie tempApiMovie;

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    public void clearState() {
        this.state = null;
    }

    public Integer getTempMovieId() {
        return tempMovieId;
    }

    public void setTempMovieId(Integer tempMovieId) {
        this.tempMovieId = tempMovieId;
    }

    public Integer getTempRating() {
        return tempRating;
    }

    public void setTempRating(Integer tempRating) {
        this.tempRating = tempRating;
    }

    public ApiMovie getTempApiMovie() {
        return tempApiMovie;
    }

    public void setTempApiMovie(ApiMovie tempApiMovie) {
        this.tempApiMovie = tempApiMovie;
    }

    public void clearTempReview() {
        this.tempMovieId = null;
        this.tempRating = null;
    }

    public void clearAll() {
        this.state = null;
        this.tempMovieId = null;
        this.tempRating = null;
        this.tempApiMovie = null;
    }
}