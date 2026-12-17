package com.pedro.lucas.blog_api.posts;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RequestMapping("/api/v1/posts")
@RestController
public class PostController {

    private final PostService service;

    public PostController(PostService service){
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<PostDTO> createPost(@RequestBody @Valid PostRequest request, Authentication authentication){
        PostDTO postDTO = service.handlePostCreation(request, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(postDTO);
    }

    @GetMapping
    public ResponseEntity<Page<PostDTO>> getPosts(@ModelAttribute PostFilterRequest filters,
        Pageable pageable){
        return ResponseEntity.ok(service.getPostsWithFilters(filters, pageable));
    }

    @GetMapping("/{slug}")
    public ResponseEntity<PostDTO> getPost(@PathVariable String slug){
        return ResponseEntity.ok(service.getPostBySlug(slug));
    }

    
}
