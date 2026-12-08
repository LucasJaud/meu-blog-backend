package com.pedro.lucas.blog_api.err;

import java.time.Instant;

public record CustomResponseException(String name, String msg, Instant datetime) {
    
}
