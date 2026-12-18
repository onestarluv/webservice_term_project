package org.gomsv.repository;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.gomsv.domain.Post;
import org.gomsv.domain.Post.State;
import org.gomsv.dto.PostRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class PostRepository {

    private static final RowMapper<Post> ROW = (row, index) -> new Post(
            row.getLong("id"), row.getString("author"), row.getString("title"),
            row.getString("content"), State.valueOf(row.getString("state")),
            row.getObject("created_at", OffsetDateTime.class),
            row.getString("category") == null ? null : Post.Category.valueOf(row.getString("category")),
            row.getObject("starts_at", LocalDateTime.class), row.getString("venue"));

    private final JdbcTemplate jdbc;

    public PostRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public long create(String author, PostRequest input) {
        GeneratedKeyHolder key = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            var insert = connection.prepareStatement(
                    """
                    INSERT INTO event_posts (author, title, content, state, category, starts_at, venue)
                    VALUES (?, ?, ?, 'DRAFT', ?, ?, ?)
                    """,
                    new String[]{"ID"});
            insert.setString(1, author);
            insert.setString(2, input.title());
            insert.setString(3, input.content());
            insert.setString(4, input.category() == null ? null : input.category().name());
            insert.setObject(5, input.startsAt());
            insert.setString(6, input.venue());
            return insert;
        }, key);
        return key.getKey().longValue();
    }

    public Optional<Post> find(long id) {
        return jdbc.query("SELECT * FROM event_posts WHERE id = ?", ROW, id).stream().findFirst();
    }

    public List<Post> published(String keyword) {
        return jdbc.query("""
                SELECT * FROM event_posts WHERE state = 'PUBLISHED'
                AND (LOCATE(LOWER(?), LOWER(title)) > 0 OR LOCATE(LOWER(?), LOWER(content)) > 0)
                ORDER BY id DESC
                """, ROW, keyword, keyword);
    }

    public List<Post> byAuthor(String author) {
        return jdbc.query("SELECT * FROM event_posts WHERE author = ? ORDER BY id DESC", ROW, author);
    }

    public List<Post> pending() {
        return jdbc.query("SELECT * FROM event_posts WHERE state = 'PENDING' ORDER BY id", ROW);
    }

    public int update(long id, String author, PostRequest input) {
        return jdbc.update("""
                UPDATE event_posts SET title = ?, content = ?, category = ?, starts_at = ?, venue = ?
                WHERE id = ? AND author = ? AND state IN ('DRAFT', 'REJECTED')
                """, input.title(), input.content(), input.category() == null ? null : input.category().name(),
                input.startsAt(), input.venue(), id, author);
    }

    public int delete(long id, String author) {
        return jdbc.update("""
                DELETE FROM event_posts WHERE id = ? AND author = ? AND state IN ('DRAFT', 'REJECTED')
                """, id, author);
    }

    public int submit(long id, String author) {
        return jdbc.update("""
                UPDATE event_posts SET state = 'PENDING'
                WHERE id = ? AND author = ? AND state IN ('DRAFT', 'REJECTED')
                """, id, author);
    }

    public int review(long id, State destination) {
        return jdbc.update("UPDATE event_posts SET state = ? WHERE id = ? AND state = 'PENDING'",
                destination.name(), id);
    }
}
