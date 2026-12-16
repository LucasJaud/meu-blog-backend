package com.pedro.lucas.blog_api.config;

import java.time.Instant;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

import com.pedro.lucas.blog_api.err.CategoryAlreadyExistsException;
import com.pedro.lucas.blog_api.err.CustomResponseException;
import com.pedro.lucas.blog_api.err.UsernameAlreadyExistsException;

import jakarta.servlet.http.HttpServletRequest;

@ControllerAdvice 
public class GlobalExceptionHandler {
    
    // @ExceptionHandler(UsernameAlreadyExistsException.class)
    // public ResponseEntity<CustomResponseException> handleUsernameAlreadyExistsException(UsernameAlreadyExistsException ex, HttpServletRequest request){
    //     return ResponseEntity
    //     .status(HttpStatus.BAD_REQUEST)
    //     .body(buildCustomReponse(ex));
    // }

    @ExceptionHandler(CategoryAlreadyExistsException.class)
    public ResponseEntity<CustomResponseException> handleCategoryAlreadyExistsException(CategoryAlreadyExistsException ex){
        return ResponseEntity.badRequest().body(buildCustomReponse(ex));
    }

    private CustomResponseException buildCustomReponse(Exception ex){
        return new CustomResponseException(ex.getClass().toString(), ex.getMessage(), Instant.now());
    }
    
}
