package com.pedro.lucas.blog_api.err;

public class InvalidUserRoleException extends RuntimeException{
    
    public InvalidUserRoleException(String msg){
        super(msg);
    }
}
