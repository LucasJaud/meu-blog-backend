package com.pedro.lucas.blog_api.posts;

import java.text.Normalizer;
import java.time.Instant;
import java.util.Locale;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.pedro.lucas.blog_api.auth.Role;
import com.pedro.lucas.blog_api.auth.User;
import com.pedro.lucas.blog_api.auth.UserRepository;
import com.pedro.lucas.blog_api.err.InvalidUserRoleException;
import com.pedro.lucas.blog_api.err.ReadDraftPermissionException;
import com.pedro.lucas.blog_api.posts.category.Category;
import com.pedro.lucas.blog_api.posts.category.CategoryService;
import com.pedro.lucas.blog_api.posts.tag.Tag;
import com.pedro.lucas.blog_api.posts.tag.TagService;

import jakarta.transaction.Transactional;

@Service
public class PostService {

    private final PostRepository repository;
    private final CategoryService categoryService;
    private final TagService tagService;
    private final UserRepository userRepository;
    
    public PostService(
        PostRepository repository,
        CategoryService categoryService,
        TagService tagService,
        UserRepository userRepository
    ){
        this.repository = repository;
        this.categoryService = categoryService;
        this.tagService = tagService;
        this.userRepository = userRepository;
    }

    public Post createPost(PostRequest request, Category category, Set<Tag> tags, User user){
        Post newPost = new Post();
        newPost.setCategory(category);
        newPost.setTitle(request.title());
        newPost.setSlug(createUniqueSlug(request.title()));
        newPost.setTextBody(request.content());
        newPost.setCreatedAt(Instant.now());
        newPost.setUpdatedAt(Instant.now());
        newPost.setUser(user);
        newPost.setTags(tags);
        newPost.setDraft(request.draft() != null && request.draft());

        return repository.save(newPost);
    }

    @Transactional
    public PostDTO handlePostCreation(PostRequest request, String username){
        Category category = categoryService.findCategoryByName(request.category());
        Set<Tag> tags = tagService.extractTags(request.content());
        Set<Tag> persistentTags = tagService.saveTags(tags);
        User user = getAndValidateUser(username);
        Post savedPost = createPost(request, category, persistentTags, user);

        return new PostDTO(
            savedPost.getId(),
            savedPost.getSlug(),
            savedPost.getTitle(),
            savedPost.getTextBody(),
            savedPost.getCategory(),
            savedPost.getCreatedAt(),
            savedPost.getUpdatedAt(),
            savedPost.getDraft()
         );
    }

    private User getAndValidateUser(String username) throws UsernameNotFoundException,InvalidUserRoleException{
        User user = userRepository.findByUsername(username).orElseThrow(() -> new UsernameNotFoundException("Usuário não encontrado!"));
        if(!user.getRole().equals(Role.OWNER) && !user.getRole().equals(Role.ADMIN)){
            throw new InvalidUserRoleException("Usuário não tem permissão para criar posts!");
        }
        return user;
    }

    public Page<PostDTO> getPostsWithFilters(PostFilterRequest filters, Pageable pageable, boolean draftAccess){
        PostType postType = convertStringToPostType(filters.postType());
        return repository.findAll(PostSpecification.withFilter(filters, postType, draftAccess), pageable)
        .map(post -> new PostDTO(
            post.getId(),
            post.getSlug(),
            post.getTitle(),
            post.getTextBody(),
            post.getCategory(),
            post.getCreatedAt(),
            post.getUpdatedAt(),
            post.getDraft())
        );
    }

    public PostDTO getPostBySlug(String slug, boolean draftAccess){
        Post post = repository.findBySlug(slug)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Post não encontrado!"));

        if(Boolean.TRUE.equals(post.getDraft()) && !draftAccess){
            throw new ReadDraftPermissionException("voce não possui permissão para ver esse post!");
        }

        return new PostDTO(
            post.getId(),
            post.getSlug(),
            post.getTitle(),
            post.getTextBody(),
            post.getCategory(),
            post.getCreatedAt(),
            post.getUpdatedAt(),
            post.getDraft()
        );
    }

    private String createUniqueSlug(String title){
        String baseSlug = Normalizer.normalize(title, Normalizer.Form.NFD)
            .replaceAll("\\p{M}+", "")
            .toLowerCase(Locale.ROOT)
            .replaceAll("[^a-z0-9]+", "-")
            .replaceAll("(^-|-$)", "");

        if (baseSlug.isBlank()) {
            baseSlug = "post";
        }

        String slug = baseSlug;
        int suffix = 2;
        while (repository.existsBySlug(slug)) {
            slug = baseSlug + "-" + suffix++;
        }
        return slug;
    }

    private PostType convertStringToPostType(String postType){
        if(postType == null || postType.isBlank()){
            return PostType.NORMAL;
        }

        try {
            return PostType.valueOf(postType.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex){
            return PostType.NORMAL;
        }
    }

}
