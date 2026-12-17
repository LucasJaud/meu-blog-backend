package com.pedro.lucas.blog_api.posts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.pedro.lucas.blog_api.auth.Role;
import com.pedro.lucas.blog_api.auth.User;
import com.pedro.lucas.blog_api.auth.UserRepository;
import com.pedro.lucas.blog_api.err.InvalidUserRoleException;
import com.pedro.lucas.blog_api.posts.category.Category;
import com.pedro.lucas.blog_api.posts.category.CategoryService;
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

        ArgumentCaptor<Post> postCaptor = ArgumentCaptor.forClass(Post.class);
        verify(repository).save(postCaptor.capture());
        assertThat(postCaptor.getValue().getSlug()).isEqualTo("title");
    }

    @Test
    void getPostBySlug_returnsPost() {
        Category category = new Category();
        Post post = Post.builder()
            .id(1)
            .slug("meu-post")
            .title("Meu Post")
            .textBody("Content")
            .category(category)
            .build();
        when(repository.findBySlug("meu-post")).thenReturn(Optional.of(post));

        PostDTO result = postService.getPostBySlug("meu-post");

        assertThat(result.slug()).isEqualTo("meu-post");
        assertThat(result.title()).isEqualTo("Meu Post");
    }

    @Test
    void getPostBySlug_missingPost_throwsNotFound() {
        when(repository.findBySlug("nao-existe")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> postService.getPostBySlug("nao-existe"))
            .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
            .hasMessageContaining("404 NOT_FOUND");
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
