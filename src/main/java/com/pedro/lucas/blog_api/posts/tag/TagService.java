package com.pedro.lucas.blog_api.posts.tag;

import org.springframework.stereotype.Service;

@Service
public class TagService {
    
    private final TagRepository repository;

    public TagService(TagRepository repository){
        this.repository = repository;
    }

}
