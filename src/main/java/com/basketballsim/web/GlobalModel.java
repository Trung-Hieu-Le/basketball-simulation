package com.basketballsim.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Values every page needs; Thymeleaf 3.1 no longer exposes the servlet request to templates. */
@ControllerAdvice
public class GlobalModel {

    /** Current path, used by the navbar to highlight the active section. */
    @ModelAttribute("currentPath")
    public String currentPath(HttpServletRequest request) {
        return request.getRequestURI();
    }
}
