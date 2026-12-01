package com.cashnest.global.error.handler;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cashnest.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class NotFoundResponseTest {

    @Autowired
    private WebApplicationContext context;

    @Test
    void unknownPathReturnsNotFoundFailResponse() throws Exception {
        MockMvcBuilders.webAppContextSetup(context).build()
                .perform(get("/api/__not-found"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json("""
                        {"code": "NOT_FOUND", "message": "요청한 경로를 찾을 수 없습니다.", "details": []}
                        """, JsonCompareMode.STRICT));
    }
}
