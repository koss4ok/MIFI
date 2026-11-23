package ru.mifi.course.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mifi.course.dto.CategoryDto;
import ru.mifi.course.entity.Category;
import ru.mifi.course.exception.DuplicateResourceException;
import ru.mifi.course.exception.ResourceNotFoundException;
import ru.mifi.course.repository.CategoryRepository;
import ru.mifi.course.repository.CourseRepository;

@Service
@Transactional(readOnly = true)
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final CourseRepository courseRepository;

    public CategoryService(CategoryRepository categoryRepository, CourseRepository courseRepository) {
        this.categoryRepository = categoryRepository;
        this.courseRepository = courseRepository;
    }

    public List<CategoryDto> findAll() {
        return categoryRepository.findAll().stream()
                .map(category -> new CategoryDto(category.getId(), category.getName()))
                .toList();
    }

    public CategoryDto findById(Long id) {
        return categoryRepository.findById(id)
                .map(category -> new CategoryDto(category.getId(), category.getName()))
                .orElseThrow(() -> new ResourceNotFoundException("Категория с id " + id + " не найдена"));
    }

    @Transactional
    public CategoryDto create(String name) {
        if (categoryRepository.existsByNameIgnoreCase(name)) {
            throw new DuplicateResourceException("Категория с названием «" + name + "» уже существует");
        }
        Category category = categoryRepository.save(new Category(name));
        return new CategoryDto(category.getId(), category.getName());
    }

    @Transactional
    public CategoryDto update(Long id, String name) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Категория с id " + id + " не найдена"));
        if (!category.getName().equalsIgnoreCase(name) && categoryRepository.existsByNameIgnoreCase(name)) {
            throw new DuplicateResourceException("Категория с названием «" + name + "» уже существует");
        }
        category.setName(name);
        return new CategoryDto(category.getId(), category.getName());
    }

    @Transactional
    public void delete(Long id) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Категория с id " + id + " не найдена"));
        if (courseRepository.existsByCategoryId(id)) {
            throw new IllegalStateException("Нельзя удалить категорию, в которой есть курсы");
        }
        categoryRepository.delete(category);
    }
}
