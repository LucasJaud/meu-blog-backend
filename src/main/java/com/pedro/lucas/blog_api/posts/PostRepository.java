package com.pedro.lucas.blog_api.posts;

import java.util.Optional;


import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface PostRepository extends  JpaRepository<Post, Integer>,JpaSpecificationExecutor<Post> {

    boolean existsBySlug(String slug);

    Optional<Post> findBySlug(String slug);

}
