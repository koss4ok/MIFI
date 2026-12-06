package ru.mifi.course.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mifi.course.dto.OptionDto;
import ru.mifi.course.dto.QuestionDto;
import ru.mifi.course.dto.QuestionRequest;
import ru.mifi.course.dto.QuizDto;
import ru.mifi.course.dto.QuizRequest;
import ru.mifi.course.dto.QuizResultDto;
import ru.mifi.course.dto.TakeQuizResultDto;
import ru.mifi.course.entity.AnswerOption;
import ru.mifi.course.entity.Module;
import ru.mifi.course.entity.Question;
import ru.mifi.course.entity.Quiz;
import ru.mifi.course.entity.QuizSubmission;
import ru.mifi.course.entity.Role;
import ru.mifi.course.entity.User;
import ru.mifi.course.exception.ResourceNotFoundException;
import ru.mifi.course.repository.AnswerOptionRepository;
import ru.mifi.course.repository.ModuleRepository;
import ru.mifi.course.repository.QuestionRepository;
import ru.mifi.course.repository.QuizRepository;
import ru.mifi.course.repository.QuizSubmissionRepository;
import ru.mifi.course.repository.UserRepository;

@Service
@Transactional(readOnly = true)
public class QuizService {

    private final QuizRepository quizRepository;
    private final QuestionRepository questionRepository;
    private final AnswerOptionRepository answerOptionRepository;
    private final QuizSubmissionRepository quizSubmissionRepository;
    private final ModuleRepository moduleRepository;
    private final UserRepository userRepository;

    public QuizService(QuizRepository quizRepository,
                       QuestionRepository questionRepository,
                       AnswerOptionRepository answerOptionRepository,
                       QuizSubmissionRepository quizSubmissionRepository,
                       ModuleRepository moduleRepository,
                       UserRepository userRepository) {
        this.quizRepository = quizRepository;
        this.questionRepository = questionRepository;
        this.answerOptionRepository = answerOptionRepository;
        this.quizSubmissionRepository = quizSubmissionRepository;
        this.moduleRepository = moduleRepository;
        this.userRepository = userRepository;
    }

    public List<QuizDto> listByModule(Long moduleId) {
        return quizRepository.findByModuleId(moduleId).stream()
                .map(quiz -> toDto(quiz, false))
                .toList();
    }

    public QuizDto findById(Long id) {
        return toDto(requireQuiz(id), true);
    }

    public List<QuizResultDto> listByStudent(Long studentId) {
        return quizSubmissionRepository.findByStudentId(studentId).stream()
                .map(QuizService::toResultDto)
                .toList();
    }

    public List<QuizResultDto> listByQuiz(Long quizId) {
        return quizSubmissionRepository.findByQuizId(quizId).stream()
                .map(QuizService::toResultDto)
                .toList();
    }

    public List<QuizResultDto> listByCourse(Long courseId) {
        return quizSubmissionRepository.findByCourseId(courseId).stream()
                .map(QuizService::toResultDto)
                .toList();
    }

    @Transactional
    public QuizDto create(Long moduleId, QuizRequest request) {
        Module module = moduleRepository.findById(moduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Модуль с id " + moduleId + " не найден"));
        Quiz saved = quizRepository.save(new Quiz(module, request.title(), request.timeLimit()));
        return toDto(saved, false);
    }

    @Transactional
    public QuizDto addQuestion(Long quizId, QuestionRequest request) {
        Quiz quiz = requireQuiz(quizId);
        Question question = new Question(quiz, request.text(), request.type());
        if (request.options() != null) {
            for (QuestionRequest.OptionRequest option : request.options()) {
                question.getOptions().add(
                        new AnswerOption(question, option.text(), option.correct()));
            }
        }
        questionRepository.save(question);
        return toDto(requireQuiz(quizId), true);
    }

    @Transactional
    public void delete(Long id) {
        quizRepository.delete(requireQuiz(id));
    }

    /**
     * Студент проходит тест: ответы сверяются с правильными вариантами,
     * вычисляется процент и сохраняется результат.
     *
     * @param answers соответствие «id вопроса -> id выбранного варианта»
     */
    @Transactional
    public TakeQuizResultDto takeQuiz(Long quizId, Long studentId, Map<Long, Long> answers) {
        Quiz quiz = requireQuiz(quizId);
        User student = userRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Пользователь с id " + studentId + " не найден"));
        if (student.getRole() != Role.STUDENT) {
            throw new IllegalArgumentException("Тестирование доступно только пользователям со ролью STUDENT");
        }
        List<Question> questions = questionRepository.findByQuizId(quizId);
        int correct = countCorrect(questions, answers);
        int percent = QuizScoring.percent(correct, questions.size());
        QuizSubmission saved = quizSubmissionRepository.save(new QuizSubmission(
                quiz, student, percent, QuizScoring.passed(percent), LocalDateTime.now()));
        return new TakeQuizResultDto(saved.getId(), percent, questions.size(),
                QuizScoring.passed(percent));
    }

    public Quiz requireQuiz(Long id) {
        return quizRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Тест с id " + id + " не найден"));
    }

    private int countCorrect(List<Question> questions, Map<Long, Long> answers) {
        int correct = 0;
        for (Question question : questions) {
            Long selectedOptionId = answers.get(question.getId());
            if (selectedOptionId == null) {
                continue;
            }
            boolean matches = question.getOptions().stream()
                    .anyMatch(option -> option.getId().equals(selectedOptionId) && option.isCorrect());
            if (matches) {
                correct++;
            }
        }
        return correct;
    }

    private QuizDto toDto(Quiz quiz, boolean withQuestions) {
        List<Question> questions = questionRepository.findByQuizId(quiz.getId());
        List<QuestionDto> questionDtos = withQuestions
                ? questions.stream()
                    .map(question -> new QuestionDto(question.getId(), question.getText(),
                            question.getType(),
                            answerOptionRepository.findByQuestionId(question.getId()).stream()
                                    .map(option -> new OptionDto(option.getId(), option.getText()))
                                    .toList()))
                    .toList()
                : List.of();
        return new QuizDto(quiz.getId(), quiz.getModule().getId(), quiz.getTitle(),
                quiz.getTimeLimit(), questions.size(), questionDtos);
    }

    private static QuizResultDto toResultDto(QuizSubmission submission) {
        return new QuizResultDto(submission.getId(),
                submission.getQuiz().getId(),
                submission.getStudent().getId(),
                submission.getStudent().getName(),
                submission.getScore(),
                submission.isPassed(),
                submission.getTakenAt());
    }
}
