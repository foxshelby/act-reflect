package com.actreflect.goal;

import com.actreflect.TestProps;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 页面能渲染出来才算 M1 完成——模板里的错误只有真正请求一次才会暴露。
 */
@SpringBootTest
@AutoConfigureMockMvc
class SetupPageTest {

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
        jdbc.sql("delete from goal").update();
    }

    @Test
    void setup_page_renders_empty_state() throws Exception {
        mvc.perform(get("/setup"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("还没有目标")))
                .andExpect(content().string(containsString("新建")));
    }

    @Test
    void root_goes_to_setup() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/setup"));
    }

    @Test
    void created_goal_shows_up_with_its_missing_numbers() throws Exception {
        mvc.perform(post("/setup/goals")
                        .param("domain", "BODY")
                        .param("role", "PRIMARY")
                        .param("title", "腰围慢慢降到 88")
                        .param("metricKey", "BODY_WAIST")
                        .param("baseline", "")
                        .param("target", "88"))
                .andExpect(status().is3xxRedirection());

        mvc.perform(get("/setup"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("腰围慢慢降到 88")))
                .andExpect(content().string(containsString("还缺")))
                .andExpect(content().string(containsString("基线值")));
    }

    @Test
    void rule_violation_comes_back_as_a_message() throws Exception {
        // flash attribute 要活过一次重定向，就得有 session 接着——MockMvc 默认不给 session
        var session = new MockHttpSession();

        mvc.perform(post("/setup/goals")
                        .session(session)
                        .param("domain", "BODY")
                        .param("role", "PRIMARY")
                        .param("title", "腰围")
                        .param("metricKey", "FINANCE_HIT_RATE")
                        .param("baseline", "92.5")
                        .param("target", "88"))
                .andExpect(status().is3xxRedirection());

        mvc.perform(get("/setup").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("不是一类")));
    }
}
