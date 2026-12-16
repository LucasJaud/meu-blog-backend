package com.pedro.lucas.blog_api.posts;

import org.springframework.stereotype.Service;

@Service
public class PostService {

    private final PostRepository repository;
    
    public PostService(PostRepository repository){
        this.repository = repository;
    }
    
}
