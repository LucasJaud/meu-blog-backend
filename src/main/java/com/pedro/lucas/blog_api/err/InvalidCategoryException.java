package com.pedro.lucas.blog_api.err;

public class InvalidCategoryException extends RuntimeException{

    public InvalidCategoryException(String msg){
        super(msg);
    }
    
}
