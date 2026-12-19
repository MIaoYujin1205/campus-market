package com.campusmarket.config;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Vue Router 使用 history 模式。刷新或直接访问前端路由时，
 * 把这些路径转发回 index.html，由前端路由接管。
 * 根路径 "/" 会由 Spring Boot 自动映射到 static/index.html。
 */
@Controller
public class SpaController {

    @GetMapping({
            "/login", "/register", "/profile", "/campus-verify", "/admin/users",
            "/items", "/items/new", "/items/{id}", "/items/{id}/edit", "/my-items", "/admin/items",
            "/points", "/admin/points", "/orders", "/admin/orders",
            "/admin", "/admin/reports", "/notifications", "/users/{id}", "/credit", "/reports/new"
    })
    public String forwardToIndex() {
        return "forward:/index.html";
    }
}
