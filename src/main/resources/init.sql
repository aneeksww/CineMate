
CREATE TABLE IF NOT EXISTS users (
    tg_id INTEGER PRIMARY KEY,
    username TEXT
);

CREATE TABLE IF NOT EXISTS genres (
    id INTEGER PRIMARY KEY,
    name TEXT NOT NULL UNIQUE
);

CREATE TABLE IF NOT EXISTS movies (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    title TEXT NOT NULL,
    description TEXT,
    imdb_rating REAL,
    source TEXT NOT NULL DEFAULT 'LOCAL'
        CHECK (source IN ('LOCAL', 'API')),
    external_id TEXT,
    api_provider TEXT,
    UNIQUE (api_provider, external_id)
);

CREATE TABLE IF NOT EXISTS movie_genres (
    movie_id INTEGER NOT NULL,
    genre_id INTEGER NOT NULL,

    PRIMARY KEY (movie_id, genre_id),

    FOREIGN KEY (movie_id)
        REFERENCES movies(id) ON DELETE CASCADE,

    FOREIGN KEY (genre_id)
        REFERENCES genres(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS user_movies (
    tg_id INTEGER NOT NULL,
    movie_id INTEGER NOT NULL,

    PRIMARY KEY (tg_id, movie_id),

    FOREIGN KEY (tg_id)
        REFERENCES users(tg_id) ON DELETE CASCADE,

    FOREIGN KEY (movie_id)
        REFERENCES movies(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS reviews (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    tg_id INTEGER NOT NULL,
    movie_id INTEGER NOT NULL,
    rating INTEGER NOT NULL CHECK (rating BETWEEN 1 AND 10),
    comment TEXT,
    rate_date TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,

    FOREIGN KEY (tg_id)
        REFERENCES users(tg_id) ON DELETE CASCADE,

    FOREIGN KEY (movie_id)
        REFERENCES movies(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS app_settings (
    setting_key TEXT PRIMARY KEY,
    setting_value TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS shared_collections (
    owner_tg_id INTEGER PRIMARY KEY,
    token TEXT NOT NULL UNIQUE,
    created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,

    FOREIGN KEY (owner_tg_id)
        REFERENCES users(tg_id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_movies_title
    ON movies(title);

CREATE INDEX IF NOT EXISTS idx_movies_source
    ON movies(source);

CREATE INDEX IF NOT EXISTS idx_user_movies_tg_id
    ON user_movies(tg_id);

CREATE INDEX IF NOT EXISTS idx_reviews_tg_id
    ON reviews(tg_id);

INSERT OR IGNORE INTO genres (id, name)
VALUES
    (1, 'Боевик'),
    (2, 'Комедия'),
    (3, 'Драма'),
    (4, 'Фантастика'),
    (5, 'Ужасы'),
    (6, 'Триллер'),
    (7, 'Мелодрама'),
    (8, 'Детектив'),
    (9, 'Приключения'),
    (10, 'Анимация'),
    (11, 'Биография'),
    (12, 'Криминал'),
    (13, 'Документальный'),
    (14, 'Семейный'),
    (15, 'Фэнтези'),
    (16, 'Нуар'),
    (17, 'Исторический'),
    (18, 'Музыкальный'),
    (19, 'Мюзикл'),
    (20, 'Спорт'),
    (21, 'Военный'),
    (22, 'Вестерн');
