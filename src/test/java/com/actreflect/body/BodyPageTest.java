package com.actreflect.body;

import com.actreflect.TestProps;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class BodyPageTest {

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        TestProps.apply(registry);
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @BeforeEach
    void clean() {
        jdbc.sql("delete from workout").update();
        jdbc.sql("delete from body_metric").update();
    }

    @Test
    void body_page_renders_empty_state() throws Exception {
        mvc.perform(get("/body"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("深蹲 · 最近 4 周")))
                .andExpect(content().string(containsString("还没有训练记录")));
    }

    @Test
    void a_waist_measurement_shows_up() throws Exception {
        var session = new MockHttpSession();

        mvc.perform(post("/body/metrics").session(session)
                        .param("kind", "WAIST")
                        .param("value", "92.5")
                        .param("measuredOn", "2026-12-01"))
                .andExpect(status().is3xxRedirection());

        mvc.perform(get("/body").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("92.5")))
                .andExpect(content().string(containsString("记下了")));
    }

    @Test
    void a_workout_shows_its_total_weight() throws Exception {
        var session = new MockHttpSession();

        mvc.perform(post("/body/workouts").session(session)
                        .param("performedOn", "2026-12-08")
                        .param("mainLift", "SQUAT")
                        .param("perSide", "40")
                        .param("reps", "5")
                        .param("sets", "3"))
                .andExpect(status().is3xxRedirection());

        mvc.perform(get("/body").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("100 kg")))
                .andExpect(content().string(containsString("100kg 总重")));
    }

    @Test
    void a_typo_in_a_measurement_is_explained() throws Exception {
        var session = new MockHttpSession();

        mvc.perform(post("/body/metrics").session(session)
                        .param("kind", "WAIST")
                        .param("value", "925")
                        .param("measuredOn", "2026-12-01"))
                .andExpect(status().is3xxRedirection());

        mvc.perform(get("/body").session(session))
                .andExpect(content().string(containsString("不像真的")));
    }

    @Test
    void a_silly_rep_count_is_explained() throws Exception {
        var session = new MockHttpSession();

        mvc.perform(post("/body/workouts").session(session)
                        .param("performedOn", "2026-12-08")
                        .param("mainLift", "SQUAT")
                        .param("perSide", "40")
                        .param("reps", "99"))
                .andExpect(status().is3xxRedirection());

        mvc.perform(get("/body").session(session))
                .andExpect(content().string(containsString("1–30")));
    }
}
