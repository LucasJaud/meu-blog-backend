package com.pedro.lucas.blog_api.posts;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.pedro.lucas.blog_api.auth.Role;
import com.pedro.lucas.blog_api.auth.User;
import com.pedro.lucas.blog_api.auth.UserRepository;
import com.pedro.lucas.blog_api.posts.category.Category;
import com.pedro.lucas.blog_api.posts.category.CategoryRepository;
import com.pedro.lucas.blog_api.support.PostgresTestContainer;

@DataJpaTest(properties = "spring.jpa.show-sql=false")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ImportAutoConfiguration(FlywayAutoConfiguration.class)
class PostSpecificationTest {

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    private final PostFilterRequest noFilters = new PostFilterRequest(null, null, null);

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        PostgresTestContainer.registerDatasource(registry);
    }

    @BeforeEach
    void setUp() {
        User owner = userRepository.save(User.builder()
            .username("owner")
            .name("Owner")
            .password("encoded-password")
            .role(Role.OWNER)
            .build());
        Category category = categoryRepository.save(new Category(null, "Tecnologia"));

        postRepository.saveAll(List.of(
            newPost("published-1", false, owner, category),
            newPost("published-2", false, owner, category),
            newPost("draft-1", true, owner, category)
        ));
        postRepository.flush();
    }

    @Test
    void withFilter_withoutDraftAccess_forcesPublishedForAnyPostType() {
        for (PostType postType : new PostType[] {PostType.DRAFT, PostType.NORMAL, PostType.ALL, null}) {
            List<Post> result = postRepository.findAll(
                PostSpecification.withFilter(noFilters, postType, false)
            );

            assertThat(result)
                .extracting(Post::getSlug)
                .containsExactlyInAnyOrder("published-1", "published-2");
        }
    }

    @Test
    void withFilter_withDraftAccessAndAll_returnsAllPosts() {
        List<Post> result = postRepository.findAll(
            PostSpecification.withFilter(noFilters, PostType.ALL, true)
        );

        assertThat(result)
            .extracting(Post::getSlug)
            .containsExactlyInAnyOrder("published-1", "published-2", "draft-1");
    }

    @Test
    void withFilter_withDraftAccessAndDraft_returnsOnlyDrafts() {
        List<Post> result = postRepository.findAll(
            PostSpecification.withFilter(noFilters, PostType.DRAFT, true)
        );

        assertThat(result)
            .extracting(Post::getSlug)
            .containsExactly("draft-1");
    }

    @Test
    void withFilter_withDraftAccessAndNormal_returnsOnlyPublished() {
        List<Post> result = postRepository.findAll(
            PostSpecification.withFilter(noFilters, PostType.NORMAL, true)
        );

        assertThat(result)
            .extracting(Post::getSlug)
            .containsExactlyInAnyOrder("published-1", "published-2");
    }

    private Post newPost(String slug, boolean draft, User owner, Category category) {
        return Post.builder()
            .title(slug)
            .slug(slug)
            .textBody("Content of " + slug)
            .draft(draft)
            .user(owner)
            .category(category)
            .build();
    }
}
