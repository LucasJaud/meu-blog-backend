package com.pedro.lucas.blog_api.posts;

import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;

import com.pedro.lucas.blog_api.posts.category.Category;
import com.pedro.lucas.blog_api.posts.tag.Tag;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;

public class PostSpecification {
    
    public static Specification<Post> withFilter(PostFilterRequest filters){
        return Specification.allOf(
            hasTag(filters.tag()),
            hasCategory(filters.category())
        );
    }

    // public static Specification<Post> hasTitle(String title){
    //     return (root, query, cb) -> {
    //         if(title == null || title.isBlank()){
    //             return cb.conjunction();
    //         }
                    
    //         String pattern = "%" + title.trim().toLowerCase(Locale.ROOT) + "%";
    //         return cb.like(cb.lower(root.<String>get("title")), pattern);
    //     };
    // }

    public static Specification<Post> hasTag(String tagName){
        return (root, query, cb) -> {
            if(tagName == null || tagName.isBlank()){
                return cb.conjunction();
            }

            Join<Post, Tag> tag = root.join("tags", JoinType.INNER);
            return cb.equal(
                cb.lower(tag.<String>get("name")),
                tagName.trim().toLowerCase(Locale.ROOT)
            );
        };
    }

    public static Specification<Post> hasCategory(String categoryName){
        return (root, query, cb) -> {
            if(categoryName == null || categoryName.isBlank()){
                return cb.conjunction();
            }
            Join<Post, Category> category = root.join("category", JoinType.INNER);
            return cb.equal(
                cb.lower(category.<String>get("name")),
                categoryName.trim().toLowerCase(Locale.ROOT)
            );
        };
        
    }

}
