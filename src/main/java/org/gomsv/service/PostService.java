package org.gomsv.service;

import java.util.List;
import org.gomsv.common.ErrorMessages;
import org.gomsv.domain.Post;
import org.gomsv.domain.Post.State;
import org.gomsv.dto.PostCreateRequest;
import org.gomsv.dto.PostUpdateRequest;
import org.gomsv.exception.NotFoundException;
import org.gomsv.repository.PostRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PostService {

    private final PostRepository posts;

    public PostService(PostRepository posts) {
        this.posts = posts;
    }

    public Post create(String author, PostCreateRequest input) {
        return find(posts.create(author, input.title().strip(), input.content().strip()));
    }

    public List<Post> published(String keyword) {
        return posts.published(keyword.strip());
    }

    public Post publishedPost(long id) {
        return posts.find(id).filter(post -> post.state() == State.PUBLISHED)
                .orElseThrow(this::missing);
    }

    public List<Post> mine(String author) {
        return posts.byAuthor(author);
    }

    public Post owned(long id, String author) {
        return posts.find(id).filter(post -> post.author().equals(author))
                .orElseThrow(this::missing);
    }

    public List<Post> pending() {
        return posts.pending();
    }

    @Transactional
    public Post edit(long id, String author, PostUpdateRequest input) {
        owned(id, author);
        requireChange(posts.update(id, author, input.title().strip(), input.content().strip()),
                "초안과 반려된 글만 수정할 수 있습니다.");
        return find(id);
    }

    public void delete(long id, String author) {
        owned(id, author);
        requireChange(posts.delete(id, author), "초안과 반려된 글만 삭제할 수 있습니다.");
    }

    public void submit(long id, String author) {
        owned(id, author);
        requireChange(posts.submit(id, author), "초안과 반려된 글만 검토를 요청할 수 있습니다.");
    }

    public void review(long id, boolean approve) {
        find(id);
        requireChange(posts.review(id, approve ? State.PUBLISHED : State.REJECTED),
                "검토 대기 중인 글만 처리할 수 있습니다.");
    }

    private Post find(long id) {
        return posts.find(id).orElseThrow(this::missing);
    }

    private NotFoundException missing() {
        return new NotFoundException(ErrorMessages.POST_NOT_FOUND);
    }

    private void requireChange(int rows, String message) {
        if (rows == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, message);
        }
    }
}
