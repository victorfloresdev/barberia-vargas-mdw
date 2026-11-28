package com.utp.salonbarberiavargas.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class LoginController {

    @GetMapping("/login")
    public String mostrarLogin() {
        return "login/login";
    }

    @GetMapping("/403")
    public String accesoDenegado() {
        return "error/403";
    }
}