package com.pedro.lucas.blog_api.err;

public class ReadDraftPermissionException extends RuntimeException {
    public ReadDraftPermissionException(String message) {
        super(message);
    }
}
