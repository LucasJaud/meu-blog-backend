package com.pedro.lucas.blog_api.posts;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.pedro.lucas.blog_api.auth.Role;
import com.pedro.lucas.blog_api.auth.User;
import com.pedro.lucas.blog_api.auth.UserRepository;
import com.pedro.lucas.blog_api.err.InvalidUserRoleException;
import com.pedro.lucas.blog_api.posts.category.Category;
import com.pedro.lucas.blog_api.posts.category.CategoryService;
import com.pedro.lucas.blog_api.posts.tag.Tag;
import com.pedro.lucas.blog_api.posts.tag.TagService;

@ExtendWith(MockitoExtension.class)
class PostServiceTest {

    @Mock
    private PostRepository repository;

    @Mock
    private CategoryService categoryService;

    @Mock
    private TagService tagService;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private PostService postService;

    @Test
    void handlePostCreation_ownerRole_createsPost() {
        PostRequest request = new PostRequest("Title", "Content", "Technology");
        Category category = new Category();
        category.setName("Technology");
        User owner = User.builder().username("owner").role(Role.OWNER).build();
        Post savedPost = Post.builder()
            .id(1)
            .title(request.title())
            .textBody(request.content())
            .category(category)
            .user(owner)
            .tags(Set.of())
            .build();

        when(categoryService.findCategoryByName("Technology")).thenReturn(category);
        when(tagService.extractTags("Content")).thenReturn(Set.of());
        when(userRepository.findByUsername("owner")).thenReturn(Optional.of(owner));
        when(repository.save(org.mockito.ArgumentMatchers.any(Post.class))).thenReturn(savedPost);

        postService.handlePostCreation(request, "owner");

        verify(repository).save(org.mockito.ArgumentMatchers.any(Post.class));
    }

    @Test
    void handlePostCreation_adminRole_createsPost() {
        PostRequest request = new PostRequest("Title", "Content", "Technology");
        Category category = new Category();
        category.setName("Technology");
        User admin = User.builder().username("admin").role(Role.ADMIN).build();
        Post savedPost = Post.builder()
            .id(1)
            .title(request.title())
            .textBody(request.content())
            .category(category)
            .user(admin)
            .tags(Set.of())
            .build();

        when(categoryService.findCategoryByName("Technology")).thenReturn(category);
        when(tagService.extractTags("Content")).thenReturn(Set.of());
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(repository.save(org.mockito.ArgumentMatchers.any(Post.class))).thenReturn(savedPost);

        postService.handlePostCreation(request, "admin");

        verify(repository).save(org.mockito.ArgumentMatchers.any(Post.class));
    }

    @Test
    void handlePostCreation_visitorRole_rejectsPost() {
        PostRequest request = new PostRequest("Title", "Content", "Technology");
        Category category = new Category();
        category.setName("Technology");
        User visitor = User.builder().username("visitor").role(Role.VISITOR).build();

        when(categoryService.findCategoryByName("Technology")).thenReturn(category);
        when(tagService.extractTags("Content")).thenReturn(Set.of());
        when(userRepository.findByUsername("visitor")).thenReturn(Optional.of(visitor));

        assertThatThrownBy(() -> postService.handlePostCreation(request, "visitor"))
            .isInstanceOf(InvalidUserRoleException.class);

        verifyNoInteractions(repository);
    }
}
