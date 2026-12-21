package com.pedro.lucas.blog_api.posts;

import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;

import com.pedro.lucas.blog_api.posts.category.Category;
import com.pedro.lucas.blog_api.posts.tag.Tag;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;

public class PostSpecification {
    
    public static Specification<Post> withFilter(PostFilterRequest filters, PostType postType, boolean draftAccess){
        return Specification.allOf(
            hasTag(filters.tag()),
            hasCategory(filters.category()),
            isDraft(postType, draftAccess)
        );
    }

     public static Specification<Post> isDraft(PostType postType, boolean draftAccess){
        return (root, query, cb) -> {
            if (!draftAccess) {
                return cb.equal(root.<Boolean>get("draft"), false);
            }

            if(postType.equals(PostType.ALL)){
                return cb.conjunction();
            }

            return cb.equal(root.<Boolean>get("draft"), deciderDraftPost(postType));
        };
     }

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

    private static boolean deciderDraftPost(PostType postType){
        if (postType.equals(PostType.DRAFT)) {
            return true;
        }
        else if(postType.equals(PostType.NORMAL)){
            return false;
        }
        else {
            return false;
        }
    }

}
