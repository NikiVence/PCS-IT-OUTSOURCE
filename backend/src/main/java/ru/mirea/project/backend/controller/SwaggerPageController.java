package ru.mirea.project.backend.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class SwaggerPageController {
  @GetMapping("/swagger-ui.html")
  public String swaggerPage() {
    return "redirect:/api-docs.html";
  }
}
