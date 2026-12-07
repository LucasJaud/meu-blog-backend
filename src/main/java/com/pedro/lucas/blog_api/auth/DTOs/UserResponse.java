package com.pedro.lucas.blog_api.auth.DTOs;

import com.pedro.lucas.blog_api.auth.Role;

public record UserResponse(Integer id, String email, String name, Role role) {
    
}
