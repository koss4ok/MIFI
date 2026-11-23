package ru.mifi.course.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.mifi.course.entity.Module;

public interface ModuleRepository extends JpaRepository<Module, Long> {

    List<Module> findByCourseIdOrderByOrderIndexAsc(Long courseId);
}
