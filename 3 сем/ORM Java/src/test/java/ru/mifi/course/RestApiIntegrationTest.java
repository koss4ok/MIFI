package ru.mifi.course;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
class RestApiIntegrationTest {

    @Autowired
    private MockMvc mvc;

    private String suffix;

    @BeforeEach
    void setUp() {
        suffix = UUID.randomUUID().toString().substring(0, 8);
    }

    @Test
    void userCanBeCreatedAndListed() throws Exception {
        String email = "user-" + suffix + "@test.ru";
        mvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Иван\",\"email\":\"" + email + "\",\"role\":\"STUDENT\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.role").value("STUDENT"));

        mvc.perform(get("/api/users"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(email)));
    }

    @Test
    void invalidUserIsRejectedWithValidationDetails() throws Exception {
        mvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"email\":\"не email\",\"role\":null}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.role").exists());
    }

    @Test
    void missingCourseReturnsNotFound() throws Exception {
        mvc.perform(get("/api/courses/999999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void courseStructureEndpointReturnsModulesAndLessons() throws Exception {
        int courseId = createCourse();
        int moduleId = createModule(courseId);
        createLesson(moduleId);

        mvc.perform(get("/api/courses/" + courseId + "/structure"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.modules.length()").value(1))
                .andExpect(jsonPath("$.modules[0].lessons.length()").value(1));
    }

    @Test
    void fullLearningFlowThroughApi() throws Exception {        int categoryId = id(createPost("/api/categories",
                "{\"name\":\"Категория " + suffix + "\"}"));
        int teacherId = id(createPost("/api/users",
                "{\"name\":\"Преподаватель\",\"email\":\"teacher-" + suffix + "@test.ru\",\"role\":\"TEACHER\"}"));
        int studentId = id(createPost("/api/users",
                "{\"name\":\"Студент\",\"email\":\"student-" + suffix + "@test.ru\",\"role\":\"STUDENT\"}"));

        int courseId = id(createPost("/api/courses",
                "{\"title\":\"Курс " + suffix + "\",\"description\":\"Описание\","
                        + "\"categoryId\":" + categoryId + ",\"teacherId\":" + teacherId + ","
                        + "\"duration\":\"3 недели\",\"startDate\":\"2026-01-10\"}"));
        int moduleId = id(createPost("/api/courses/" + courseId + "/modules",
                "{\"title\":\"Модуль 1\",\"orderIndex\":1,\"description\":\"Введение\"}"));
        int lessonId = id(createPost("/api/modules/" + moduleId + "/lessons",
                "{\"title\":\"Урок 1\",\"content\":\"Текст урока\",\"videoUrl\":null}"));
        int assignmentId = id(createPost("/api/lessons/" + lessonId + "/assignments",
                "{\"title\":\"Задание\",\"description\":\"Условие\","
                        + "\"dueDate\":\"2026-12-31\",\"maxScore\":100}"));

        mvc.perform(post("/api/courses/" + courseId + "/enroll")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentId\":" + studentId + "}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/courses/" + courseId + "/enroll")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentId\":" + studentId + "}"))
                .andExpect(status().isConflict());

        int submissionId = id(createPost("/api/assignments/" + assignmentId
                        + "/submit?studentId=" + studentId,
                "{\"content\":\"Моё решение\"}"));
        mvc.perform(put("/api/submissions/" + submissionId + "/grade")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"score\":85,\"feedback\":\"Хорошо\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("GRADED"));

        int quizId = id(createPost("/api/modules/" + moduleId + "/quizzes",
                "{\"title\":\"Тест\",\"timeLimit\":10}"));
        MvcResult questionResult = mvc.perform(post("/api/quizzes/" + quizId + "/questions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"Верный ответ?\",\"type\":\"SINGLE_CHOICE\","
                                + "\"options\":[{\"text\":\"Да\",\"correct\":true},"
                                + "{\"text\":\"Нет\",\"correct\":false}]}"))
                .andExpect(status().isOk())
                .andReturn();
        String questionBody = questionResult.getResponse().getContentAsString();
        int questionId = JsonPath.read(questionBody, "$.questions[0].id");
        int optionId = JsonPath.read(questionBody, "$.questions[0].options[0].id");

        mvc.perform(post("/api/quizzes/" + quizId + "/take?studentId=" + studentId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answers\":{\"" + questionId + "\":" + optionId + "}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(100))
                .andExpect(jsonPath("$.passed").value(true));

        mvc.perform(post("/api/courses/" + courseId + "/reviews?studentId=" + studentId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":5,\"comment\":\"Отлично\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void modulesAndLessonsSupportUpdateAndDelete() throws Exception {
        int courseId = createCourse();
        int moduleId = createModule(courseId);
        int lessonId = createLesson(moduleId);

        mvc.perform(put("/api/modules/" + moduleId).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Модуль обновлённый\",\"orderIndex\":5,\"description\":\"Новое\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Модуль обновлённый"))
                .andExpect(jsonPath("$.lessons.length()").value(1));

        mvc.perform(put("/api/lessons/" + lessonId).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Урок обновлённый\",\"content\":\"Новый текст\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Урок обновлённый"));

        mvc.perform(delete("/api/lessons/" + lessonId))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/lessons/" + lessonId))
                .andExpect(status().isNotFound());

        mvc.perform(delete("/api/modules/" + moduleId))
                .andExpect(status().isNoContent());
    }

    @Test
    void deletingEnrolledCourseReturnsConflict() throws Exception {
        int courseId = createCourse();
        int studentId = id(createPost("/api/users",
                "{\"name\":\"Студент\",\"email\":\"student-" + suffix + "@test.ru\",\"role\":\"STUDENT\"}"));

        mvc.perform(post("/api/courses/" + courseId + "/enroll")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentId\":" + studentId + "}"))
                .andExpect(status().isCreated());
        mvc.perform(delete("/api/courses/" + courseId))
                .andExpect(status().isConflict());
    }

    private MvcResult createPost(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn();
    }

    private int createCourse() throws Exception {
        int categoryId = id(createPost("/api/categories", "{\"name\":\"Категория " + suffix + "\"}"));
        int teacherId = id(createPost("/api/users",
                "{\"name\":\"Преподаватель\",\"email\":\"teacher-" + suffix + "@test.ru\",\"role\":\"TEACHER\"}"));
        return id(createPost("/api/courses",
                "{\"title\":\"Курс " + suffix + "\",\"description\":\"Описание\","
                        + "\"categoryId\":" + categoryId + ",\"teacherId\":" + teacherId + "}"));
    }

    private int createModule(int courseId) throws Exception {
        return id(createPost("/api/courses/" + courseId + "/modules",
                "{\"title\":\"Модуль 1\",\"orderIndex\":1}"));
    }

    private int createLesson(int moduleId) throws Exception {
        return id(createPost("/api/modules/" + moduleId + "/lessons",
                "{\"title\":\"Урок 1\",\"content\":\"Текст\"}"));
    }

    private int id(MvcResult result) throws Exception {
        return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
    }
}
