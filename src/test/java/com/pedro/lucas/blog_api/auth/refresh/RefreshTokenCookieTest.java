package com.pedro.lucas.blog_api.auth.refresh;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseCookie;

class RefreshTokenCookieTest {

    private static final long REFRESH_EXPIRATION_MS = 604_800_000L;

    @Test
    void create_buildsHttpOnlyCookieWithConfiguredAttributes() {
        // Given
        RefreshTokenCookie refreshTokenCookie =
            new RefreshTokenCookie("/api/v1/auth", false, "Lax", REFRESH_EXPIRATION_MS);

        // When
        ResponseCookie actualCookie = refreshTokenCookie.create("raw-refresh-token");

        // Then
        assertThat(actualCookie.getName()).isEqualTo(RefreshTokenCookie.COOKIE_NAME);
        assertThat(actualCookie.getValue()).isEqualTo("raw-refresh-token");
        assertThat(actualCookie.isHttpOnly()).isTrue();
        assertThat(actualCookie.isSecure()).isFalse();
        assertThat(actualCookie.getPath()).isEqualTo("/api/v1/auth");
        assertThat(actualCookie.getSameSite()).isEqualTo("Lax");
        assertThat(actualCookie.getMaxAge()).isEqualTo(Duration.ofDays(7));
    }

    @Test
    void create_secureEnabled_marksCookieSecure() {
        // Given
        RefreshTokenCookie refreshTokenCookie =
            new RefreshTokenCookie("/api/v1/auth", true, "Lax", REFRESH_EXPIRATION_MS);

        // When
        ResponseCookie actualCookie = refreshTokenCookie.create("raw-refresh-token");

        // Then
        assertThat(actualCookie.isSecure()).isTrue();
    }

    @Test
    void clear_buildsExpiredCookieWithSameAttributes() {
        // Given
        RefreshTokenCookie refreshTokenCookie =
            new RefreshTokenCookie("/api/v1/auth", false, "Lax", REFRESH_EXPIRATION_MS);

        // When
        ResponseCookie actualCookie = refreshTokenCookie.clear();

        // Then
        assertThat(actualCookie.getName()).isEqualTo(RefreshTokenCookie.COOKIE_NAME);
        assertThat(actualCookie.getValue()).isEmpty();
        assertThat(actualCookie.isHttpOnly()).isTrue();
        assertThat(actualCookie.getPath()).isEqualTo("/api/v1/auth");
        assertThat(actualCookie.getSameSite()).isEqualTo("Lax");
        assertThat(actualCookie.getMaxAge()).isZero();
    }

    @Test
    void create_sameSiteNoneWithSecure_buildsCrossSiteCookie() {
        // Given
        RefreshTokenCookie refreshTokenCookie =
            new RefreshTokenCookie("/api/v1/auth", true, "None", REFRESH_EXPIRATION_MS);

        // When
        ResponseCookie actualCookie = refreshTokenCookie.create("raw-refresh-token");

        // Then
        assertThat(actualCookie.getSameSite()).isEqualTo("None");
        assertThat(actualCookie.isSecure()).isTrue();
        assertThat(actualCookie.isHttpOnly()).isTrue();
    }

    @Test
    void constructor_sameSiteNoneWithoutSecure_throwsIllegalArgument() {
        assertThatThrownBy(() -> new RefreshTokenCookie("/api/v1/auth", false, "None", REFRESH_EXPIRATION_MS))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("SameSite=None exige um cookie de refresh seguro");
    }

    @Test
    void constructor_invalidExpiration_throwsIllegalArgument() {
        assertThatThrownBy(() -> new RefreshTokenCookie("/api/v1/auth", false, "Lax", 0))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
