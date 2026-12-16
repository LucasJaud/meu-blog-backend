package com.pedro.lucas.blog_api.posts;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PostRepository extends  JpaRepository<Post, Integer>{
    
}
