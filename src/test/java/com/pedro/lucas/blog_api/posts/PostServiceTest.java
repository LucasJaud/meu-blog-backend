package com.pedro.lucas.blog_api.posts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import com.pedro.lucas.blog_api.auth.Role;
import com.pedro.lucas.blog_api.auth.User;
import com.pedro.lucas.blog_api.auth.UserRepository;
import com.pedro.lucas.blog_api.err.InvalidUserRoleException;
import com.pedro.lucas.blog_api.err.ReadDraftPermissionException;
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
        PostRequest request = new PostRequest("Title", "Content", "Technology", false);
        Category category = new Category();
        category.setName("Technology");
        User owner = User.builder().username("owner").role(Role.OWNER).build();
        Post savedPost = Post.builder()
            .id(1)
            .title(request.title())
            .textBody(request.content())
            .category(category)
            .user(owner)
            .draft(false)
            .tags(Set.of())
            .build();

        when(categoryService.findCategoryByName("Technology")).thenReturn(category);
        when(tagService.extractTags("Content")).thenReturn(Set.of());
        when(userRepository.findByUsername("owner")).thenReturn(Optional.of(owner));
        when(repository.save(any(Post.class))).thenReturn(savedPost);

        postService.handlePostCreation(request, "owner");

        ArgumentCaptor<Post> postCaptor = ArgumentCaptor.forClass(Post.class);
        verify(repository).save(postCaptor.capture());
        assertThat(postCaptor.getValue().getSlug()).isEqualTo("title");
        assertThat(postCaptor.getValue().getDraft()).isFalse();
    }

    @Test
    void handlePostCreation_draftRequest_setsDraftTrue() {
        PostRequest request = new PostRequest("Title", "Content", "Technology", true);
        Category category = new Category();
        category.setName("Technology");
        User owner = User.builder().username("owner").role(Role.OWNER).build();
        Post savedPost = Post.builder()
            .id(1)
            .title(request.title())
            .textBody(request.content())
            .category(category)
            .user(owner)
            .draft(true)
            .tags(Set.of())
            .build();

        when(categoryService.findCategoryByName("Technology")).thenReturn(category);
        when(tagService.extractTags("Content")).thenReturn(Set.of());
        when(userRepository.findByUsername("owner")).thenReturn(Optional.of(owner));
        when(repository.save(any(Post.class))).thenReturn(savedPost);

        PostDTO result = postService.handlePostCreation(request, "owner");

        ArgumentCaptor<Post> postCaptor = ArgumentCaptor.forClass(Post.class);
        verify(repository).save(postCaptor.capture());
        assertThat(postCaptor.getValue().getDraft()).isTrue();
        assertThat(result.draft()).isTrue();
    }

    @Test
    void handlePostCreation_nullDraft_defaultsToPublished() {
        PostRequest request = new PostRequest("Title", "Content", "Technology", null);
        Category category = new Category();
        category.setName("Technology");
        User owner = User.builder().username("owner").role(Role.OWNER).build();
        Post savedPost = Post.builder()
            .id(1)
            .title(request.title())
            .textBody(request.content())
            .category(category)
            .user(owner)
            .draft(false)
            .tags(Set.of())
            .build();

        when(categoryService.findCategoryByName("Technology")).thenReturn(category);
        when(tagService.extractTags("Content")).thenReturn(Set.of());
        when(userRepository.findByUsername("owner")).thenReturn(Optional.of(owner));
        when(repository.save(any(Post.class))).thenReturn(savedPost);

        postService.handlePostCreation(request, "owner");

        ArgumentCaptor<Post> postCaptor = ArgumentCaptor.forClass(Post.class);
        verify(repository).save(postCaptor.capture());
        assertThat(postCaptor.getValue().getDraft()).isFalse();
    }

    @Test
    void getPostBySlug_publishedPostWithoutAccess_returnsPost() {
        Category category = new Category();
        Post post = Post.builder()
            .id(1)
            .slug("meu-post")
            .title("Meu Post")
            .textBody("Content")
            .category(category)
            .draft(false)
            .build();
        when(repository.findBySlug("meu-post")).thenReturn(Optional.of(post));

        PostDTO result = postService.getPostBySlug("meu-post", false);

        assertThat(result.slug()).isEqualTo("meu-post");
        assertThat(result.title()).isEqualTo("Meu Post");
        assertThat(result.draft()).isFalse();
    }

    @Test
    void getPostBySlug_nullDraftWithoutAccess_returnsPost() {
        Category category = new Category();
        Post post = Post.builder()
            .id(1)
            .slug("meu-post")
            .title("Meu Post")
            .textBody("Content")
            .category(category)
            .draft(null)
            .build();
        when(repository.findBySlug("meu-post")).thenReturn(Optional.of(post));

        PostDTO result = postService.getPostBySlug("meu-post", false);

        assertThat(result.slug()).isEqualTo("meu-post");
        assertThat(result.draft()).isNull();
    }

    @Test
    void getPostBySlug_draftPostWithoutAccess_throwsPermissionException() {
        Post post = Post.builder()
            .id(1)
            .slug("rascunho")
            .title("Rascunho")
            .textBody("Content")
            .draft(true)
            .build();
        when(repository.findBySlug("rascunho")).thenReturn(Optional.of(post));

        assertThatThrownBy(() -> postService.getPostBySlug("rascunho", false))
            .isInstanceOf(ReadDraftPermissionException.class)
            .hasMessageContaining("permissão");
    }

    @Test
    void getPostBySlug_draftPostWithAccess_returnsPost() {
        Category category = new Category();
        Post post = Post.builder()
            .id(1)
            .slug("rascunho")
            .title("Rascunho")
            .textBody("Content")
            .category(category)
            .draft(true)
            .build();
        when(repository.findBySlug("rascunho")).thenReturn(Optional.of(post));

        PostDTO result = postService.getPostBySlug("rascunho", true);

        assertThat(result.slug()).isEqualTo("rascunho");
        assertThat(result.draft()).isTrue();
    }

    @Test
    void getPostBySlug_missingPost_throwsNotFound() {
        when(repository.findBySlug("nao-existe")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> postService.getPostBySlug("nao-existe", false))
            .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
            .hasMessageContaining("404 NOT_FOUND");
    }

    @Test
    void getPostsWithFilters_mapsDraftAndPostTypeDelegation() {
        Pageable pageable = PageRequest.of(0, 10);
        Post published = Post.builder()
            .id(1)
            .slug("published")
            .title("Published")
            .textBody("Content")
            .draft(false)
            .build();
        Post draft = Post.builder()
            .id(2)
            .slug("draft")
            .title("Draft")
            .textBody("Content")
            .draft(true)
            .build();
        Page<Post> page = new PageImpl<>(List.of(published, draft), pageable, 2);
        when(repository.findAll(ArgumentMatchers.<Specification<Post>>any(), eq(pageable)))
            .thenReturn(page);

        PostFilterRequest filters = new PostFilterRequest(null, null, "ALL");
        Page<PostDTO> result = postService.getPostsWithFilters(filters, pageable, true);

        verify(repository).findAll(ArgumentMatchers.<Specification<Post>>any(), eq(pageable));
        assertThat(result.getContent())
            .extracting(PostDTO::slug, PostDTO::draft)
            .containsExactly(
                org.assertj.core.groups.Tuple.tuple("published", false),
                org.assertj.core.groups.Tuple.tuple("draft", true)
            );
    }

    @Test
    void handlePostCreation_adminRole_createsPost() {
        PostRequest request = new PostRequest("Title", "Content", "Technology", false);
        Category category = new Category();
        category.setName("Technology");
        User admin = User.builder().username("admin").role(Role.ADMIN).build();
        Post savedPost = Post.builder()
            .id(1)
            .title(request.title())
            .textBody(request.content())
            .category(category)
            .user(admin)
            .draft(false)
            .tags(Set.of())
            .build();

        when(categoryService.findCategoryByName("Technology")).thenReturn(category);
        when(tagService.extractTags("Content")).thenReturn(Set.of());
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(repository.save(any(Post.class))).thenReturn(savedPost);

        postService.handlePostCreation(request, "admin");

        verify(repository).save(any(Post.class));
    }

    @Test
    void handlePostCreation_visitorRole_rejectsPost() {
        PostRequest request = new PostRequest("Title", "Content", "Technology", null);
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
