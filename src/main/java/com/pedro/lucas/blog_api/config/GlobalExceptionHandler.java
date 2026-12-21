package com.pedro.lucas.blog_api.config;

import java.time.Instant;
import java.util.Objects;

import com.pedro.lucas.blog_api.err.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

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

    @ExceptionHandler(InvalidCategoryException.class)
    public ResponseEntity<CustomResponseException> handlerInvalidCategoryException(InvalidCategoryException ex){
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(buildCustomReponse(ex));
    }

    @ExceptionHandler(InvalidUserRoleException.class)
    public ResponseEntity<CustomResponseException> handleInvalidUserRoleException(InvalidUserRoleException ex){
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(buildCustomReponse(ex));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<CustomResponseException> handlerMethodArgumentNotValidException(MethodArgumentNotValidException ex){
        String message = ex.getBindingResult().getAllErrors().stream()
            .map(ObjectError::getDefaultMessage)
            .filter(Objects::nonNull)
            .findFirst()
            .orElse("Requisição inválida");
        CustomResponseException response = new CustomResponseException(
            ex.getClass().toString(),
            message,
            Instant.now()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(InvalidUsernameOrPasswordException.class)
    public ResponseEntity<CustomResponseException> handleInvalidUsernameOrPasswordException(InvalidUsernameOrPasswordException ex){
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(buildCustomReponse(ex));
    }

    @ExceptionHandler(ReadDraftPermissionException.class)
    public ResponseEntity<CustomResponseException> handleReadDraftPermissionException(ReadDraftPermissionException ex){
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(buildCustomReponse(ex));
    }

    private CustomResponseException buildCustomReponse(Exception ex){
        return new CustomResponseException(ex.getClass().toString(), ex.getMessage(), Instant.now());
    }
    
}
