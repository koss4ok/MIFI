package ru.mifi.course.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mifi.course.dto.ProfileDto;
import ru.mifi.course.dto.UserDto;
import ru.mifi.course.dto.UserRequest;
import ru.mifi.course.entity.Profile;
import ru.mifi.course.entity.User;
import ru.mifi.course.exception.DuplicateResourceException;
import ru.mifi.course.exception.ResourceNotFoundException;
import ru.mifi.course.repository.CourseRepository;
import ru.mifi.course.repository.CourseReviewRepository;
import ru.mifi.course.repository.EnrollmentRepository;
import ru.mifi.course.repository.ProfileRepository;
import ru.mifi.course.repository.QuizSubmissionRepository;
import ru.mifi.course.repository.SubmissionRepository;
import ru.mifi.course.repository.UserRepository;

@Service
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;
    private final ProfileRepository profileRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final SubmissionRepository submissionRepository;
    private final QuizSubmissionRepository quizSubmissionRepository;
    private final CourseReviewRepository courseReviewRepository;
    private final CourseRepository courseRepository;

    public UserService(UserRepository userRepository,
                       ProfileRepository profileRepository,
                       EnrollmentRepository enrollmentRepository,
                       SubmissionRepository submissionRepository,
                       QuizSubmissionRepository quizSubmissionRepository,
                       CourseReviewRepository courseReviewRepository,
                       CourseRepository courseRepository) {
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.submissionRepository = submissionRepository;
        this.quizSubmissionRepository = quizSubmissionRepository;
        this.courseReviewRepository = courseReviewRepository;
        this.courseRepository = courseRepository;
    }

    public List<UserDto> findAll() {
        return userRepository.findAll().stream()
                .map(user -> new UserDto(user.getId(), user.getName(), user.getEmail(), user.getRole()))
                .toList();
    }

    public UserDto findById(Long id) {
        User user = requireById(id);
        return new UserDto(user.getId(), user.getName(), user.getEmail(), user.getRole());
    }

    public ProfileDto getProfile(Long userId) {
        Profile profile = profileRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Профиль пользователя " + userId + " не найден"));
        return new ProfileDto(profile.getId(), profile.getUser().getId(),
                profile.getBio(), profile.getAvatarUrl());
    }

    /**
     * Возвращает пользователя или бросает исключение. Используется другими сервисами.
     */
    public User requireById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Пользователь с id " + id + " не найден"));
    }

    @Transactional
    public UserDto create(UserRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new DuplicateResourceException("Пользователь с email " + request.email() + " уже существует");
        }
        User user = new User(request.name(), request.email(), request.role());
        fillProfile(user, request.bio(), request.avatarUrl());
        User saved = userRepository.save(user);
        return new UserDto(saved.getId(), saved.getName(), saved.getEmail(), saved.getRole());
    }

    @Transactional
    public UserDto update(Long id, UserRequest request) {
        User user = requireById(id);
        if (!user.getEmail().equalsIgnoreCase(request.email())
                && userRepository.existsByEmail(request.email())) {
            throw new DuplicateResourceException("Пользователь с email " + request.email() + " уже существует");
        }
        user.setName(request.name());
        user.setEmail(request.email());
        user.setRole(request.role());
        fillProfile(user, request.bio(), request.avatarUrl());
        return new UserDto(user.getId(), user.getName(), user.getEmail(), user.getRole());
    }

    @Transactional
    public void delete(Long id) {
        User user = requireById(id);
        if (enrollmentRepository.countByStudentId(id) > 0
                || submissionRepository.countByStudentId(id) > 0
                || quizSubmissionRepository.countByStudentId(id) > 0
                || courseReviewRepository.countByStudentId(id) > 0
                || courseRepository.countByTeacherId(id) > 0) {
            throw new IllegalStateException("Нельзя удалить пользователя с связанными курсами, записями или оценками");
        }
        userRepository.delete(user);
    }

    private void fillProfile(User user, String bio, String avatarUrl) {
        if (bio == null && avatarUrl == null) {
            return;
        }
        Profile profile = user.getProfile() != null ? user.getProfile() : new Profile();
        if (bio != null) {
            profile.setBio(bio);
        }
        if (avatarUrl != null) {
            profile.setAvatarUrl(avatarUrl);
        }
        profile.setUser(user);
        user.setProfile(profile);
    }
}
