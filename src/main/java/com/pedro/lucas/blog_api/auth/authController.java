package com.pedro.lucas.blog_api.auth;

import java.security.Principal;

import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;



@RestController
@RequestMapping("/api/v1/auth") 
public class authController {

    @GetMapping("/user")
    public Principal user(Principal user){
        return user;
    }
}
