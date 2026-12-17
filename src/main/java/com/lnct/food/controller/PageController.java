package com.lnct.food.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Serves the Thymeleaf single-page UI. All data comes from the REST APIs. */
@Controller
public class PageController {

    @GetMapping("/")
    public String index() {
        return "index";
    }
}
