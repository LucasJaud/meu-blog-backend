package com.pedro.lucas.blog_api.err;

public class CategoryAlreadyExistsException extends RuntimeException{
    
    public CategoryAlreadyExistsException(String msg){
        super(msg);
    }
}
