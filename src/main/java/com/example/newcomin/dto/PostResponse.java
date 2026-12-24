package com.example.newcomin.dto;

import com.example.newcomin.entity.Post;

import java.time.LocalDateTime;

public record PostResponse(Long postId, String postTitle, String postContent, LocalDateTime postDate,
                           UserResponse userId) {

    public static PostResponse from(Post post) {
        return new PostResponse(post.getPostId(), post.getPostTitle(), post.getPostContent(), post.getPostDate(),
                UserResponse.from(post.getUserId()));
    }
}
