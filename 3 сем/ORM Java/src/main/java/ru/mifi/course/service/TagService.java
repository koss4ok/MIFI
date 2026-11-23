package ru.mifi.course.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mifi.course.dto.TagDto;
import ru.mifi.course.entity.Tag;
import ru.mifi.course.exception.DuplicateResourceException;
import ru.mifi.course.exception.ResourceNotFoundException;
import ru.mifi.course.repository.TagRepository;

@Service
@Transactional(readOnly = true)
public class TagService {

    private final TagRepository tagRepository;

    public TagService(TagRepository tagRepository) {
        this.tagRepository = tagRepository;
    }

    public List<TagDto> findAll() {
        return tagRepository.findAll().stream()
                .map(tag -> new TagDto(tag.getId(), tag.getName()))
                .toList();
    }

    public TagDto findById(Long id) {
        return tagRepository.findById(id)
                .map(tag -> new TagDto(tag.getId(), tag.getName()))
                .orElseThrow(() -> new ResourceNotFoundException("Тег с id " + id + " не найден"));
    }

    @Transactional
    public TagDto create(String name) {
        if (tagRepository.existsByNameIgnoreCase(name)) {
            throw new DuplicateResourceException("Тег «" + name + "» уже существует");
        }
        Tag tag = tagRepository.save(new Tag(name));
        return new TagDto(tag.getId(), tag.getName());
    }

    /**
     * Находит тег по имени без учёта регистра или создаёт новый.
     * Удобно при наполнении демонстрационными данными.
     */
    @Transactional
    public Tag getOrCreate(String name) {
        return tagRepository.findByNameIgnoreCase(name)
                .orElseGet(() -> tagRepository.save(new Tag(name)));
    }
}
