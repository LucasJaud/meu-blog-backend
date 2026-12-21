package com.pedro.lucas.blog_api.posts;

import com.pedro.lucas.blog_api.auth.Role;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;

import java.util.Set;

@Component
public class PostAccessPolicy {

    private static final Set<String> DRAFT_ROLES = Set.of(Role.OWNER.name(),Role.ADMIN.name());

    public boolean hasDraftPermission(Authentication authentication){
        if(authentication == null){
            return false;
        }

        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority).anyMatch(DRAFT_ROLES::contains);
    }
}
