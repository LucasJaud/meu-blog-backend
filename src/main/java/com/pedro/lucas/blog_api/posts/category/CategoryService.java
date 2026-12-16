package com.pedro.lucas.blog_api.posts.category;

import java.util.List;

import org.springframework.stereotype.Service;

import com.pedro.lucas.blog_api.err.CategoryAlreadyExistsException;

@Service
public class CategoryService {
    

    private final CategoryRepository repository;

    public CategoryService(CategoryRepository repository){
        this.repository = repository;
    }

    public void createCategory(String name) throws CategoryAlreadyExistsException{
        if(repository.findByName(name).isPresent()){
            throw new CategoryAlreadyExistsException("Categoria ja existe!");
        }

        Category newCategory = new Category();
        newCategory.setName(name);
        repository.save(newCategory);
    }

    public List<Category> getAllCategories(){
        return repository.findAll();
    }

    public void deleteCategory(Integer id){
        repository.deleteById(id);
    }

}
