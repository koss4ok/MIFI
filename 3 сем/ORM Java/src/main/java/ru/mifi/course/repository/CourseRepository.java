package ru.mifi.course.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.mifi.course.entity.Course;

public interface CourseRepository extends JpaRepository<Course, Long> {

    List<Course> findAllByOrderByTitleAsc();

    List<Course> findByTeacherId(Long teacherId);

    List<Course> findByCategoryId(Long categoryId);

    boolean existsByCategoryId(Long categoryId);

    long countByTeacherId(Long teacherId);

    @Query("select c from Course c left join fetch c.category left join fetch c.teacher where c.id = :id")
    Optional<Course> findDetailedById(@Param("id") Long id);

    @Query("select c from Course c left join fetch c.modules where c.id = :id")
    Optional<Course> findWithModulesById(@Param("id") Long id);
}
