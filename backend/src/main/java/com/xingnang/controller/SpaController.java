package com.xingnang.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 前端使用 history 路由，构建产物复制到 static 后由这些入口转发到 index.html。
 */
@Controller
public class SpaController {

    @GetMapping({"/", "/login", "/register", "/dashboard", "/account", "/trips", "/trips/new", "/trips/{id}",
            "/trips/{id}/edit", "/trips/{id}/preview", "/trips/{id}/review", "/items", "/templates"})
    public String index() {
        return "forward:/index.html";
    }
}
