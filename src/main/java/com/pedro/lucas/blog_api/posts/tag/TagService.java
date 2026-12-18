package com.pedro.lucas.blog_api.posts.tag;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;

import jakarta.transaction.Transactional;

@Service
public class TagService {
    
    private final TagRepository repository;

    public TagService(TagRepository repository){
        this.repository = repository;
    }
    
    public Set<Tag> extractTags(String content){
        Set<Tag> tags = new HashSet<>();

        Pattern pattern = Pattern.compile("#([\\p{L}\\p{N}_]+)");
        Matcher matcher = pattern.matcher(content);

        while (matcher.find()){
            Tag tag = new Tag();
            tag.setName(matcher.group(1).toLowerCase());
            tags.add(tag);
        }
        return tags;
    }

    @Transactional
    public Set<Tag> saveTags(Set<Tag> tags){
        Set<Tag> newTags = new HashSet<>();
        Set<Tag> allTags = new HashSet<>();
        for(Tag tag : tags){
            Optional<Tag> foundTag = repository.findByName(tag.getName().toLowerCase());
            if(foundTag.isEmpty()){
                newTags.add(tag);
                continue;
            }
            allTags.add(foundTag.get());
        }

        List<Tag> SavedTags = repository.saveAll(newTags);
        allTags.addAll(SavedTags);
        return allTags;
    }
}
