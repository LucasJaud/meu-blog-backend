package com.pedro.lucas.blog_api.posts;

import org.hibernate.query.Page;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PostRepository extends  JpaRepository<Post, Integer>,JpaSpecificationExecutor<Post> {
    
    // @Query("""
    //     SELECT p from Post p 
    //     WHERE (:title is NULL OR LOWER(p.title) LIKE LOWER(CONCAT()))
    //     """)
    // Page<Post> searchPosts(
    //     @Param("category") String category,
    //     @Param("title") String title,
    //     @Param("tag") String tag);

}
