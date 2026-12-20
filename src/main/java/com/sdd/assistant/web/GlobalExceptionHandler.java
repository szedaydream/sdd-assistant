package com.sdd.assistant.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;

@ControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(IllegalArgumentException.class)
    public ModelAndView handleIllegalArgument(IllegalArgumentException e, HttpServletRequest request) {
        ModelAndView mav = new ModelAndView("error");
        mav.addObject("status", 400);
        mav.addObject("error", "请求无法处理");
        mav.addObject("message", e.getMessage());
        mav.setStatus(org.springframework.http.HttpStatus.BAD_REQUEST);
        return mav;
    }

}
