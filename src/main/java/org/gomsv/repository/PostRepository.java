package org.gomsv.repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.gomsv.domain.Post;
import org.gomsv.domain.Post.State;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class PostRepository {

    private static final RowMapper<Post> ROW = (row, index) -> new Post(
            row.getLong("id"), row.getString("author"), row.getString("title"),
            row.getString("content"), State.valueOf(row.getString("state")),
            row.getObject("created_at", OffsetDateTime.class));

    private final JdbcTemplate jdbc;

    public PostRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public long create(String author, String title, String content) {
        GeneratedKeyHolder key = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            var insert = connection.prepareStatement(
                    "INSERT INTO event_posts (author, title, content, state) VALUES (?, ?, ?, 'DRAFT')",
                    new String[]{"ID"});
            insert.setString(1, author);
            insert.setString(2, title);
            insert.setString(3, content);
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

    public int update(long id, String author, String title, String content) {
        return jdbc.update("""
                UPDATE event_posts SET title = ?, content = ?
                WHERE id = ? AND author = ? AND state IN ('DRAFT', 'REJECTED')
                """, title, content, id, author);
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
