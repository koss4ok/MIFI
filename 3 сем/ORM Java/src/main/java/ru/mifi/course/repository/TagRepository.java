package ru.mifi.course.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.mifi.course.entity.Tag;

public interface TagRepository extends JpaRepository<Tag, Long> {

    Optional<Tag> findByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCase(String name);
}
