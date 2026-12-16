package com.pedro.lucas.blog_api.posts;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.pedro.lucas.blog_api.posts.tag.TagService;

import jakarta.validation.Valid;

@RequestMapping("/api/v1/posts")
@RestController
public class PostController {

    private final PostService service;
    private final TagService tagService;

    public PostController(PostService service, TagService tagService){
        this.service = service;
        this.tagService = tagService;
    }

    public ResponseEntity<PostDTO> createPost(@RequestBody @Valid PostRequest request){

        return ResponseEntity.created(null).build();
    }

    
}
