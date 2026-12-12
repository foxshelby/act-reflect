package com.actreflect.decision;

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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class DecisionPageTest {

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
        jdbc.sql("delete from decision_review").update();
        jdbc.sql("delete from decision").update();
    }

    private String recordBuy(MockHttpSession session) throws Exception {
        mvc.perform(post("/decisions")
                        .session(session)
                        .param("code", "600000")
                        .param("name", "浦发银行")
                        .param("side", "BUY")
                        .param("entry", "10")
                        .param("quantity", "1000")
                        .param("reason", "分红稳定，估值在低位")
                        .param("thesisTag", "FUNDAMENTAL"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/decisions"));
        return "600000";
    }

    @Test
    void decisions_page_renders_empty_state() throws Exception {
        mvc.perform(get("/decisions"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("还没有记录")))
                .andExpect(content().string(containsString("明确错误")));
    }

    @Test
    void a_recorded_decision_shows_up_with_its_reason() throws Exception {
        var session = new MockHttpSession();
        recordBuy(session);

        mvc.perform(get("/decisions").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("600000")))
                .andExpect(content().string(containsString("浦发银行")))
                .andExpect(content().string(containsString("分红稳定，估值在低位")))
                .andExpect(content().string(containsString("还没回看")));
    }

    @Test
    void a_review_lands_in_the_right_quadrant() throws Exception {
        var session = new MockHttpSession();
        recordBuy(session);

        mvc.perform(get("/decisions").session(session))
                .andExpect(status().isOk());

        String id = jdbc.sql("select id from decision where instrument_code = '600000'")
                .query(String.class).single();

        mvc.perform(post("/decisions/" + id + "/reviews")
                        .session(session)
                        .param("current", "12")
                        .param("thesisHeld", "YES")
                        .param("note", "业绩果然兑现"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/decisions"));

        mvc.perform(get("/decisions").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("正确")))
                .andExpect(content().string(containsString("12 回看 · 还成立")))
                .andExpect(content().string(containsString("业绩果然兑现")));
    }

    @Test
    void a_bad_code_comes_back_as_a_message() throws Exception {
        var session = new MockHttpSession();

        mvc.perform(post("/decisions")
                        .session(session)
                        .param("code", "60000")
                        .param("name", "浦发银行")
                        .param("side", "BUY")
                        .param("entry", "10")
                        .param("reason", "理由")
                        .param("thesisTag", "FUNDAMENTAL"))
                .andExpect(status().is3xxRedirection());

        mvc.perform(get("/decisions").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("6 位数字")));
    }
}
