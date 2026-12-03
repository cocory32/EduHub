package com.example.eduhub.web;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** 브라우저 라우터 경로로 직접 들어와도 shell의 index.html을 돌려준다. */
@Controller
@ConditionalOnExpression("!'${eduhub.web-root:}'.isBlank()")
public class SpaForwardController {

  @Operation(summary = "SPA 경로를 index.html로 전달", hidden = true)
  @GetMapping({"/", "/login", "/courses", "/courses/**", "/my/**", "/admin/**"})
  public String forward() {
    return "forward:/index.html";
  }
}
