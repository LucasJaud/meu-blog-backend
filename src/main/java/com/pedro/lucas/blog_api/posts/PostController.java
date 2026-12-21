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
    private final PostAccessPolicy postAccessPolicy;

    public PostController(PostService service, PostAccessPolicy postAccessPolicy){
        this.service = service;
        this.postAccessPolicy = postAccessPolicy;
    }

    @PostMapping
    public ResponseEntity<PostDTO> createPost(@RequestBody @Valid PostRequest request, Authentication authentication){
        PostDTO postDTO = service.handlePostCreation(request, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(postDTO);
    }

    @GetMapping
    public ResponseEntity<Page<PostDTO>> getPosts(@ModelAttribute PostFilterRequest filters,
        Pageable pageable, Authentication authentication){
        boolean draftAccess = postAccessPolicy.hasDraftPermission(authentication);
        return ResponseEntity.ok(service.getPostsWithFilters(filters, pageable, draftAccess));
    }

    @GetMapping("/{slug}")
    public ResponseEntity<PostDTO> getPost(@PathVariable String slug, Authentication authentication){
        boolean draftAccess = postAccessPolicy.hasDraftPermission(authentication);
        return ResponseEntity.ok(service.getPostBySlug(slug, draftAccess));
    }

    
}
