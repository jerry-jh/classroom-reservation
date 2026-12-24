package com.example.newcomin.controller;

import com.example.newcomin.security.LoginUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.example.newcomin.entity.Post;
import com.example.newcomin.entity.User;
import com.example.newcomin.dto.PostCreateRequest;
import com.example.newcomin.dto.PostResponse;
import com.example.newcomin.dto.PostUpdateRequest;
import com.example.newcomin.service.PostService;
import com.example.newcomin.service.UserService;

import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDateTime;
import java.util.List;



@RestController
@AllArgsConstructor
@RequestMapping("api/posts")
public class PostController {

    private PostService postService;
    private UserService userService;

    // 등록
    @PostMapping
    public ResponseEntity<PostResponse> createPost(@Valid @RequestBody PostCreateRequest request,
                                                   @AuthenticationPrincipal LoginUser loginUser) {
        User user = userService.getUserById(loginUser.getUserId());
        Post savedPost = postService.createPost(user, LocalDateTime.now(), request.postTitle(), request.postContent());
        return new ResponseEntity<>(PostResponse.from(savedPost), HttpStatus.CREATED);
    }

    // 조회
    @GetMapping("/{postId}")
    public ResponseEntity<PostResponse> getPostById(@PathVariable("postId") Long postId){
        Post post = postService.getPostById(postId);
        return new ResponseEntity<>(PostResponse.from(post), HttpStatus.OK);
    }

    @GetMapping
    public ResponseEntity<List<PostResponse>> getAllPosts(){
        List<Post> posts = postService.getAllPosts();
        return new ResponseEntity<>(posts.stream().map(PostResponse::from).toList(), HttpStatus.OK);
    }

    // 수정
    @PutMapping("/{postId}")
    public ResponseEntity<PostResponse> updatePost(@PathVariable("postId") Long postId,
                                           @Valid @RequestBody PostUpdateRequest request,
                                           @AuthenticationPrincipal LoginUser loginUser){
        Post post = new Post();
        post.setPostId(postId);
        post.setPostTitle(request.postTitle());
        post.setPostContent(request.postContent());
        post.setPostDate(request.postDate());
        Post updatedPost = postService.updatePost(post, loginUser);
        return new ResponseEntity<>(PostResponse.from(updatedPost), HttpStatus.OK);
    }

    // 삭제
    @DeleteMapping("/{postId}")
    public  ResponseEntity<String> deletePost(@PathVariable("postId") Long postId,
                                              @AuthenticationPrincipal LoginUser loginUser){
        postService.deletePost(postId, loginUser);
        return new ResponseEntity<>("건의사항을 삭제했습니다.", HttpStatus.OK);
    }
}
