package com.pedro.lucas.blog_api.posts.tag;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;


public interface TagRepository extends JpaRepository<Tag, Integer>{
    
    Optional<Tag> findByName(String name);
}
