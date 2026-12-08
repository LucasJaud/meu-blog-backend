package com.pedro.lucas.blog_api.err;

public class InvalidOAuthEmailException extends RuntimeException {

    public InvalidOAuthEmailException(String msg) {
        super(msg);
    }
}
