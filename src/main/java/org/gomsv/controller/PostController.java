package org.gomsv.controller;

import jakarta.validation.Valid;
import java.net.URI;
import java.security.Principal;
import java.util.List;
import org.gomsv.common.ApiResponse;
import org.gomsv.domain.Post;
import org.gomsv.dto.PostCreateRequest;
import org.gomsv.dto.PostUpdateRequest;
import org.gomsv.service.PostService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class PostController {

    private final PostService posts;

    public PostController(PostService posts) {
        this.posts = posts;
    }

    @GetMapping("/posts")
    public ApiResponse<List<Post>> published(@RequestParam(defaultValue = "") String keyword) {
        return ApiResponse.success(posts.published(keyword));
    }

    @GetMapping("/posts/{id}")
    public ApiResponse<Post> publishedPost(@PathVariable long id) {
        return ApiResponse.success(posts.publishedPost(id));
    }

    @GetMapping("/mine")
    public ApiResponse<List<Post>> mine(Principal student) {
        return ApiResponse.success(posts.mine(student.getName()));
    }

    @GetMapping("/mine/{id}")
    public ApiResponse<Post> owned(@PathVariable long id, Principal student) {
        return ApiResponse.success(posts.owned(id, student.getName()));
    }

    @PostMapping("/posts")
    public ResponseEntity<ApiResponse<Post>> create(Principal student, @Valid @RequestBody PostCreateRequest request) {
        Post post = posts.create(student.getName(), request);
        return ResponseEntity.created(URI.create("/api/mine/" + post.id())).body(ApiResponse.success(post));
    }

    @PutMapping("/posts/{id}")
    public ApiResponse<Post> edit(@PathVariable long id, Principal student, @Valid @RequestBody PostUpdateRequest request) {
        return ApiResponse.success(posts.edit(id, student.getName(), request));
    }

    @DeleteMapping("/posts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id, Principal student) {
        posts.delete(id, student.getName());
    }

    @PostMapping("/posts/{id}/submit")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void submit(@PathVariable long id, Principal student) {
        posts.submit(id, student.getName());
    }

    @GetMapping("/manage/posts")
    public ApiResponse<List<Post>> pending() {
        return ApiResponse.success(posts.pending());
    }

    @PostMapping("/manage/posts/{id}/approve")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void approve(@PathVariable long id) {
        posts.review(id, true);
    }

    @PostMapping("/manage/posts/{id}/reject")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reject(@PathVariable long id) {
        posts.review(id, false);
    }
}
