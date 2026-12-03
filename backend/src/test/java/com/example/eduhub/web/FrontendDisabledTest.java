package com.example.eduhub.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "eduhub.web-root=")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FrontendDisabledTest {

  @Autowired ApplicationContext context;
  @Autowired MockMvc mockMvc;

  @Test
  void web_root가_비면_화면_서비스_빈이_없다() {
    assertThat(context.getBeanNamesForType(FrontendResourceConfig.class)).isEmpty();
    assertThat(context.getBeanNamesForType(SpaForwardController.class)).isEmpty();
  }

  @Test
  void web_root가_비면_화면_경로는_서비스되지_않는다() throws Exception {
    int status = mockMvc.perform(get("/courses")).andReturn().getResponse().getStatus();
    assertThat(status).isEqualTo(404);
  }
}
