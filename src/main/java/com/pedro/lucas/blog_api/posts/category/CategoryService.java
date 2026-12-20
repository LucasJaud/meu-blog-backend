package com.pedro.lucas.blog_api.posts.category;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.pedro.lucas.blog_api.err.CategoryAlreadyExistsException;
import com.pedro.lucas.blog_api.err.InvalidCategoryException;

@Service
public class CategoryService {
    

    private final CategoryRepository repository;

    public CategoryService(CategoryRepository repository){
        this.repository = repository;
    }

    public void createCategory(CategoryRequest categoryRequest) throws CategoryAlreadyExistsException{
        if(repository.findByName(categoryRequest.category()).isPresent()){
            throw new CategoryAlreadyExistsException("Categoria já existe!");
        }

        Category newCategory = new Category();
        newCategory.setName(categoryRequest.category().toLowerCase());
        repository.save(newCategory);
    }

    public Category findCategoryByName(String name){
        return repository.findByName(name)
            .orElseThrow(() -> new InvalidCategoryException("Categoria não existe!"));
    }

    public List<Category> getAllCategories(){
        return repository.findAll();
    }

    public void deleteCategory(Integer id){
        repository.deleteById(id);
    }

}
