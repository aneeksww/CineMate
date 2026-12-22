package bot;

import model.ApiMovie;

public class UserSession {

    public enum State {
        NONE,
        AWAITING_TITLE,
        AWAITING_MOVIE_CONFIRMATION,
        AWAITING_REVIEW_MOVIE,
        AWAITING_REVIEW_RATING,
        AWAITING_REVIEW_COMMENT,
        AWAITING_DELETE,
        AWAITING_REVIEW_DELETE

    }

    private State state = State.NONE;
    private Integer tempMovieId;
    private Integer tempRating;
    private ApiMovie tempApiMovie;

    public State getState() {
        return state;
    }

    public void setState(State state) {
        this.state = state;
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



    public void clearAll() {
        this.state = State.NONE;
        this.tempMovieId = null;
        this.tempRating = null;
        this.tempApiMovie = null;
    }
}